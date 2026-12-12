plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.kapt")
}

android {
    namespace = "com.megatsakti.gigaphonebridge"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.megatsakti.gigaphonebridge"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
        buildConfigField("String", "BRIDGE_API_URL", "\"https://gigaphone-catatan.vercel.app/api/bridge/mutations\"")
        buildConfigField("String", "GIGAPHONE_URL", "\"https://gigaphone-catatan.vercel.app/\"")
        buildConfigField("String", "SEABANK_PACKAGE", "\"id.co.bankbkemobile.digitalbank\"")
    }

    buildFeatures {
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

kapt {
    correctErrorTypes = true
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    kapt("androidx.room:room-compiler:2.6.1")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")

    testImplementation("junit:junit:4.13.2")
}
