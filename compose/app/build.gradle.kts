import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// La misma clave que la app actual: sin ella, la 2.0 no podría instalarse encima.
val firma = rootProject.file("../android/signing")

android {
    namespace = "com.suscripciones.calendario"
    compileSdk = 37
    defaultConfig {
        // con «-Psufijo=.prueba» se instala junto a la app de verdad, con datos inventados y sin ver los suyos
        val sufijo = providers.gradleProperty("sufijo").getOrElse("")
        // no se cambia nunca más: para Android sería otra app. Hasta la 4.6.3 era com.suscripciones.calendario, que sigue siendo el del código
        applicationId = "com.adriloma.caudal$sufijo"
        manifestPlaceholders["nombre"] = if (sufijo.isEmpty()) "@string/app_name" else "Caudal (prueba)"
        minSdk = 26
        targetSdk = 37
        versionCode = 60
        // «-Pdrive=http://10.0.2.2:8799»: un APK para el Drive de mentira de drive-falso.mjs. Nunca para publicar.
        val drive = providers.gradleProperty("drive").getOrElse("")
        buildConfigField("String", "DRIVE_FALSO", "\"$drive\"")
        manifestPlaceholders["sinCifrar"] = drive.isNotEmpty()
        versionName = "4.10.1"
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
    testOptions.unitTests.all { it.maxParallelForks = (Runtime.getRuntime().availableProcessors() / 3).coerceIn(1, 6) }
}

kotlin { compilerOptions { allWarningsAsErrors = true } }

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
