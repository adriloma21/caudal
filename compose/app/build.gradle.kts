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
        // con «-Psufijo=.prueba» se instala junto a la app de verdad, con datos inventados y sin ver los suyos
        val sufijo = providers.gradleProperty("sufijo").getOrElse("")
        applicationId = "com.suscripciones.calendario$sufijo"
        manifestPlaceholders["nombre"] = if (sufijo.isEmpty()) "@string/app_name" else "Caudal (prueba)"
        minSdk = 26
        targetSdk = 37
        // las alphas de la 4.0 llevan todas el mismo número, para poder instalarlas en cualquier orden; quitar al pasar a la estable
        versionCode = if (providers.gradleProperty("alpha").isPresent) 35 else 37
        // «-Pdrive=http://10.0.2.2:8799»: un APK para el Drive de mentira de drive-falso.mjs. Nunca para publicar.
        val drive = providers.gradleProperty("drive").getOrElse("")
        buildConfigField("String", "DRIVE_FALSO", "\"$drive\"")
        manifestPlaceholders["sinCifrar"] = drive.isNotEmpty()
        versionName = "3.12"
        // «-Palpha=2.1-alpha.1», para las versiones de prueba
        providers.gradleProperty("alpha").orNull?.let { versionName = it }
    }
    // sin la clave se puede compilar y probar, pero no hacer el APK
    val hayClave = firma.resolve("signing.properties").exists()
    if (hayClave) signingConfigs {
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
            if (hayClave) signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
    buildFeatures { compose = true; buildConfig = true }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.10.0")
    // la cuenta de Google, para la copia en Drive
    implementation("com.google.android.gms:play-services-auth:22.0.0")
    testImplementation("junit:junit:4.13.2")
}
