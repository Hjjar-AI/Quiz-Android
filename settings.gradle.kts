import java.io.File
import java.security.MessageDigest

pluginManagement {
    val kotlinVersion = "2.4.21"
    // Kotlin 2.4 requires a newer R8 than the AGP 8.5 bundle.
    buildscript {
        repositories { google(); mavenCentral() }
        dependencies { classpath("com.android.tools:r8:9.1.57") }
    }
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
    resolutionStrategy {
        eachPlugin {
            val module = when (requested.id.id) {
                "org.jetbrains.kotlin.android" -> "kotlin-gradle-plugin"
                "org.jetbrains.kotlin.plugin.serialization" -> "kotlin-serialization"
                "org.jetbrains.kotlin.plugin.compose" -> "compose-compiler-gradle-plugin"
                else -> return@eachPlugin
            }
            useModule("org.jetbrains.kotlin:$module:${requested.version ?: kotlinVersion}")
        }
    }
    plugins {
        id("com.android.application") version "8.5.2"
        id("com.android.library") version "8.5.2"
        id("org.jetbrains.kotlin.android") version kotlinVersion
        id("org.jetbrains.kotlin.plugin.serialization") version kotlinVersion
        id("org.jetbrains.kotlin.plugin.compose") version kotlinVersion
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral {
            // Keep metadata and artifacts on the same official endpoint for each CI attempt.
            if (System.getenv("GITHUB_ACTIONS") == "true" &&
                System.getenv("MUKHTABIR_CENTRAL_USE_REPO1") == "true") {
                url = uri("https://repo1.maven.org/maven2/")
            }
        }
    }
}

rootProject.name = "Mukhtabir Android"
include(":app", ":shared", ":demo")
project(":shared").projectDir = file("app/src/shared")
project(":demo").projectDir = file("app/src/demo")


// Follow the effective Gradle home and registered local namespace; preserve portable defaults.
val accountHome = gradle.gradleUserHomeDir
val checkout = settingsDir.canonicalPath
val checkoutId = MessageDigest.getInstance("SHA-256").digest(checkout.toByteArray(Charsets.UTF_8))
    .joinToString("") { "%02x".format(it.toInt() and 0xff) }.take(16)
val accountRoot = if (gradle.extensions.extraProperties.has("androidSharedWorkDirectory"))
    gradle.extensions.extraProperties.get("androidSharedWorkDirectory") as File
else File(accountHome, "mukhtabir/$checkoutId")
if (gradle.startParameter.projectCacheDir == null) gradle.startParameter.projectCacheDir = File(accountRoot, "project-cache")
buildCache {
    local {
        directory = File(accountRoot, "task-cache")
        isEnabled = true
    }
}
