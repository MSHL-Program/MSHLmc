package org.dreeam.leaf.config.modules.misc;

import org.dreeam.leaf.config.ConfigModules;
import org.dreeam.leaf.config.EnumConfigCategory;
import org.dreeam.leaf.config.LeafConfig;
import org.dreeam.leaf.config.annotations.Experimental;

import java.util.regex.Pattern;

public class VanillaUsernameCheck extends ConfigModules {

    public String getBasePath() {
        return EnumConfigCategory.MISC.getBaseKeyName() + ".vanilla-username-check";
    }

    @Deprecated
    public static boolean removeAllCheck = false;
    public static boolean enforceSkullValidation = true;
    @Experimental
    public static boolean allowOldPlayersJoin = false;
    public static boolean useUsernameRegex = false;
    private static final String defaultRegexString = "^[a-zA-Z0-9_.]*$";
    public static Pattern usernameRegex = Pattern.compile(defaultRegexString);
    public static boolean shouldSkipNonPlayerNameCheck() { // helper
        return removeAllCheck || useUsernameRegex;
    }

    @Override
    public void onLoaded() {
        removeAllCheck = config.getBoolean(getBasePath() + ".remove-all-check", removeAllCheck, """
                바닐라의 닉네임 검사를 없애 모든 문자를 닉네임으로 허용합니다.
                경고: 안전하지 않으므로 주의해서 사용해야 합니다.""");
        enforceSkullValidation = config.getBoolean(getBasePath() + ".enforce-skull-validation", enforceSkullValidation, "머리 아이템의 이름을 검사해, 잘못된 이름의 머리 때문에 접속이 끊기는 일을 막습니다.");
        allowOldPlayersJoin = config.getBoolean(getBasePath() + ".allow-old-players-join", allowOldPlayersJoin, "닉네임 정규식을 바꾼 뒤에도 기존 플레이어는 새 조건에 맞지 않더라도 들어올 수 있게 합니다.");
        useUsernameRegex = config.getBoolean(getBasePath() + ".use-username-regex", useUsernameRegex, "정규식으로 닉네임을 검사해 정규식에 맞는 문자만 허용합니다.");
        String regexString = config.getString(getBasePath() + ".username-regex", defaultRegexString, """
                닉네임에 허용할 문자를 정하는 정규식입니다.
                기본값: %s""".formatted(defaultRegexString));
        if (!regexString.isBlank()) {
            try {
                usernameRegex = Pattern.compile(regexString);
            } catch (Exception e) {
                LeafConfig.LOGGER.error("Invalid username regex {} found, falling back to default.", regexString, e);
            }
        }
        if (useUsernameRegex && removeAllCheck) {
            LeafConfig.LOGGER.warn("Found conflicting configuration, remove-all-check and use-username-regex cannot be enabled at same time, ignoring remove-all-check...");
            removeAllCheck = false;
        }
    }
}
