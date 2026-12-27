package mshlrace;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicIntegerArray;
import java.util.concurrent.atomic.LongAdder;

/** Reports fields and array elements that two region threads touch without a stop in between, at least one of them writing. */
public final class Race {
    private static final int BITS = 20, SIZE = 1 << BITS, WAYS = 8;
    private static final Object[] owner = new Object[SIZE];
    private static final int[] what = new int[SIZE], when = new int[SIZE], lastSite = new int[SIZE], writeSite = new int[SIZE];
    private static final byte[] readers = new byte[SIZE], writers = new byte[SIZE];
    private static final AtomicIntegerArray locks = new AtomicIntegerArray(1 << 12);
    private static final byte[] kind = new byte[1 << 16]; // by thread id: 0 unknown, 1 other, 2 main, 3.. region
    private static final boolean[] busy = new boolean[16];
    private static volatile Thread sharing;
    private static volatile int epoch = 1;
    public static volatile String[] names = new String[1 << 21];
    private static final ConcurrentHashMap<String, LongAdder> seen = new ConcurrentHashMap<>();
    public static final LongAdder checked = new LongAdder(), dropped = new LongAdder();
    public static java.io.PrintStream out;
    public static String debug = System.getProperty("race.debug", "-");
    private static final Throwable[] traces = new Throwable[SIZE];

    public static void sharing(final Thread thread) { sharing = thread; epoch++; }

    private static int self() {
        final Thread thread = Thread.currentThread();
        final long id = thread.threadId();
        if (id >= kind.length) return 0;
        int k = kind[(int) id];
        if (k == 0) {
            final String name = thread.getName();
            k = 1;
            if (name.equals("Server thread")) k = 2;
            else if (name.startsWith("MSHL Mob Spawning #")) k = 2 + Math.min(5, name.charAt(19) - '0');
            else if (name.startsWith("MSHL Region #")) k = 2 + Math.min(5, name.charAt(13) - '0');
            kind[(int) id] = (byte) k;
        }
        if (k == 1 || k == 2 && sharing != thread) return 0;
        return k - 1; // 1 main, 2.. region
    }

    public static void read(final Object object, final int field, final int site) { final int s = self(); if (s != 0) access(s, object, field, site, false); }
    public static void write(final Object object, final int field, final int site) { final int s = self(); if (s != 0) access(s, object, field, site, true); }
    public static void readStatic(final int field, final int site) { final int s = self(); if (s != 0) access(s, Race.class, field, site, false); }
    public static void writeStatic(final int field, final int site) { final int s = self(); if (s != 0) access(s, Race.class, field, site, true); }
    public static void readArray(final Object array, final int index, final int site) { final int s = self(); if (s != 0) access(s, array, ~index, site, false); }
    public static void writeArray(final Object array, final int index, final int site) { final int s = self(); if (s != 0) access(s, array, ~index, site, true); }

    private static void access(final int self, final Object object, final int field, final int site, final boolean write) {
        if (object == null || busy[self]) return;
        int h = System.identityHashCode(object) * 0x9E3779B9 ^ field * 0x85EBCA6B;
        h ^= h >>> 15;
        final int base = h & SIZE - 1 & -WAYS, lock = base >>> 3 & (1 << 12) - 1;
        final int now = epoch;
        final int bit = 1 << self;
        int other = 0;
        boolean otherWrote = false;
        Throwable before = null, mine = field >= 0 && names[field].contains(debug) ? new Throwable(Thread.currentThread().getName()) : null;
        while (!locks.compareAndSet(lock, 0, 1)) Thread.onSpinWait();
        try {
            int slot = -1;
            for (int i = base; i < base + WAYS; i++) {
                if (when[i] != now) { if (slot < 0) slot = i; continue; }
                if (owner[i] == object && what[i] == field) { slot = i; break; }
                if (slot >= 0 && when[slot] != now) continue;
            }
            // prefer an exact match over a free slot
            for (int i = base; i < base + WAYS; i++) if (when[i] == now && owner[i] == object && what[i] == field) { slot = i; break; }
            if (slot < 0) { dropped.increment(); return; }
            if (when[slot] != now || owner[slot] != object || what[slot] != field) {
                owner[slot] = object; what[slot] = field; when[slot] = now; readers[slot] = writers[slot] = 0; writeSite[slot] = 0;
            }
            if ((writers[slot] & ~bit) != 0) { other = writeSite[slot]; otherWrote = true; }
            else if (write && (readers[slot] & ~bit) != 0) other = lastSite[slot];
            before = traces[slot]; traces[slot] = mine;
            if (write) { writers[slot] |= (byte) bit; writeSite[slot] = site; } else readers[slot] |= (byte) bit;
            lastSite[slot] = site;
        } finally {
            locks.set(lock, 0);
        }
        if (other != 0) report(self, object, field, site, write, other, otherWrote, mine == null ? null : before);
    }

    private static void report(final int self, final Object object, final int field, final int site, final boolean write, final int other, final boolean otherWrote, final Throwable before) {
        busy[self] = true;
        try {
            final String type = object == Race.class ? "static" : object.getClass().getName();
            final String key = (field < 0 ? "array " + type : names[field] + " (" + type + ")") + " | " + (write ? "W " : "R ") + names[site] + " | " + (otherWrote ? "W " : "R ") + names[other];
            LongAdder adder = seen.get(key);
            if (adder == null) {
                final LongAdder created = new LongAdder();
                adder = seen.putIfAbsent(key, created);
                if (adder == null) {
                    adder = created;
                    final StringBuilder text = new StringBuilder("RACE ").append(key).append('\n');
                    int n = 0;
                    for (final StackTraceElement e : new Throwable().getStackTrace()) {
                        if (e.getClassName().startsWith("mshlrace") || n++ > 28) continue;
                        text.append("    ").append(e.getClassName()).append('.').append(e.getMethodName()).append(':').append(e.getLineNumber()).append('\n');
                    }
                    if (before != null) {
                        text.append("  BEFORE ").append(before.getMessage()).append(" NOW ").append(Thread.currentThread().getName()).append('\n');
                        n = 0;
                        for (final StackTraceElement e : before.getStackTrace()) if (!e.getClassName().startsWith("mshlrace") && n++ < 14) text.append("    - ").append(e.getClassName()).append('.').append(e.getMethodName()).append(':').append(e.getLineNumber()).append('\n');
                    }
                    synchronized (Race.class) { out.print(text); out.flush(); }
                }
            }
            adder.increment();
        } finally {
            busy[self] = false;
        }
    }

    public static void summary() {
        final StringBuilder text = new StringBuilder("SUMMARY epochs=" + epoch + " dropped=" + dropped.sum() + "\n");
        seen.entrySet().stream().sorted((a, b) -> Long.compare(b.getValue().sum(), a.getValue().sum())).forEach(e -> text.append("COUNT ").append(e.getValue().sum()).append(' ').append(e.getKey()).append('\n'));
        synchronized (Race.class) { out.print(text); out.flush(); }
    }
}
