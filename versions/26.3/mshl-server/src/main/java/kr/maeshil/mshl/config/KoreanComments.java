package kr.maeshil.mshl.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.yaml.snakeyaml.Yaml;

/**
 * 설정 파일에 적을 한국어 설명입니다. 원본(Leaf)의 설정 코드는 그대로 두고, 설정 경로로 설명을 찾아 바꿉니다.
 * 한국어 설명이 없는 항목은 영어 설명을 그대로 씁니다.
 */
public final class KoreanComments {
    private static final Map<String, String> COMMENTS = load();

    private KoreanComments() {
    }

    public static @Nullable String pick(final String path, final String... original) {
        final String korean = COMMENTS.get(path);
        return korean != null ? korean : original.length == 0 ? null : original[0];
    }

    private static Map<String, String> load() {
        try (InputStream in = KoreanComments.class.getResourceAsStream("/mshl-comments-ko.yml")) {
            return in == null ? Map.of() : new Yaml().load(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (final IOException exception) {
            return Map.of(); // 설명이 없어도 서버는 켤 수 있습니다.
        }
    }
}
