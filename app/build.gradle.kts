plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.wedding.guestbook"
    compileSdk = 35
    defaultConfig {
        // ID berbeda dari APK Capacitor lama, supaya app lama (dan videonya) tidak tertimpa.
        applicationId = "com.wedding.guestbook.app"
        minSdk = 29 // shortcut: Android 10+ saja (MediaStore tanpa izin storage); turunkan bila ada tablet lebih tua
        targetSdk = 35
        versionCode = System.getenv("VERSION_CODE")?.toInt() ?: 1
        versionName = "2.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    val camera = "1.5.3"
    implementation("androidx.camera:camera-camera2:$camera")
    implementation("androidx.camera:camera-lifecycle:$camera")
    implementation("androidx.camera:camera-video:$camera")
    implementation("androidx.camera:camera-view:$camera")
    implementation("androidx.appcompat:appcompat:1.7.0")
    testImplementation("junit:junit:4.13.2")
}
