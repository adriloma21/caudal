// Aparte del proyecto del móvil, para que compilar la web no toque nada de Android:
//   cd compose && sh ./gradlew -p web wasmJsBrowserDistribution
pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
rootProject.name = "caudal-web"
