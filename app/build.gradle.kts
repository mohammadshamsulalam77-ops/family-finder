import java.io.File
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val localProperties = Properties()
val localPropertiesFile = File(rootDir, "local.properties")
if (localPropertiesFile.exists()) {
    localPropertiesFile.inputStream().use { localProperties.load(it) }
}

fun firebaseProperty(name: String): String {
    return providers.gradleProperty(name)
        .orElse(providers.environmentVariable(name))
        .orElse(localProperties.getProperty(name) ?: "")
        .get()
}

val firebaseApiKey = firebaseProperty("FIREBASE_API_KEY")
val firebaseAppId = firebaseProperty("FIREBASE_APP_ID")
val firebaseProjectId = firebaseProperty("FIREBASE_PROJECT_ID")
val firebaseAuthDomain = firebaseProperty("FIREBASE_AUTH_DOMAIN")
val firebaseStorageBucket = firebaseProperty("FIREBASE_STORAGE_BUCKET")
val firebaseMessagingSenderId = firebaseProperty("FIREBASE_MESSAGING_SENDER_ID")

fun buildConfigValue(value: String): String {
    return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
}

android {
    namespace = "com.familyfinder.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.familyfinder.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 16
        versionName = "1.13-diagnostic2"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "FIREBASE_API_KEY", buildConfigValue(firebaseApiKey))
        buildConfigField("String", "FIREBASE_APP_ID", buildConfigValue(firebaseAppId))
        buildConfigField("String", "FIREBASE_PROJECT_ID", buildConfigValue(firebaseProjectId))
        buildConfigField("String", "FIREBASE_AUTH_DOMAIN", buildConfigValue(firebaseAuthDomain))
        buildConfigField("String", "FIREBASE_STORAGE_BUCKET", buildConfigValue(firebaseStorageBucket))
        buildConfigField("String", "FIREBASE_MESSAGING_SENDER_ID", buildConfigValue(firebaseMessagingSenderId))
        buildConfigField("Boolean", "DIAGNOSTIC", "true")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
        buildConfig = true
    }
}

dependencies {
    implementation(platform("com.google.firebase:firebase-bom:33.1.2"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-messaging")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("com.google.android.gms:play-services-location:21.3.0")
    testImplementation("junit:junit:4.13.2")
}
