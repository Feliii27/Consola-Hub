plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

configurations.all {
    resolutionStrategy {
        force(
            "androidx.core:core:1.12.0",
            "androidx.core:core-ktx:1.12.0",
            "androidx.activity:activity:1.8.2",
            "androidx.activity:activity-ktx:1.8.2"
        )
    }
}

dependencies {
    implementation("androidx.core:core-ktx") {
        version {
            strictly("1.12.0")
        }
    }
    implementation("androidx.core:core") {
        version {
            strictly("1.12.0")
        }
    }
    implementation("androidx.activity:activity-ktx") {
        version {
            strictly("1.8.2")
        }
    }
    implementation("androidx.activity:activity") {
        version {
            strictly("1.8.2")
        }
    }
}

android {
    namespace = "com.tulauncher.consola"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.tulauncher.consola"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}
