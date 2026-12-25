import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

// Una sola versión para el móvil y el ordenador: la de la app de Android.
val numero = Regex("versionName = \"([^\"]+)\"").find(rootProject.file("app/build.gradle.kts").readText())!!.groupValues[1]

kotlin { jvmToolchain(21) }

// El cliente de Google para ordenador no está en el repositorio: va junto a la firma. Sin él se compila, pero no conecta con Drive.
val google = rootProject.file("../android/signing/google-escritorio.json")
val recursos = layout.buildDirectory.dir("recursos-privados")
val copiarGoogle = tasks.register<Sync>("copiarGoogle") { from(google); into(recursos) }
sourceSets.main { resources.srcDir(copiarGoogle) }

dependencies {
    implementation(compose.desktop.currentOs)
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.10.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.2")
    // lo de Windows que Java no trae: el cifrado de la cuenta (DPAPI) y el registro
    implementation("net.java.dev.jna:jna-platform:5.19.1")
    testImplementation("junit:junit:4.13.2")
}

compose.desktop {
    application {
        mainClass = "com.suscripciones.calendario.escritorio.PrincipalKt"
        nativeDistributions {
            targetFormats(TargetFormat.Msi)
            packageName = "Caudal"
            // Windows pide tres números: «3.10» es «3.10.0»
            packageVersion = (numero.substringBefore('-').split('.') + listOf("0", "0")).take(3).joinToString(".")
            description = "Suscripciones y patrimonio"
            vendor = "Caudal"
            // el servidor que recibe la respuesta de Google
            modules("jdk.httpserver")
            windows {
                iconFile.set(project.file("iconos/caudal.ico"))
                // sin permisos de administrador; el mismo identificador siempre, para que una versión nueva sustituya a la anterior
                perUserInstall = true
                menu = true
                menuGroup = "Caudal"
                shortcut = true
                upgradeUuid = "6f0d6a0e-6c57-4f0a-9d55-2b6b0c6a9a41"
            }
        }
    }
}
