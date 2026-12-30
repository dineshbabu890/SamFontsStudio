import java.io.File

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.chaquo.python")
}

android {
    namespace = "com.dinesh.samfonts"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.dinesh.samfonts"
        minSdk = 29
        targetSdk = 36
        versionCode = 8
        versionName = "1.4.0"

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    kotlinOptions {
        jvmTarget = "21"
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/versions/9/OSGI-INF/MANIFEST.MF"
        }
    }
}

chaquopy {
    defaultConfig {
        version = "3.11"
        pip {
            install("fonttools==4.55.3")
        }
    }
}

// Automatically compile a real Samsung FlipFont template APK using the Android SDK's aapt2
// so on-device APK generation has a 100% valid binary AndroidManifest.xml and resources.arsc.
val generateFlipFontTemplate by tasks.registering {
    val outApk = layout.projectDirectory.file("src/main/assets/flipfont_template.apk").asFile
    outputs.file(outApk)

    doLast {
        val sdkDir = android.sdkDirectory
        val buildToolsDir = File(sdkDir, "build-tools")
        val latestBuildTools = buildToolsDir.listFiles()
            ?.filter { it.isDirectory && File(it, "aapt2").exists() }
            ?.maxByOrNull { it.name }
            ?: error("Could not locate aapt2 in ${buildToolsDir.absolutePath}")
        val aapt2 = File(latestBuildTools, "aapt2").absolutePath
        val androidJar = File(sdkDir, "platforms/android-${android.compileSdk}/android.jar").absolutePath

        val workDir = layout.buildDirectory.dir("tmp/flipfont_template").get().asFile
        workDir.deleteRecursively()
        val resValuesDir = File(workDir, "res/values").apply { mkdirs() }
        val manifestFile = File(workDir, "AndroidManifest.xml")
        val compiledResZip = File(workDir, "res.zip")

        // Fixed-length 40-char package name and 32-char display label for zero-offset binary patching
        manifestFile.writeText(
            """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="com.monotype.android.font.sf000000000000"
                android:versionCode="1"
                android:versionName="1.0">
                <uses-sdk android:minSdkVersion="21" android:targetSdkVersion="34" />
                <application
                    android:label="@string/app_name"
                    android:hasCode="false"
                    android:extractNativeLibs="false" />
            </manifest>
            """.trimIndent()
        )

        File(resValuesDir, "strings.xml").writeText(
            """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <string name="app_name">SAMFONT_NAME_PLACEHOLDER_0000000</string>
            </resources>
            """.trimIndent()
        )

        outApk.parentFile.mkdirs()

        val compileProc = ProcessBuilder(
            aapt2, "compile", "--dir", File(workDir, "res").absolutePath, "-o", compiledResZip.absolutePath
        ).inheritIO().start()
        check(compileProc.waitFor() == 0) { "aapt2 compile failed for flipfont_template" }

        val linkProc = ProcessBuilder(
            aapt2, "link",
            "-o", outApk.absolutePath,
            "-I", androidJar,
            "--manifest", manifestFile.absolutePath,
            compiledResZip.absolutePath
        ).inheritIO().start()
        check(linkProc.waitFor() == 0) { "aapt2 link failed for flipfont_template" }
    }
}

tasks.named("preBuild") {
    dependsOn(generateFlipFontTemplate)
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.02.00")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.documentfile:documentfile:1.0.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.window:window:1.3.0")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    // On-device V2/V3 APK signing for Samsung FlipFont packages
    implementation("com.android.tools.build:apksig:8.9.1")
    implementation("org.bouncycastle:bcprov-jdk18on:1.79")
    implementation("org.bouncycastle:bcpkix-jdk18on:1.79")
}
