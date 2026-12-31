buildscript { dependencies { classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.21") } }
plugins {
    id("com.android.application") version "9.4.1" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.4.21" apply false
}

// Las fechas de los tests son las de España: en un servidor en hora UTC fallarían sin que el código esté mal.
subprojects { tasks.withType<Test>().configureEach { systemProperty("user.timezone", "Europe/Madrid") } }
