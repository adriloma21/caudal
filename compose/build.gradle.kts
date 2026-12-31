buildscript { dependencies { classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.21") } }
plugins {
    id("com.android.application") version "9.4.1" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.4.21" apply false
}

// Las fechas de los tests son las de España: en un servidor en hora UTC fallarían sin que el código esté mal.
subprojects { tasks.withType<Test>().configureEach { systemProperty("user.timezone", "Europe/Madrid") } }

// El linter: «gradlew detekt». Mira el código del móvil y el de la web, y no entra en el APK.
repositories { mavenCentral() }
val detekt by configurations.creating
dependencies { detekt("dev.detekt:detekt-cli:2.0.0-alpha.8:all@jar") }
tasks.register<JavaExec>("detekt") {
    group = "verification"
    // detekt no lo ve sin compilar: un «!!» cierra la app si se equivoca. En java/, que imita a Java, sí se admiten
    val codigo = files("app/src/main/java", "sitio/src/jsMain/kotlin/com").asFileTree.matching { include("**/*.kt") }
    doFirst { codigo.filter { Regex("""[\w)\]]!!""") in it.readText() }.files.let { if (it.isNotEmpty()) throw GradleException("Sin «!!»: ${it.joinToString()}") } }
    classpath = detekt
    mainClass = "dev.detekt.cli.Main"
    args("--input", listOf("app/src/main", "sitio/src/jsMain").joinToString(File.pathSeparator), "--config", "detekt.yml")
}
