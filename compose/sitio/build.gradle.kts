plugins {
    kotlin("multiplatform") version "2.4.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21"
    id("org.jetbrains.compose") version "1.13.0"
}

repositories { google(); mavenCentral() }

val app = file("../app")

// Los cálculos, los datos y el estado son los mismos archivos del móvil. Sus pantallas no: la web tiene las suyas.
val delMovil = tasks.register<Sync>("codigoDelMovil") {
    from(app.resolve("src/main/java")) {
        val c = "com/suscripciones/calendario"
        include("$c/cobros/**", "$c/datos/**", "$c/patrimonio/*.kt", "$c/Modelo.kt", "$c/ModeloPatrimonio.kt", "$c/Aparato.kt", "$c/Movil.kt", "$c/Ejemplo.kt",
            "$c/ui/Marcas.kt", "$c/ui/Iconos.kt", "$c/ui/Servicios.kt", "$c/fuera/Toque.kt", "$c/pantallas/patrimonio/Textos.kt", "$c/pantallas/patrimonio/ListaBancos.kt", "$c/pantallas/patrimonio/ListaLogos.kt", "$c/pantallas/patrimonio/Frases.kt")
        exclude("**/*Android.kt", "**/*Jvm.kt", "**/CifradorDelMovil.kt")
    }
    into(layout.buildDirectory.dir("delMovil"))
}

// la letra, el logo de Synergym, las novedades y el número de versión son los de la app del móvil
val numero = Regex("versionName = \"(.+?)\"").find(app.resolve("build.gradle.kts").readText())!!.groupValues[1]
val recursosDelMovil = tasks.register<Sync>("recursosDelMovil") {
    from(app.resolve("src/main/res/font/archivo.ttf"))
    from(app.resolve("src/main/res/drawable-nodpi/synergym.png"))
    from(app.resolve("src/main/assets/notas.json"))
    val v = numero
    inputs.property("version", v)
    into(layout.buildDirectory.dir("recursos"))
    doLast { destinationDir.resolve("version.txt").writeText(v) }
}

kotlin {
    js(IR) {
        outputModuleName = "caudal"
        browser { commonWebpackConfig { outputFileName = "caudal.js" } }
        compilerOptions { target.set("es2015") }
        binaries.executable()
    }
    sourceSets {
        all { languageSettings.optIn("kotlin.js.ExperimentalWasmJsInterop") }
        jsMain {
            kotlin.srcDir(delMovil)
            kotlin.srcDir("../web/src/wasmJsMain/kotlin/java")
            resources.srcDir(recursosDelMovil)
            dependencies {
                implementation("org.jetbrains.compose.runtime:runtime:1.13.0")
                implementation("org.jetbrains.compose.html:html-core:1.13.0")
                implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.10.0")
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
            }
        }
    }
}
