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

// La versión web va dentro del programa, que la sirve a este ordenador. Es un proyecto de Gradle aparte (compose/web).
val compilarWeb = tasks.register<Exec>("compilarWeb") {
    workingDir = rootProject.projectDir
    val enWindows = System.getProperty("os.name").startsWith("Windows")
    commandLine((if (enWindows) listOf("cmd", "/c", "gradlew.bat") else listOf("sh", "gradlew")) + listOf("-p", "web", "-q", "wasmJsBrowserDistribution"))
    inputs.files(rootProject.fileTree("web/src"), rootProject.fileTree("app/src/main/java"), rootProject.fileTree("app/src/main/res"), rootProject.fileTree("app/src/main/assets"), rootProject.fileTree("skia/src"), rootProject.file("web/build.gradle.kts"))
    inputs.property("version", numero)
    outputs.dir(rootProject.file("web/build/dist/wasmJs/productionExecutable"))
}
val copiarRecursos = tasks.register<Sync>("copiarRecursos") {
    into(recursos)
    from(google)
    // lo mismo que lleva el móvil: la letra, el logo que es una imagen y las notas de versión
    from(rootProject.file("app/src/main/res/font/archivo.ttf"), rootProject.file("app/src/main/res/drawable-nodpi/synergym.png"), rootProject.file("app/src/main/assets/notas.json"), file("iconos/caudal.png"))
    from(compilarWeb) { into("web"); exclude("**/*.map") }
    val v = numero
    inputs.property("version", v)
    doLast { destinationDir.resolve("version.txt").writeText(v) }
}

// Las pantallas y los cálculos son los del móvil. Lo que allí es de Android se queda fuera y aquí tiene su pareja de Windows.
sourceSets.main {
    kotlin.srcDir("../app/src/main/java")
    kotlin.srcDir("../skia/src")
    kotlin.exclude("**/*Android.kt", "**/MainActivity.kt", "**/ChargesWidget.kt", "**/fuera/Avisador.kt", "**/fuera/Google.kt", "**/patrimonio/CifradorDelMovil.kt")
    resources.srcDir(copiarRecursos)
}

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
            // lo que jpackage no ve solo: el servidor que recibe la respuesta de Google, lo que usa JNA y las curvas de HTTPS
            modules("java.instrument", "jdk.httpserver", "jdk.unsupported", "jdk.crypto.ec", "jdk.localedata")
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
