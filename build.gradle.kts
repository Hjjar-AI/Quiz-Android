import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import java.io.File
import org.gradle.api.tasks.testing.Test

buildscript {
    // Raise vulnerable transitive versions on the buildscript classpath only.
    val minimumVersions = mapOf(
        "com.google.guava:guava" to "33.7.2-jre",
        "com.google.protobuf:protobuf-java" to "3.25.8",
        "com.google.protobuf:protobuf-java-util" to "3.25.8",
        "commons-io:commons-io" to "2.22.0",
        "org.apache.commons:commons-compress" to "1.28.0",
        "org.bitbucket.b_c:jose4j" to "0.9.7",
        "org.jdom:jdom2" to "2.0.6.1",
    )
    configurations.classpath {
        resolutionStrategy.eachDependency {
            val requestedVersion = requested.version ?: return@eachDependency
            val minimumVersion = when {
                requested.group == "io.netty" && requestedVersion.startsWith("4.1.") -> "4.1.137.Final"
                requested.group == "org.bouncycastle" && requested.name.endsWith("-jdk18on") -> "1.85"
                else -> minimumVersions["${requested.group}:${requested.name}"] ?: return@eachDependency
            }
            val current = requestedVersion.substringBefore('-').substringBefore(".Final").split('.')
                .map { it.toIntOrNull() ?: return@eachDependency }
            val minimum = minimumVersion.substringBefore('-').substringBefore(".Final").split('.')
                .map { it.toInt() }
            // JDOM uses a fourth numeric component. Leave newer requests intact.
            val difference = (0 until maxOf(current.size, minimum.size)).firstOrNull {
                current.getOrElse(it) { 0 } != minimum.getOrElse(it) { 0 }
            }
            if (difference != null && current.getOrElse(difference) { 0 } < minimum.getOrElse(difference) { 0 }) {
                useVersion(minimumVersion)
                because("Buildscript dependency security update")
            }
        }
    }
}

plugins {
    id("com.android.application") apply false
    id("com.android.library") apply false
    id("org.jetbrains.kotlin.android") apply false
    id("org.jetbrains.kotlin.plugin.serialization") apply false
    id("org.jetbrains.kotlin.plugin.compose") apply false
}

// Settings has already selected the account/checkout cache namespace.
val accountBuildRoot = requireNotNull(gradle.startParameter.projectCacheDir).parentFile.resolve("build")
val hostedVerification = providers.environmentVariable("GITHUB_ACTIONS").orNull == "true"
allprojects {
    val module = if (path == ":") "root" else path.removePrefix(":").replace(':', '/')
    layout.buildDirectory.set(accountBuildRoot.resolve(module))
    if (hostedVerification) {
        tasks.withType<Test>().configureEach {
            // Robolectric resolves Android runtimes independently of Gradle's repositories.
            systemProperty("robolectric.dependency.repo.url", "https://repo.maven.apache.org/maven2")
        }
    }
}

val accountHome = file(System.getProperty("user.home"))
val xdgConfig = providers.environmentVariable("XDG_CONFIG_HOME").orNull?.let(::File)
    ?: File(accountHome, ".config")
val xdgDesktop = File(xdgConfig, "user-dirs.dirs").takeIf { it.isFile }?.readLines()
    ?.firstOrNull { it.trimStart().startsWith("XDG_DESKTOP_DIR=") }?.substringAfter('=')?.trim()
    ?.removeSurrounding("\"")?.replace("\$HOME", accountHome.path)?.replace("\${HOME}", accountHome.path)
val desktopDirectory = providers.gradleProperty("mukhtabir.desktopDir").orNull
    ?: providers.environmentVariable("MUKHTABIR_DESKTOP_DIR").orNull
    ?: xdgDesktop?.takeIf { File(it).isAbsolute && File(it) != accountHome }
    ?: File(accountHome, "Desktop").path
require(File(desktopDirectory).isAbsolute) { "Desktop export directory must be absolute." }

mapOf(":app" to "Mukhtabir", ":demo" to "Mukhtabir/demo").forEach { (modulePath, exportPath) ->
    val module = project(modulePath)
    module.plugins.withId("com.android.application") {
        val androidComponents = module.extensions.getByType<ApplicationAndroidComponentsExtension>()
        androidComponents.onVariants(androidComponents.selector().all()) { variant ->
            val suffix = variant.name.replaceFirstChar { it.uppercaseChar() }
            val versionName = variant.outputs.single().versionName
            // Use the packaging task's artifact provider so a failed build cannot export an old APK.
            val apkExport = module.tasks.register<Copy>("export${suffix}Apk") {
                group = "build"
                description = "Copy packaged APKs to this account's Desktop."
                from(variant.artifacts.get(SingleArtifact.APK))
                include("*.apk")
                into(File(desktopDirectory, "$exportPath/${variant.name}"))
                rename("^(.+\\.apk)$", "Mukhtabir-${versionName.get()}-\$1")
            }
            module.tasks.matching { it.name == "assemble$suffix" || it.name == "install$suffix" }
                .configureEach { dependsOn(apkExport) }

            if (modulePath == ":app") {
                val bundleExport = module.tasks.register<Copy>("export${suffix}Bundle") {
                    group = "build"
                    description = "Copy packaged AABs to this account's Desktop."
                    from(variant.artifacts.get(SingleArtifact.BUNDLE))
                    include("*.aab")
                    into(File(desktopDirectory, "$exportPath/bundles/${variant.name}"))
                    rename("^(.+\\.aab)$", "Mukhtabir-${versionName.get()}-\$1")
                }
                module.tasks.matching { it.name == "bundle$suffix" }.configureEach { dependsOn(bundleExport) }
            }
        }
    }
}
