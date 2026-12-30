import java.util.Locale

pluginManagement {
    repositories {
        gradlePluginPortal()
        maven("https://repo.papermc.io/repository/maven-public/")
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

if (generateSequence(rootDir) { it.parentFile }.none { it.resolve(".git").exists() }) {
    val errorText = """

        =====================[ 오류 ]=====================
         이 폴더는 Git으로 복제한 저장소가 아닙니다.

         MSHL을 소스에서 빌드하려면 GitHub에서 zip을 받지 말고
         git clone으로 저장소를 복제해야 합니다.

         빌드된 jar는 아래에서 받을 수 있습니다.
         https://github.com/MSHL-Program/MSHLmc/releases
        ===================================================
    """.trimIndent()
    error(errorText)
}

rootProject.name = "mshl"

for (name in listOf("mshl-api", "mshl-server")) {
    val projName = name.lowercase(Locale.ENGLISH)
    include(projName)
}

gradle.lifecycle.beforeProject {
    val mcVersion = providers.gradleProperty("mcVersion").get().trim()
    val paperVersionChannel = providers.gradleProperty("channel").get().trim()
    val paperBuildNumber = providers.environmentVariable("BUILD_NUMBER").orNull?.trim()?.toInt()
    val versionString = if (paperBuildNumber == null) {
        "$mcVersion.local-SNAPSHOT"
    } else {
        "$mcVersion.build.$paperBuildNumber-${paperVersionChannel.lowercase()}"
    }
    version = versionString
}
