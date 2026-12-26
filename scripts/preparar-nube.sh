#!/bin/sh
# Deja un contenedor de la nube (Linux) listo para compilar y probar Caudal.
# Solo hace falta si vas a ejecutar Gradle. Se puede repetir: lo que ya está, no se vuelve a bajar.
#   eval "$(sh scripts/preparar-nube.sh)"
set -eu

sdk="${ANDROID_HOME:-$HOME/android-sdk}"
if [ ! -d "$sdk/platforms/android-37.0" ] || [ ! -d "$sdk/build-tools/37.0.0" ]; then
  gestor="$sdk/cmdline-tools/latest/bin/sdkmanager"
  if [ ! -x "$gestor" ]; then
    temp=$(mktemp -d)
    zip=$(curl -fsS https://dl.google.com/android/repository/repository2-3.xml |
      grep -o 'commandlinetools-linux-[0-9]*_latest.zip' | sort -t- -k3 -n | tail -1)
    curl -fsS -o "$temp/herramientas.zip" "https://dl.google.com/android/repository/$zip"
    mkdir -p "$sdk/cmdline-tools"
    unzip -q "$temp/herramientas.zip" -d "$temp"
    mv "$temp/cmdline-tools" "$sdk/cmdline-tools/latest"
    rm -rf "$temp"
  fi
  yes | "$gestor" --sdk_root="$sdk" --licenses >/dev/null 2>&1 || true
  "$gestor" --sdk_root="$sdk" "platforms;android-37.0" "build-tools;37.0.0" >&2
fi

# Maven Central contesta a ratos 404 por exceso de peticiones: primero, su réplica.
mkdir -p "$HOME/.gradle/init.d"
cat >"$HOME/.gradle/init.d/espejo-maven.gradle" <<'FIN'
def espejo = 'https://maven-central.storage-download.googleapis.com/maven2/'
beforeSettings { ajustes ->
    ajustes.pluginManagement.repositories { maven { url = espejo }; google(); mavenCentral(); gradlePluginPortal() }
    ajustes.dependencyResolutionManagement.repositories { maven { url = espejo } }
}
// la web declara sus repositorios en el proyecto, no en los ajustes
gradle.beforeProject { proyecto ->
    if (proyecto.rootProject.name in ['caudal-web', 'caudal-sitio']) {
        proyecto.repositories { maven { url = espejo }; google(); mavenCentral() }
    }
}
FIN

# lo único que se escribe en la salida normal es lo que hay que cargar en la terminal
echo "export ANDROID_HOME='$sdk' TZ=Europe/Madrid LANG=C.UTF-8"
