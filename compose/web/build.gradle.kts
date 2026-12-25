plugins {
    kotlin("multiplatform") version "2.4.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21"
    id("org.jetbrains.compose") version "1.13.0"
}

repositories { google(); mavenCentral() }

val app = file("../app")
val version = Regex("versionName = \"(.+?)\"").find(app.resolve("build.gradle.kts").readText())!!.groupValues[1]

// la letra, el logo y las novedades son los de la app del móvil
val delMovil = tasks.register<Sync>("delMovil") {
    from(app.resolve("src/main/res/font/archivo.ttf"))
    from(app.resolve("src/main/res/drawable-nodpi/synergym.png"))
    from(app.resolve("src/main/assets/notas.json"))
    val numero = version
    inputs.property("version", numero)
    into(layout.buildDirectory.dir("delMovil"))
    doLast { destinationDir.resolve("version.txt").writeText(numero) }
}

// Las pruebas son las mismas del móvil: se copian cambiando solo lo que en el navegador se dice de otra forma.
val pruebasDelMovil = tasks.register("pruebasDelMovil") {
    val de = app.resolve("src/test/java"); val a = layout.buildDirectory.dir("pruebas")
    inputs.dir(de); outputs.dir(a)
    doLast {
        a.get().asFile.deleteRecursively()
        de.walk().filter { it.extension == "kt" && !it.name.endsWith("JvmTest.kt") }.forEach { f ->
            var t = f.readText()
            t = t.replace("import org.junit.Assert.", "import org.junit.")
            t = t.replace("import kotlinx.coroutines.runBlocking\n", "")
            t = t.replace(Regex("(\\w+::class\\.java|javaClass)\\.getResource\\(\"/([^\"]*)\"\\)!!\\.readText\\(\\)")) { "java.io.File(\"src/test/resources/" + it.groupValues[2] + "\").readText()" }
            // las que esperan de verdad (el cifrado) devuelven una promesa; las demás acaban en el acto
            t = t.replace("= runBlocking<Unit> {", "= enPrueba {").replace("= runBlocking { withTimeout", "= enPrueba { withTimeout").replace("runBlocking", "enElActo")
            t = t.replace("(): Unit = enPrueba {", "() = enPrueba {")
            t = t.replace(Regex("(?m)^import (javax\\.crypto|java\\.security\\.(SecureRandom|GeneralSecurityException)).*\n"), "")
            // el lector de números de Kotlin se queda a veces a un bit; el número esperado se lee con el del navegador
            t = t.replace("o[\"monthly\"].numero()", "numeroExacto(o[\"monthly\"])")
            t = t.replace("Dispatchers.IO", "Dispatchers.Default").replace("@Synchronized ", "")
            if (f.name == "PatrimonioSobreTest.kt") {
                val antes = "private val llave = enElActo { nuevaLlave(\"contraseña larga\", 1000) }; private val sobre = enElActo { cerrar(claro, llave) }"
                check(antes in t)
                t = t.replace(antes, "private lateinit var llave: com.suscripciones.calendario.patrimonio.Llave; private lateinit var sobre: String\n    private fun probar(b: suspend () -> Unit) = enPrueba { llave = nuevaLlave(\"contraseña larga\", 1000); sobre = cerrar(claro, llave); b() }")
                    .replace("() = enPrueba {", "() = probar {")
            }
            if (f.name == "PatrimonioNubeTest.kt") {
                // con un solo hilo no se puede dejar una escritura a medias y hacer otra cosa mientras
                val lenta = Regex("(?m)^(\\s*)@Test (fun [^\\n]*(\\n(?!\\s*@Test)[^\\n]*)*?Thread\\.sleep)")
                t = t.replace(lenta) { it.groupValues[1] + "@Test @kotlin.test.Ignore " + it.groupValues[2] }.replace("Thread.sleep(200)", "Unit")
            }
            if (f.name == "PatrimonioBovedaTest.kt") {
                val desde = t.indexOf("    private fun nueva()"); val hasta = t.indexOf("doFinal(cifrado, 12, cifrado.size - 12)", desde); check(desde >= 0 && hasta > desde)
                val fin = t.indexOf('\n', hasta)
                t = t.substring(0, desde) + a.get().asFile.let { file("src/wasmJsTest/cifradorDePrueba.kt.txt").readText().trimEnd() } + t.substring(fin)
            }
            a.get().asFile.resolve(f.name).apply { parentFile.mkdirs() }.writeText(t)
        }
    }
}

kotlin {
    @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
    wasmJs {
        outputModuleName = "caudal"
        browser { commonWebpackConfig { outputFileName = "caudal.js" } }
        nodejs()
        binaries.executable()
    }
    sourceSets {
        wasmJsTest {
            kotlin.srcDir(pruebasDelMovil)
            dependencies {
                implementation(kotlin("test"))
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
            }
        }
        wasmJsMain {
            // El mismo código que el móvil: fuera queda lo que solo sabe hacer Android (*Android.kt)
            // o una máquina de Java (*Jvm.kt), que la web tiene a su manera en src/.
            kotlin.srcDir(app.resolve("src/main/java"))
            kotlin.srcDir("../skia/src")
            kotlin.exclude("**/*Android.kt", "**/*Jvm.kt", "**/MainActivity.kt", "**/ChargesWidget.kt", "**/fuera/Avisador.kt", "**/fuera/Google.kt", "**/patrimonio/CifradorDelMovil.kt")
            resources.srcDir(delMovil)
            dependencies {
                implementation("org.jetbrains.compose.ui:ui:1.13.0")
                implementation("org.jetbrains.compose.foundation:foundation:1.13.0")
                implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.10.0")
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
            }
        }
    }
}

// las pruebas leen los archivos del módulo del móvil, y sus fechas son las de España
tasks.withType<org.jetbrains.kotlin.gradle.targets.js.testing.KotlinJsTest>().configureEach {
    environment("TZ", "Europe/Madrid"); environment("CAUDAL_APP", app.absolutePath)
}
