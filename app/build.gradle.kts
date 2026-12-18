plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.jafar.jarviscore7"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.jafar.jarviscore7"
        minSdk = 26
        targetSdk = 35
        versionCode = 7
        versionName = "7.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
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
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.webkit:webkit:1.12.1")

    // CAMERA X
    val cameraXVersion = "1.4.2"

    implementation("androidx.camera:camera-core:$cameraXVersion")
    implementation("androidx.camera:camera-camera2:$cameraXVersion")
    implementation("androidx.camera:camera-lifecycle:$cameraXVersion")
    implementation("androidx.camera:camera-view:$cameraXVersion")

    // ON-DEVICE BARCODE AND QR SCANNING
    implementation("com.google.mlkit:barcode-scanning:17.3.0")

    // ON-DEVICE TEXT RECOGNITION
    implementation("com.google.mlkit:text-recognition:16.0.1")

    // ON-DEVICE OBJECT DETECTION
    implementation("com.google.mlkit:object-detection:17.0.2")

    // ON-DEVICE FACE DETECTION
    implementation("com.google.mlkit:face-detection:16.1.7")
}