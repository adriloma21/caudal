#!/bin/sh
# Genera Suscripciones.apk. Necesita las herramientas de C:\AndroidDev (ver LEEME.md).
set -e
cd "$(dirname "$0")"; W="$PWD"
. /c/AndroidDev/env.sh
sh sync.sh
cd /c/AndroidDev/build
npx vite build
npx cap sync android
cd android
./gradlew.bat assembleRelease --console=plain
cp app/build/outputs/apk/release/app-release.apk "$W/Suscripciones.apk"
