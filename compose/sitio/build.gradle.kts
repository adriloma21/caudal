plugins {
    kotlin("multiplatform") version "2.4.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21"
    id("org.jetbrains.kotlin.plugin.serialization") version "2.4.21"
    id("org.jetbrains.compose") version "1.13.0"
}

repositories { google(); mavenCentral() }

val app = file("../app")

// Los cálculos, los datos y el estado son los mismos archivos del móvil. Sus pantallas no: la web tiene las suyas.
val delMovil = tasks.register<Sync>("codigoDelMovil") {
    from(app.resolve("src/main/java")) {
        val c = "com/suscripciones/calendario"
        include("$c/cobros/**", "$c/datos/**", "$c/comun/**", "$c/patrimonio/*.kt", "$c/Modelo.kt", "$c/ModeloPatrimonio.kt", "$c/Aparato.kt", "$c/Movil.kt", "$c/Ejemplo.kt", "$c/EjemploParaVer.kt",
            "$c/ui/Marcas.kt", "$c/ui/Iconos.kt", "$c/ui/Servicios.kt", "$c/fuera/Avisos.kt", "$c/pantallas/patrimonio/Textos.kt", "$c/pantallas/patrimonio/ListaBancos.kt", "$c/pantallas/patrimonio/ListaLogos.kt", "$c/pantallas/patrimonio/Frases.kt")
        exclude("**/*Android.kt", "**/*Jvm.kt", "**/CifradorDelMovil.kt")
    }
    into(layout.buildDirectory.dir("delMovil"))
}

// el logo de Synergym, las novedades y el número de versión son los de la app del móvil.
// La letra es la misma, en woff2 (pesa menos de un tercio) y guardada en resources: si cambia la del móvil, hay que volver a convertirla.
val numero = Regex("versionName = \"(.+?)\"").find(app.resolve("build.gradle.kts").readText())!!.groupValues[1]
val recursosDelMovil = tasks.register<Sync>("recursosDelMovil") {
    from(app.resolve("src/main/res/drawable-nodpi/synergym.png"))
    from(app.resolve("src/main/assets/notas.json"))
    val v = numero
    inputs.property("version", v)
    into(layout.buildDirectory.dir("recursos"))
    doLast { destinationDir.resolve("version.txt").writeText(v) }
}

// lo que Compose añade para depurar (archivo y línea de cada pieza): aquí solo hace que la página pese más
composeCompiler { includeSourceInformation = false; includeTraceMarkers = false }

kotlin {
    compilerOptions { allWarningsAsErrors = true }
    js(IR) {
        outputModuleName = "caudal"
        // los tests los lanza probar.mjs: sin esto se bajan Karma y Mocha, con sus alertas de seguridad
        browser { commonWebpackConfig { outputFileName = "caudal.js" }; testTask { enabled = false } }
        // los Long como BigInt del navegador: sin esto cada uno es un objeto, y los cálculos de Patrimonio y Compose crean millones
        compilerOptions { target.set("es2015"); freeCompilerArgs.add("-Xes-long-as-bigint") }
        binaries.executable()
    }
    sourceSets {
        all { languageSettings.optIn("kotlin.js.ExperimentalWasmJsInterop") }
        jsMain {
            kotlin.srcDir(delMovil)
            resources.srcDir(recursosDelMovil)
            dependencies {
                implementation("org.jetbrains.compose.runtime:runtime:1.13.0")
                implementation("org.jetbrains.compose.runtime:runtime-saveable:1.13.0")
                implementation("org.jetbrains.compose.html:html-core:1.13.0")
                implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.10.0")
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
            }
        }
        // los mismos tests del móvil, menos los de lo que aquí no está: sus pantallas y lo que solo sabe hacer una máquina de Java
        jsTest {
            kotlin.srcDir(app.resolve("src/test/java"))
            kotlin.exclude("**/*Jvm*.kt", "**/pantallas/*Test.kt")
            dependencies { implementation(kotlin("test")) }
        }
    }
}
