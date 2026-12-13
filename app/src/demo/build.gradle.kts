import java.io.StringReader
import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("org.jetbrains.kotlin.plugin.compose")
}

val storedVersion = Properties().apply {
    load(StringReader(providers.fileContents(rootProject.layout.projectDirectory.file("gradle/app-version.properties")).asText.get()))
}

android {
    namespace = "com.mukhtabir.android.demo"
    compileSdk = 34

    sourceSets.getByName("main").setRoot(".")
    sourceSets.getByName("test").setRoot("test")

    defaultConfig {
        applicationId = "com.mukhtabir.android.demo"
        minSdk = 23
        targetSdk = 34
        versionCode = storedVersion.getProperty("versionCode").toInt()
        versionName = storedVersion.getProperty("versionName")
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    bundle {
        language { enableSplit = false }
    }

    buildTypes {
        getByName("debug") {
            isPseudoLocalesEnabled = true
        }
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.18.1")
    implementation(project(":shared"))
    implementation("androidx.activity:activity-compose:1.8.2")
    implementation("androidx.navigation:navigation-compose:2.10.2")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
}
