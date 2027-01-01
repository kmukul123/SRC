plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
}

android {
    namespace = "com.cobf.reader.android"
    compileSdk = libs.versions.android.compile.sdk.get().toInt()

    val ciRunNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull()
    val fixedKeystorePath = System.getenv("COBF_DEBUG_KEYSTORE_PATH")?.takeIf { it.isNotBlank() }

    defaultConfig {
        applicationId = "com.cobf.reader.android"
        minSdk = libs.versions.android.min.sdk.get().toInt()
        targetSdk = libs.versions.android.target.sdk.get().toInt()
        versionCode = ciRunNumber ?: 1
        versionName = "1.0.${ciRunNumber ?: 0}"
    }

    if (fixedKeystorePath != null && file(fixedKeystorePath).exists()) {
        signingConfigs {
            getByName("debug") {
                storeFile = file(fixedKeystorePath)
                storePassword = System.getenv("COBF_DEBUG_KEYSTORE_PASS")?.ifBlank { null } ?: "android"
                keyAlias = System.getenv("COBF_DEBUG_KEY_ALIAS")?.ifBlank { null } ?: "androiddebugkey"
                keyPassword = System.getenv("COBF_DEBUG_KEY_PASS")?.ifBlank { null } ?: "android"
            }
        }
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.sqldelight.android.driver)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
}
