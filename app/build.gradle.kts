import java.net.URI
import java.security.MessageDigest

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "app.velthar"
    compileSdk = 37

    defaultConfig {
        applicationId = "app.velthar"
        minSdk = 26
        targetSdk = 35
        versionCode = 47
        versionName = "0.33.0"
        // On-device AI runtime: 64-bit ARM phones only (keeps the APK small).
        ndk { abiFilters += listOf("arm64-v8a") }
        // A preview that lives next to the real app, with its own data: ./gradlew assembleRelease -Pvelthar.preview
        val preview = project.hasProperty("velthar.preview")
        if (preview) { applicationIdSuffix = ".preview"; versionNameSuffix = "-preview" }
        manifestPlaceholders["appLabel"] = if (preview) "Velthar Vorschau" else "Velthar"
    }

    // One fixed key for every build: CI used a new random debug key per run, so Android refused each
    // update ("conflicts with an already installed app"). The key and password come from GitHub secrets
    // (VELTHAR_KEYSTORE_B64 / VELTHAR_KEYSTORE_PASSWORD), never from the repo.
    val sideloadPassword = System.getenv("VELTHAR_KEYSTORE_PASSWORD")
    signingConfigs {
        create("sideload") {
            storeFile = file(System.getenv("VELTHAR_KEYSTORE") ?: "${System.getProperty("user.home")}/.android/velthar-sideload.p12")
            storeType = "pkcs12"
            storePassword = sideloadPassword
            keyAlias = "velthar"
            keyPassword = sideloadPassword
        }
    }

    buildTypes {
        release {
            // R8 strips unused code (most of the icon set, unused library parts): smaller APK, faster install.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Without the secret (e.g. a fork) fall back to the debug key so the build still works.
            signingConfig = signingConfigs.getByName(if (sideloadPassword != null) "sideload" else "debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2/")
                it.maxHeapSize = "3g"
                it.systemProperty("roborazzi.test.record", "true")
                // Ordinary tests never reach the internet (ai/Net.kt); only the opt-in ones below do.
                if (!project.hasProperty("velthar.netTests") && !project.hasProperty("velthar.liveAi")) it.systemProperty("velthar.offline", "true")
                // Opt-in network tests (real voice download): ./gradlew testDebugUnitTest -Pvelthar.netTests
                if (project.hasProperty("velthar.netTests")) {
                    it.systemProperty("velthar.netTests", "true")
                    it.systemProperty("velthar.voicePacks", (project.findProperty("velthar.voicePacks") ?: "").toString())   // e.g. de-big,fr-small
                    it.systemProperty("velthar.voiceOut", project.findProperty("velthar.voiceOut")?.toString() ?: "")
                    project.findProperty("velthar.sherpaLinux")?.let { d -> it.systemProperty("java.library.path", d.toString()) }
                }   // write screenshots to app/build/outputs/roborazzi
                // Opt-in live AI test (real prompts against a free model): ./gradlew testDebugUnitTest -Pvelthar.liveAi --tests '*LiveAiTest*'
                if (project.hasProperty("velthar.liveAi")) {
                    it.systemProperty("velthar.liveAi", "true")
                    it.systemProperty("velthar.liveOut", layout.buildDirectory.dir("live-ai").get().asFile.absolutePath)
                    it.outputs.upToDateWhen { false }
                }
            }
        }
    }
    // Offline neural voices (Supertonic 3 via sherpa-onnx): the official prebuilt JNI library, fetched at build time.
    sourceSets["main"].jniLibs.srcDir(layout.buildDirectory.dir("sherpa/jniLibs").get().asFile)
    packaging {
        // Store native libraries compressed: much smaller APK (Android unpacks them once at install).
        jniLibs { useLegacyPackaging = true }
        resources {
            excludes += setOf(
                "META-INF/DEPENDENCIES", "META-INF/LICENSE*", "META-INF/NOTICE*",
                "META-INF/INDEX.LIST", "META-INF/*.kotlin_module", "META-INF/versions/9/OSGI-INF/MANIFEST.MF"
            )
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.09.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    // Material 3 Expressive (MaterialExpressiveTheme, shape morphing, LoadingIndicator, button groups)
    implementation("androidx.compose.material3:material3:1.5.0-rc01")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.2")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.19.0")
    implementation("androidx.work:work-runtime-ktx:2.12.0")   // daily notifications
    implementation("com.google.mediapipe:tasks-vision-image-generator:0.10.26.1")   // on-device Stable Diffusion
    // MediaPipe's classes call Any.Builder.build() as in full protobuf, but its POM pulls protobuf-javalite,
    // which lacks that method (google-ai-edge/mediapipe#6348). Full protobuf-java also contains the lite runtime.
    implementation("com.google.protobuf:protobuf-java:4.26.1")   // same version MediaPipe declares

    testImplementation("junit:junit:4.13.2")
    // Screenshot tests on the JVM (renders real Compose UI via Robolectric)
    testImplementation("org.robolectric:robolectric:4.17")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.77.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.77.0")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

configurations.configureEach { exclude(group = "com.google.protobuf", module = "protobuf-javalite") }

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        optIn.addAll(
            "androidx.compose.material3.ExperimentalMaterial3Api",
            "androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
            "androidx.compose.foundation.layout.ExperimentalLayoutApi",
        )
    }
}


// ---------------------------------------------------------------- sherpa-onnx native library
// Official k2-fsa release (static onnxruntime) from GitHub. Not the Hugging Face mirror: its file for 2.0.4 is a different build.
// Pinned version + SHA-256 so the build is reproducible and a tampered download fails the build.
val sherpaVersion = "2.0.4"
val sherpaSha256 = "f2959b88ede92654116c19da10b0acc25022bbe399c289c257e080be3b15d77b"
val fetchSherpa by tasks.registering {
    val outDir = layout.buildDirectory.dir("sherpa/jniLibs/arm64-v8a")
    inputs.property("version", sherpaSha256)
    val archive = layout.buildDirectory.file("sherpa/sherpa-onnx-$sherpaVersion.tar.bz2")
    outputs.dir(outDir)
    doLast {
        val tar = archive.get().asFile
        if (!tar.exists() || sha256(tar) != sherpaSha256) {
            tar.parentFile.mkdirs()
            val url = "https://github.com/k2-fsa/sherpa-onnx/releases/download/v$sherpaVersion/sherpa-onnx-v$sherpaVersion-android-static-link-onnxruntime.tar.bz2"
            URI(url).toURL().openStream().use { input -> tar.outputStream().use { input.copyTo(it) } }
        }
        val got = sha256(tar)
        check(got == sherpaSha256) { "sherpa-onnx download checksum mismatch: $got" }
        copy {
            from(tarTree(resources.bzip2(tar))) { include("**/arm64-v8a/libsherpa-onnx-jni.so") }
            into(outDir)
            eachFile { path = name }
            includeEmptyDirs = false
        }
    }
}
fun sha256(f: File): String = MessageDigest.getInstance("SHA-256").digest(f.readBytes()).joinToString("") { "%02x".format(it) }
tasks.named("preBuild") { dependsOn(fetchSherpa) }
