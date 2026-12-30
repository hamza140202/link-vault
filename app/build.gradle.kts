import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    id("kotlin-kapt")
}

android {
    namespace = "com.momostack.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.momostack.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 35
        versionName = "1.3.3"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    // ABI splits: a phone downloads one architecture, not four. arm64-v8a and armeabi-v7a are the
    // device ABIs; x86_64 stays for the CI emulator and is never published. The universal APK is
    // built for the GitHub release and for stores that take a single file.
    splits {
        abi {
            // AGP refuses to build an AAB and split APKs in one invocation (issuetracker 402800800),
            // so the bundle step turns splits off with -PnoAbiSplits.
            isEnable = !project.hasProperty("noAbiSplits")
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64")
            isUniversalApk = true
        }
    }

    signingConfigs {
        create("release") {
            // Signing material never lives in this repository. CI supplies it through
            // environment variables, a local build can use keystore.properties at the repo
            // root (gitignored), and with neither present the release build comes out
            // unsigned so that anyone can still build and test the app.
            val propsFile = rootProject.file("keystore.properties")
            val props = Properties().apply {
                if (propsFile.exists()) propsFile.inputStream().use { load(it) }
            }
            fun setting(key: String, env: String): String? =
                System.getenv(env) ?: props.getProperty(key)

            val storePath = setting("storeFile", "MOMOSTACK_KEYSTORE_PATH")
            val storePass = setting("storePassword", "MOMOSTACK_STORE_PASSWORD")
            val alias = setting("keyAlias", "MOMOSTACK_KEY_ALIAS")
            val keyPass = setting("keyPassword", "MOMOSTACK_KEY_PASSWORD")

            if (storePath != null && storePass != null && alias != null && keyPass != null) {
                storeFile = file(storePath)
                storePassword = storePass
                keyAlias = alias
                keyPassword = keyPass
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("release").takeIf { it.storeFile != null }
        }
        debug {
            applicationIdSuffix = ".debug"
            isDebuggable = true
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.coil.compose)

    // Room
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    kapt(libs.androidx.room.compiler)

    // WorkManager
    implementation(libs.androidx.work.runtime.ktx)

    // OkHttp & Jsoup
    implementation(libs.okhttp)
    implementation(libs.jsoup)

    // Kotlinx Serialization
    implementation(libs.kotlinx.serialization.json)

    // ML Kit On-Device Text Recognition
    implementation(libs.mlkit.text.recognition)

    // Crash reporting only (errors, no tracing/analytics). Manual init with
    // PII scrubbing and a user opt-out; see CrashReporting.kt.
    implementation(libs.sentry.android)

    // Play Core in-app updates (flexible flow): check on launch, download in
    // the background, restart snackbar when ready. No-op on non-Play installs.
    implementation(libs.play.app.update)

    // Testing
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    debugImplementation(libs.androidx.ui.tooling)
}
