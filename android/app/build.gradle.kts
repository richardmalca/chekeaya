plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "pe.yapeaviso"
    compileSdk = 34
    defaultConfig { applicationId = "pe.yapeaviso"; minSdk = 24; targetSdk = 34; versionCode = (findProperty("versionCode") as String?)?.toInt() ?: 1; versionName = (findProperty("versionName") as String?) ?: "1.0" }
    buildTypes {
        release {
            // Firmado con la clave de depuración: sirve para instalar a mano, no para Google Play.
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = false
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    testImplementation("junit:junit:4.13.2")
}
