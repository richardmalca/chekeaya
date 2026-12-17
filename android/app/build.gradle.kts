plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.lumekostudio.chekeaya"
    compileSdk = 34
    defaultConfig { applicationId = "com.lumekostudio.chekeaya"; minSdk = 24; targetSdk = 34; versionCode = (findProperty("versionCode") as String?)?.toInt() ?: 1; versionName = (findProperty("versionName") as String?) ?: "1.0" }
    signingConfigs {
        create("chekeaya") {
            // Debe ser SIEMPRE la misma clave: Android solo actualiza una app con la clave con la que se instaló.
            // En GitHub Actions llega por CHEKEAYA_KEYSTORE; en tu PC es la clave de depuración.
            storeFile = file(System.getenv("CHEKEAYA_KEYSTORE") ?: "${System.getProperty("user.home")}/.android/debug.keystore")
            storePassword = "android"; keyAlias = "androiddebugkey"; keyPassword = "android"
        }
    }
    buildTypes {
        release {
            // Sirve para instalar a mano; para Google Play haría falta una clave propia.
            signingConfig = signingConfigs.getByName("chekeaya")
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
