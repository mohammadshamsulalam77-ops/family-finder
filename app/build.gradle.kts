plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val firebaseApiKey = providers.gradleProperty("FIREBASE_API_KEY").orElse("")
val firebaseAppId = providers.gradleProperty("FIREBASE_APP_ID").orElse("")
val firebaseProjectId = providers.gradleProperty("FIREBASE_PROJECT_ID").orElse("")
val firebaseAuthDomain = providers.gradleProperty("FIREBASE_AUTH_DOMAIN").orElse("")
val firebaseStorageBucket = providers.gradleProperty("FIREBASE_STORAGE_BUCKET").orElse("")
val firebaseMessagingSenderId = providers.gradleProperty("FIREBASE_MESSAGING_SENDER_ID").orElse("")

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
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "FIREBASE_API_KEY", buildConfigValue(firebaseApiKey.get()))
        buildConfigField("String", "FIREBASE_APP_ID", buildConfigValue(firebaseAppId.get()))
        buildConfigField("String", "FIREBASE_PROJECT_ID", buildConfigValue(firebaseProjectId.get()))
        buildConfigField("String", "FIREBASE_AUTH_DOMAIN", buildConfigValue(firebaseAuthDomain.get()))
        buildConfigField("String", "FIREBASE_STORAGE_BUCKET", buildConfigValue(firebaseStorageBucket.get()))
        buildConfigField("String", "FIREBASE_MESSAGING_SENDER_ID", buildConfigValue(firebaseMessagingSenderId.get()))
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
    implementation("com.google.firebase:firebase-functions")
    implementation("com.google.firebase:firebase-messaging")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("com.google.android.gms:play-services-location:21.3.0")
    testImplementation("junit:junit:4.13.2")
}
