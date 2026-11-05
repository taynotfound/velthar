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
        versionCode = 11
        versionName = "0.10.0"
        // On-device AI runtime: 64-bit ARM phones only (keeps the APK small).
        ndk { abiFilters += listOf("arm64-v8a") }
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
                it.systemProperty("roborazzi.test.record", "true")   // write screenshots to app/build/outputs/roborazzi
            }
        }
    }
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
