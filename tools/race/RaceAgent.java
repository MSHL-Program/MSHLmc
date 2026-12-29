import java.lang.instrument.*;
import java.security.ProtectionDomain;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.objectweb.asm.*;
import static org.objectweb.asm.Opcodes.*;

public class RaceAgent {
    static final AtomicInteger ids = new AtomicInteger(1);
    static final java.util.concurrent.ConcurrentHashMap<String, Integer> fields = new java.util.concurrent.ConcurrentHashMap<>();
    static final String R = "mshlrace/Race";
    static final String[] PREFIX = {"net/minecraft/", "ca/spottedleaf/", "io/papermc/", "com/destroystokyo/", "co/aikar/", "org/bukkit/", "org/spigotmc/", "org/dreeam/", "org/purpurmc/", "org/galemc/", "it/unimi/dsi/fastutil/", "com/mojang/datafixers/util/", "net/caffeinemc/", "me/", "dev/", "gg/pufferfish/", "com/google/common/collect/"};
    static final Set<String> JAVA = Set.of("java/util/HashMap", "java/util/HashMap$Node", "java/util/LinkedHashMap", "java/util/LinkedHashMap$Entry", "java/util/ArrayList", "java/util/ArrayDeque", "java/util/TreeMap", "java/util/TreeMap$Entry", "java/util/IdentityHashMap", "java/util/BitSet", "java/util/PriorityQueue", "java/util/EnumMap", "java/util/RegularEnumSet", "java/util/LinkedList", "java/util/LinkedList$Node", "java/util/WeakHashMap", "java/util/Collections$SynchronizedMap");

    static int id(String name) {
        int i = ids.getAndIncrement();
        mshlrace.Race.names[i] = name;
        return i;
    }
    static int field(String name) { return fields.computeIfAbsent(name, RaceAgent::id); }

    public static void premain(String args, Instrumentation inst) throws Exception {
        String[] a = args.split(",");
        inst.appendToBootstrapClassLoaderSearch(new java.util.jar.JarFile(a[0]));
        Main.run(a[1], inst);
    }

    static class Main {
        static void run(String outFile, Instrumentation inst) throws Exception {
            mshlrace.Race.out = new java.io.PrintStream(new java.io.FileOutputStream(outFile), true);
            Module base = Object.class.getModule(), boot = mshlrace.Race.class.getModule();
            inst.redefineModule(base, Set.of(boot), Map.of(), Map.of(), Set.of(), Map.of());
            inst.addTransformer(new T(), true);
            List<Class<?>> again = new ArrayList<>();
            for (Class<?> c : inst.getAllLoadedClasses()) if (JAVA.contains(c.getName().replace('.', '/'))) again.add(c);
            for (Class<?> c : again) try { inst.retransformClasses(c); } catch (Throwable t) { mshlrace.Race.out.println("SKIP " + c + " " + t); }
            Thread t = new Thread(() -> { while (true) { try { Thread.sleep(30_000); } catch (InterruptedException e) { return; } mshlrace.Race.summary(); } }, "race summary");
            t.setDaemon(true); t.start();
            Runtime.getRuntime().addShutdownHook(new Thread(mshlrace.Race::summary));
        }
    }

    static class T implements ClassFileTransformer {
        @Override public byte[] transform(ClassLoader loader, String name, Class<?> type, ProtectionDomain pd, byte[] bytes) {
            if (name == null) return null;
            boolean engine = name.startsWith("kr/maeshil/mshl/region/RegionTicker") || name.startsWith("kr/maeshil/mshl/thread/ReadOnlyWorkers");
            boolean ok = engine || JAVA.contains(name);
            if (!ok) for (String p : PREFIX) if (name.startsWith(p)) { ok = true; break; }
            if (!ok) return null;
            try {
                ClassReader reader = new ClassReader(bytes);
                Set<String> skip = new HashSet<>(); // volatile and final fields of this class
                reader.accept(new ClassVisitor(ASM9) {
                    @Override public FieldVisitor visitField(int access, String f, String d, String s, Object v) {
                        if ((access & (ACC_VOLATILE | ACC_FINAL)) != 0) skip.add(f);
                        return null;
                    }
                }, ClassReader.SKIP_CODE);
                ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
                reader.accept(new ClassVisitor(ASM9, writer) {
                    @Override public MethodVisitor visitMethod(int access, String m, String d, String s, String[] e) {
                        MethodVisitor mv = super.visitMethod(access, m, d, s, e);
                        final boolean region = name.equals("kr/maeshil/mshl/region/RegionTicker$Round") && m.equals("tick");
                        if (engine) return new MethodVisitor(ASM9, mv) {
                            @Override public void visitCode() { super.visitCode(); if (region) visitMethodInsn(INVOKESTATIC, R, "startRegion", "()V", false); }
                            @Override public void visitInsn(int op) { if (region && op == RETURN) visitMethodInsn(INVOKESTATIC, R, "endRegion", "()V", false); super.visitInsn(op); }
                            @Override public void visitFieldInsn(int op, String owner, String f, String fd) {
                                if (op == PUTSTATIC && (f.equals("sharingMain") || f.equals("readingMain"))) { visitInsn(DUP); visitMethodInsn(INVOKESTATIC, R, "sharing", "(Ljava/lang/Thread;)V", false); }
                                super.visitFieldInsn(op, owner, f, fd);
                            }
                        };
                        if (m.equals("<clinit>") || m.equals("<init>") || m.equals("setSeed") && name.endsWith("/ThreadUnsafeRandom")) return mv; // called by the constructor
                        String where = name + "." + m + ((access & ACC_SYNCHRONIZED) != 0 ? "[sync]" : "");
                        return new MethodVisitor(ASM9, mv) {
                            int line;
                            final Map<Integer, Integer> sites = new HashMap<>();
                            int site() { return sites.computeIfAbsent(line, l -> id(where + ":" + l)); }
                            @Override public void visitLineNumber(int l, Label start) { line = l; super.visitLineNumber(l, start); }
                            void push(int v) { super.visitLdcInsn(v); }
                            void call(String n, String desc) { super.visitMethodInsn(INVOKESTATIC, R, n, desc, false); }
                            @Override public void visitFieldInsn(int op, String owner, String f, String fd) {
                                if (owner.equals(name) && skip.contains(f)) { super.visitFieldInsn(op, owner, f, fd); return; }
                                boolean wide = fd.equals("J") || fd.equals("D");
                                int id = field(owner + "." + f);
                                switch (op) {
                                    case GETFIELD -> { visitInsn(DUP); push(id); push(site()); call("read", "(Ljava/lang/Object;II)V"); }
                                    case GETSTATIC -> { push(id); push(site()); call("readStatic", "(II)V"); }
                                    case PUTSTATIC -> { push(id); push(site()); call("writeStatic", "(II)V"); }
                                    case PUTFIELD -> {
                                        if (wide) { super.visitInsn(DUP2_X1); super.visitInsn(POP2); super.visitInsn(DUP); } else { super.visitInsn(DUP2); super.visitInsn(POP); }
                                        push(id); push(site()); call("write", "(Ljava/lang/Object;II)V");
                                        if (wide) { super.visitInsn(DUP_X2); super.visitInsn(POP); }
                                    }
                                }
                                super.visitFieldInsn(op, owner, f, fd);
                            }
                            @Override public void visitInsn(int op) {
                                if (op >= IALOAD && op <= SALOAD) {
                                    super.visitInsn(DUP2); push(site()); call("readArray", "(Ljava/lang/Object;II)V");
                                } else if (op == LASTORE || op == DASTORE) {
                                    super.visitInsn(DUP2_X2); super.visitInsn(POP2); super.visitInsn(DUP2); push(site()); call("writeArray", "(Ljava/lang/Object;II)V");
                                    super.visitInsn(DUP2_X2); super.visitInsn(POP2);
                                } else if (op >= IASTORE && op <= SASTORE) {
                                    super.visitInsn(DUP_X2); super.visitInsn(POP); super.visitInsn(DUP2); push(site()); call("writeArray", "(Ljava/lang/Object;II)V");
                                    super.visitInsn(DUP2_X1); super.visitInsn(POP2);
                                }
                                super.visitInsn(op);
                            }
                        };
                    }
                }, 0);
                return writer.toByteArray();
            } catch (Throwable t) {
                mshlrace.Race.out.println("SKIP " + name + " " + t);
                return null;
            }
        }
    }
}
