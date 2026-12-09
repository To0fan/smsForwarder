plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.smsforwarder"
    compileSdk = 35

	defaultConfig {
		applicationId = "com.smsforwarder.toofan"
		minSdk = 26
		targetSdk = 33
		versionCode = 2
		versionName = "1.0.1"
	}

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}
