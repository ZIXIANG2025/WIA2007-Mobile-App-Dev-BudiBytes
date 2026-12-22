import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

val localProperties = Properties()
val localPropertiesFile = rootProject.file("local.properties")
if (localPropertiesFile.exists()) {
    localPropertiesFile.inputStream().use(localProperties::load)
}
val geminiApiKey = localProperties.getProperty("GEMINI_API_KEY", "")
val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}
val mapsApiKey: String = localProps.getProperty("MAPS_API_KEY")
    ?: System.getenv("MAPS_API_KEY")
    ?: ""
val escapedMapsApiKey: String = mapsApiKey.replace("\\", "\\\\").replace("\"", "\\\"")
val rawAdminAccessCode: String = (localProps.getProperty("ADMIN_ACCESS_CODE")
    ?: System.getenv("ADMIN_ACCESS_CODE")
    ?: "").trim()
val adminAccessCode: String = if (rawAdminAccessCode.isNotEmpty()) rawAdminAccessCode else "UM-ADMIN-2026"
val escapedAdminAccessCode: String = adminAccessCode.replace("\\", "\\\\").replace("\"", "\\\"")
val googleWebClientId: String = (localProps.getProperty("GOOGLE_WEB_CLIENT_ID")
    ?: System.getenv("GOOGLE_WEB_CLIENT_ID")
    ?: "").trim()
val escapedGoogleWebClientId: String = googleWebClientId.replace("\\", "\\\\").replace("\"", "\\\"")

android {
    namespace = "com.um.rainguard"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.budibytes"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "GEMINI_API_KEY", "\"${geminiApiKey.replace("\\", "\\\\").replace("\"", "\\\"")}\"")
        manifestPlaceholders["MAPS_API_KEY"] = mapsApiKey
        buildConfigField("String", "MAPS_API_KEY", "\"$escapedMapsApiKey\"")
        buildConfigField("String", "ADMIN_ACCESS_CODE", "\"$escapedAdminAccessCode\"")
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"$escapedGoogleWebClientId\"")
    }

    val teamDebugKeystore = rootProject.file("team-debug.keystore")
    if (teamDebugKeystore.exists()) {
        signingConfigs {
            getByName("debug") {
                storeFile = teamDebugKeystore
                storePassword = "android"
                keyAlias = "AndroidDebugKey"
                keyPassword = "android"
            }
        }
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
    // These scenarios require isolated emulator state and ordered process restarts.
    if (providers.gradleProperty("extendedQa").orNull == "true") {
        sourceSets.getByName("androidTest").java.srcDir("src/extendedQa/java")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    implementation(libs.play.services.maps)
    implementation(libs.play.services.auth)
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
    implementation("androidx.room:room-runtime:2.6.1")
    annotationProcessor("androidx.room:room-compiler:2.6.1")
    implementation("androidx.lifecycle:lifecycle-livedata:2.6.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel:2.6.2")
}
