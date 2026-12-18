import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Telegram API ক্রেডেনশিয়াল: local.properties / -P / পরিবেশ ভেরিয়েবল (GitHub Secrets) থেকে আসবে
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun cred(name: String, default: String): String =
    (project.findProperty(name) as String?)
        ?: localProps.getProperty(name)
        ?: System.getenv(name)?.takeIf { it.isNotBlank() }
        ?: default

val tgApiId = cred("TG_API_ID", "0")
val tgApiHash = cred("TG_API_HASH", "")

android {
    namespace = "com.telemulti.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.telemulti.app"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"

        buildConfigField("int", "TG_API_ID", tgApiId)
        buildConfigField("String", "TG_API_HASH", "\"$tgApiHash\"")

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    signingConfigs {
        create("release") {
            storeFile = file("telemulti.jks")
            storePassword = "telemulti123"
            keyAlias = "telemulti"
            keyPassword = "telemulti123"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation(platform("androidx.compose:compose-bom:2024.09.02"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
}
