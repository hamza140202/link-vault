plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    id("kotlin-kapt")
}

android {
    namespace = "com.momostack.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.momostack.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 25
        versionName = "1.0.16"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
        ndk {
            abiFilters.add("arm64-v8a")
        }
    }

    signingConfigs {
        create("release") {
            // Signing material lives outside the repo: set the env vars (CI secrets)
            // or put the values in keystore.properties at the repo root, which is gitignored.
            val propsFile = rootProject.file("keystore.properties")
            val props = java.util.Properties().apply {
                if (propsFile.exists()) propsFile.inputStream().use { load(it) }
            }
            fun setting(key: String, env: String, fallback: String? = null): String =
                System.getenv(env) ?: props.getProperty(key) ?: fallback
                    ?: error("Release signing needs $env or $key in keystore.properties")
            storeFile = file(setting("storeFile", "MOMOSTACK_KEYSTORE_PATH", "keystore/release.keystore"))
            storePassword = setting("storePassword", "MOMOSTACK_STORE_PASSWORD")
            keyAlias = setting("keyAlias", "MOMOSTACK_KEY_ALIAS", "momostack")
            keyPassword = setting("keyPassword", "MOMOSTACK_KEY_PASSWORD")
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
            signingConfig = signingConfigs.getByName("release")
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

    // Testing
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    debugImplementation(libs.androidx.ui.tooling)
}
