import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// La misma clave que la app actual: sin ella, la 2.0 no podría instalarse encima.
val firma = rootProject.file("../android/signing")

android {
    namespace = "com.suscripciones.calendario"
    compileSdk = 37
    defaultConfig {
        // otro identificador: se instala junto a la app de verdad y no ve sus datos
        applicationId = "com.suscripciones.calendario" + (providers.gradleProperty("sufijo").orNull ?: ".prueba")
        minSdk = 26
        targetSdk = 37
        versionCode = (providers.gradleProperty("numero").orNull ?: "4").toInt()
        versionName = "2.0-prueba4"
    }
    signingConfigs {
        create("release") {
            val clave = Properties().apply { firma.resolve("signing.properties").inputStream().use { load(it) } }.getProperty("password")
            storeFile = firma.resolve("release.p12")
            storeType = "PKCS12"
            storePassword = clave
            keyAlias = "app"
            keyPassword = clave
        }
    }
    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
    buildFeatures { compose = true }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.10.0")
    testImplementation("junit:junit:4.13.2")
}
