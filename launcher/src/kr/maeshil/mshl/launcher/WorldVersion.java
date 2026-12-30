package kr.maeshil.mshl.launcher;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.zip.GZIPInputStream;

/** 월드를 마지막으로 저장한 마인크래프트 버전입니다. level.dat에서 필요한 값만 읽습니다. */
final class WorldVersion {
    final String name;
    final int data;

    private WorldVersion(final String name, final int data) {
        this.name = name;
        this.data = data;
    }

    /** 월드가 없으면 null입니다. level.dat이 손상되었으면 level.dat_old를 읽습니다. */
    static WorldVersion read(final File world) throws IOException {
        IOException failure = null;
        for (final String file : new String[]{"level.dat", "level.dat_old"}) {
            final File level = new File(world, file);
            if (!level.isFile()) continue;
            try (DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(new FileInputStream(level))))) {
                final Reader reader = new Reader();
                final int type = in.readUnsignedByte();
                in.readUTF();
                reader.value(in, type, "");
                return new WorldVersion(reader.name == null ? "알 수 없는" : reader.name, reader.data);
            } catch (final IOException exception) {
                failure = exception;
            }
        }
        if (failure != null) throw new IOException("월드의 버전을 읽지 못했습니다: " + world, failure);
        return null;
    }

    private static final class Reader {
        String name;
        int data;

        void value(final DataInputStream in, final int type, final String path) throws IOException {
            switch (type) {
                case 1: skip(in, 1); break;
                case 2: skip(in, 2); break;
                case 3:
                    final int value = in.readInt();
                    if (path.equals("/Data/DataVersion")) this.data = value;
                    break;
                case 4: case 6: skip(in, 8); break;
                case 5: skip(in, 4); break;
                case 7: skip(in, in.readInt()); break;
                case 8:
                    final String text = in.readUTF();
                    if (path.equals("/Data/Version/Name")) this.name = text;
                    break;
                case 9:
                    final int element = in.readUnsignedByte();
                    for (int i = in.readInt(); i > 0; i--) this.value(in, element, "");
                    break;
                case 10:
                    for (int child; (child = in.readUnsignedByte()) != 0; ) this.value(in, child, childPath(path, in.readUTF()));
                    break;
                case 11: skip(in, in.readInt() * 4L); break;
                case 12: skip(in, in.readInt() * 8L); break;
                default: throw new IOException("알 수 없는 형식: " + type);
            }
        }

        private static String childPath(final String path, final String name) {
            return path.length() > 64 ? path : path + "/" + name;
        }

        private static void skip(final DataInputStream in, final long bytes) throws IOException {
            for (long left = bytes; left > 0; ) {
                final int skipped = in.skipBytes((int) Math.min(left, 1 << 20));
                if (skipped == 0) {
                    in.readByte(); // 끝까지 왔으면 예외를 냅니다.
                    left--;
                }
                left -= skipped;
            }
        }
    }
}
