plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.example.objectdetection_system"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.objectdetection_system"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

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
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        compose = true
    }
    androidResources {
        noCompress("tflite")
    }
}

dependencies {

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.firebase.crashlytics.buildtools)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.camera.view)
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    // ==========================================
    // 1. NEURAL ENGINE (TensorFlow Lite)
    // Powers the offline YOLOv8 bounding box math
    // ==========================================
    implementation("org.tensorflow:tensorflow-lite:2.16.1")
    implementation("org.tensorflow:tensorflow-lite-support:0.4.4")

    // (Optional but recommended) Allows TFLite to use the phone's GPU for even faster FPS
    implementation("org.tensorflow:tensorflow-lite-gpu:2.16.1")

    // ==========================================
    // 3. CLOUD UPLINK (Retrofit & OkHttp)
    // Packages the JPEG and sends it to your Python FastAPI server
    // ==========================================
    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    // Translates the JSON response from Python back into Kotlin Data Classes
    implementation("com.squareup.retrofit2:converter-gson:2.9.0")
    // The core HTTP engine
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    // (Crucial for debugging) Prints your network requests to the Android Studio Logcat
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")

    // setting storeing using datastore
    implementation("androidx.datastore:datastore-preferences:1.0.0")
}