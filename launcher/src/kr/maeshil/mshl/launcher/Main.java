package kr.maeshil.mshl.launcher;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.PrintStream;
import java.lang.reflect.InvocationTargetException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * 파일 하나에 들어 있는 여러 마인크래프트 버전의 MSHL 가운데 하나를 골라 실행합니다.
 * <p>오래된 자바에서도 안내 문구가 나오도록 이 모듈은 자바 8 문법만 씁니다.</p>
 */
public final class Main {
    private static final String ROOT = "/META-INF/mshl/";
    private static final Path CHOICE = Paths.get("mshl-version.txt");

    private Main() {
    }

    public static void main(final String[] args) throws Throwable {
        final List<Version> versions = versions();
        final List<String> serverArgs = new ArrayList<>(Arrays.asList(args));
        String wanted = System.getProperty("mshl.version");
        for (int i = 0; i < serverArgs.size(); i++) {
            final String arg = serverArgs.get(i);
            if (arg.startsWith("--mshl-version=")) {
                wanted = arg.substring("--mshl-version=".length());
                serverArgs.remove(i--);
            }
        }

        final Version version;
        try {
            version = choose(versions, wanted, serverArgs);
        } catch (final Refused refused) {
            say(System.err, refused.getMessage());
            System.exit(1);
            return;
        }
        say(System.out, "마인크래프트 " + version.name + " 서버를 켭니다. 버전은 " + CHOICE + "에서 바꿀 수 있습니다.");
        run(unpack(version), serverArgs.toArray(new String[0]));
    }

    /** 언어 설정이 없는 리눅스에서는 한글이 물음표로 바뀌므로 그때만 UTF-8로 직접 씁니다. */
    private static void say(final PrintStream to, final String text) {
        final String line = "[MSHL] " + text + System.lineSeparator();
        final String encoding = System.getProperty(to == System.err ? "stderr.encoding" : "stdout.encoding", Charset.defaultCharset().name());
        final byte[] bytes = Charset.forName(encoding).newEncoder().canEncode(line) ? null : line.getBytes(StandardCharsets.UTF_8);
        if (bytes == null) to.print(line);
        else to.write(bytes, 0, bytes.length);
        to.flush();
    }

    private static Version choose(final List<Version> versions, final String wanted, final List<String> args) throws IOException, Refused {
        final WorldVersion world = WorldVersion.read(worldFolder(args));
        String name = wanted;
        if (name == null) name = readChoice();
        Version version = null;
        if (name != null) {
            for (final Version each : versions) if (each.name.equals(name)) version = each;
            if (version == null) throw new Refused("'" + name + "' 버전은 이 파일에 없습니다. 쓸 수 있는 버전: " + names(versions));
        } else if (world != null) { // 이미 있는 월드는 저절로 새 버전으로 올리지 않습니다.
            for (int i = versions.size() - 1; i >= 0; i--) if (versions.get(i).data >= world.data) version = versions.get(i);
        } else { // 새 서버는 지금 자바로 켤 수 있는 가장 새로운 버전을 씁니다.
            for (final Version each : versions) if (each.java <= java()) version = each;
            if (version == null) version = versions.get(0);
        }
        if (version == null || world != null && world.data > version.data) {
            throw new Refused("이 월드는 " + world.name + " 버전에서 저장되어 " + (version == null ? names(versions) : version.name) + " 서버로 열 수 없습니다. "
                + "더 옛날 버전으로 열면 월드가 망가집니다. " + (version == null ? "더 새로운 MSHL을 받아야 합니다." : CHOICE + "의 버전을 올리거나 백업한 월드를 사용해야 합니다."));
        }
        if (version.java > java()) {
            throw new Refused("마인크래프트 " + version.name + "에는 자바 " + version.java + " 이상이 필요합니다. 지금은 자바 " + java() + "입니다.");
        }
        if (world != null && world.data < version.data) {
            say(System.out, world.name + " 월드를 " + version.name + " 버전으로 올립니다. 올린 월드는 되돌릴 수 없으므로 백업이 필요합니다.");
        }
        if (name == null) {
            Files.write(CHOICE, Arrays.asList(
                "# 켤 마인크래프트 버전입니다. 쓸 수 있는 버전: " + names(versions),
                "# 버전을 올리면 월드를 되돌릴 수 없습니다. 바꾸기 전에 서버 폴더를 백업해야 합니다.",
                version.name), StandardCharsets.UTF_8);
        }
        return version;
    }

    private static String readChoice() throws IOException {
        if (!Files.isRegularFile(CHOICE)) return null;
        for (final String line : new String(Files.readAllBytes(CHOICE), StandardCharsets.UTF_8).split("\\R")) {
            final String text = line.replace("\uFEFF", "").trim(); // 윈도우 메모장이 앞에 붙이는 표시를 지웁니다.
            if (!text.isEmpty() && !text.startsWith("#")) return text;
        }
        return null;
    }

    /** 서버가 쓸 월드 폴더입니다. 서버의 --world, --world-dir 옵션과 server.properties의 level-name을 따릅니다. */
    private static File worldFolder(final List<String> args) throws IOException {
        String config = option(args, "server.properties", "-c", "--config");
        final Properties properties = new Properties();
        if (new File(config).isFile()) {
            try (InputStream in = new FileInputStream(config)) {
                properties.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            }
        }
        final String level = option(args, properties.getProperty("level-name", "world"), "-w", "--world", "--level-name");
        return new File(option(args, ".", "-W", "--world-dir", "--universe", "--world-container"), level.isEmpty() ? "world" : level);
    }

    private static String option(final List<String> args, final String fallback, final String... names) {
        for (int i = 0; i < args.size(); i++) {
            for (final String name : names) {
                if (args.get(i).equals(name) && i + 1 < args.size()) return args.get(i + 1);
                if (args.get(i).startsWith(name + "=")) return args.get(i).substring(name.length() + 1);
            }
        }
        return fallback;
    }

    private static int java() {
        final String version = System.getProperty("java.specification.version");
        return Integer.parseInt(version.startsWith("1.") ? version.substring(2) : version);
    }

    private static List<Version> versions() throws IOException {
        final List<Version> versions = new ArrayList<>();
        for (final String line : lines("versions.list")) versions.add(new Version(line.split("\t")));
        return versions;
    }

    private static String names(final List<Version> versions) {
        final StringBuilder names = new StringBuilder();
        for (final Version version : versions) names.append(names.length() == 0 ? "" : ", ").append(version.name);
        return names.toString();
    }

    private static List<String> lines(final String name) throws IOException {
        final List<String> lines = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(resource(name), StandardCharsets.UTF_8))) {
            for (String line; (line = reader.readLine()) != null; ) if (!line.isEmpty()) lines.add(line);
        }
        return lines;
    }

    private static InputStream resource(final String name) throws IOException {
        final InputStream in = Main.class.getResourceAsStream(ROOT + name);
        if (in == null) throw new IOException("파일이 손상되었습니다. MSHL을 다시 받아야 합니다: " + name);
        return in;
    }

    /** 고른 버전의 실행 파일을 cache 폴더에 만듭니다. 여러 버전이 함께 쓰는 라이브러리는 이 파일 안에 한 번만 들어 있습니다. */
    private static Path unpack(final Version version) throws IOException {
        final Path folder = Paths.get("cache", "mshl");
        final Path jar = folder.resolve("mshl-" + version.name + "-" + version.id + ".jar");
        if (Files.isRegularFile(jar)) return jar;
        Files.createDirectories(folder);
        try (java.nio.file.DirectoryStream<Path> old = Files.newDirectoryStream(folder, "mshl-*")) {
            for (final Path path : old) Files.deleteIfExists(path); // 이전 빌드가 만든 파일입니다.
        }
        final Path temporary = Files.createTempFile(folder, "mshl-", ".tmp");
        final byte[] buffer = new byte[1 << 16];
        try (OutputStream file = Files.newOutputStream(temporary); ZipOutputStream out = new ZipOutputStream(file)) {
            out.setLevel(1); // 내용이 대부분 이미 압축된 파일입니다.
            for (final String line : lines(version.name + ".list")) {
                final int tab = line.indexOf('\t');
                out.putNextEntry(new ZipEntry(line.substring(tab + 1)));
                try (InputStream in = resource("files/" + line.substring(0, tab))) {
                    for (int read; (read = in.read(buffer)) > 0; ) out.write(buffer, 0, read);
                }
                out.closeEntry();
            }
        }
        Files.move(temporary, jar, StandardCopyOption.REPLACE_EXISTING);
        return jar;
    }

    private static void run(final Path jar, final String[] args) throws Throwable {
        final ClassLoader parent = ClassLoader.getSystemClassLoader().getParent();
        final URLClassLoader loader = new URLClassLoader(new URL[]{jar.toUri().toURL()}, parent);
        Thread.currentThread().setContextClassLoader(loader);
        try {
            loader.loadClass("io.papermc.paperclip.Main").getMethod("main", String[].class).invoke(null, (Object) args);
        } catch (final InvocationTargetException exception) {
            throw exception.getCause();
        }
    }

    private static final class Version {
        final String name;
        final int java;
        final int data;
        final String id;

        Version(final String[] line) {
            this.name = line[0];
            this.java = Integer.parseInt(line[1]);
            this.data = Integer.parseInt(line[2]);
            this.id = line[3];
        }
    }

    private static final class Refused extends Exception {
        Refused(final String message) {
            super(message);
        }
    }
}
