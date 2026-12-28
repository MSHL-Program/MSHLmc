package kr.maeshil.mshl.bench;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.management.NotificationEmitter;
import javax.management.openmbean.CompositeData;

/**
 * 느린 틱에서 메인 스레드가 무엇을 했는지 나눠 봅니다.
 * cpu는 일한 시간, queue는 CPU 차례를 기다린 시간(리눅스), block은 다른 스레드를 기다린 시간, gc는 메모리 청소로 멈춘 시간입니다.
 */
final class Pauses {
    private static final double SLOW = 15; // ms
    private final ThreadMXBean threads = ManagementFactory.getThreadMXBean();
    private final List<double[]> gc = new CopyOnWriteArrayList<>(); // 서버를 켠 뒤의 시작과 끝(ms)
    private final double[] end = new double[20_000], wall = new double[20_000], cpu = new double[20_000], queue = new double[20_000], block = new double[20_000];
    private final double base = System.nanoTime() / 1e6 - ManagementFactory.getRuntimeMXBean().getUptime();
    private long cpuStart, queueStart, blockStart;

    Pauses() {
        threads.setThreadContentionMonitoringEnabled(true);
        for (var bean : ManagementFactory.getGarbageCollectorMXBeans()) {
            if (bean.getName().contains("Cycles")) continue; // ZGC에서 서버와 함께 도는 부분은 멈춤이 아닙니다.
            ((NotificationEmitter) bean).addNotificationListener((notification, handback) -> {
                var data = (CompositeData) ((CompositeData) notification.getUserData()).get("gcInfo");
                gc.add(new double[]{(Long) data.get("startTime"), (Long) data.get("endTime")});
            }, null, null);
        }
    }

    void start() {
        blockStart = blocked();
        queueStart = queued();
        cpuStart = threads.getCurrentThreadCpuTime();
    }

    void tick(int i, double duration) {
        end[i] = System.nanoTime() / 1e6 - base;
        wall[i] = duration;
        cpu[i] = (threads.getCurrentThreadCpuTime() - cpuStart) / 1e6;
        queue[i] = (queued() - queueStart) / 1e6;
        block[i] = blocked() - blockStart;
    }

    /** 이 스레드가 실행될 준비를 마치고도 CPU를 기다린 시간(ns)입니다. */
    private static long queued() {
        try {
            return Long.parseLong(java.nio.file.Files.readString(java.nio.file.Path.of("/proc/thread-self/schedstat")).split(" ")[1]);
        } catch (java.io.IOException | RuntimeException e) {
            return 0;
        }
    }

    private long blocked() {
        var info = threads.getThreadInfo(Thread.currentThread().threadId());
        return info.getBlockedTime() + info.getWaitedTime();
    }

    String report(int count) {
        double[] slow = new double[6], other = new double[6];
        for (int i = 0; i < count; i++) {
            double paused = 0;
            for (double[] g : gc) paused += Math.max(0, Math.min(end[i], g[1]) - Math.max(end[i] - wall[i], g[0]));
            double[] to = wall[i] > SLOW ? slow : other;
            to[0]++; to[1] += wall[i]; to[2] += cpu[i]; to[3] += paused; to[4] += queue[i]; to[5] += block[i];
        }
        double sum = 0, max = 0; int n = 0;
        for (double[] g : gc) if (count > 0 && g[1] > end[0] && g[0] < end[count - 1]) { n++; sum += g[1] - g[0]; max = Math.max(max, g[1] - g[0]); }
        return String.format(Locale.ROOT, "gc=%d sum=%.0fms max=%.0fms | slow(>%.0fms)=%s | other=%s", n, sum, max, SLOW, line(slow), line(other));
    }

    private static String line(double[] v) {
        double n = Math.max(1, v[0]);
        return String.format(Locale.ROOT, "%.0f ticks wall=%.1f cpu=%.1f queue=%.1f block=%.1f gc=%.1f", v[0], v[1] / n, v[2] / n, v[4] / n, v[5] / n, v[3] / n);
    }
}
