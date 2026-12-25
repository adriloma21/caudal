#!/bin/sh
# Pasa los tests y genera Caudal.msi, el instalador de Windows. Solo funciona en Windows, con las herramientas de C:\AndroidDev.
set -e
cd "$(dirname "$0")"; W="$PWD"
# sin él se compila igual, pero la app no podría conectar con Drive
[ -f android/signing/google-escritorio.json ] || { echo "Falta android/signing/google-escritorio.json (ver LEEME.md)"; exit 1; }
. /c/AndroidDev/env.sh
sh sync.sh
cd /c/AndroidDev/build/compose
./gradlew.bat :escritorio:test :escritorio:packageMsi --console=plain
cp escritorio/build/compose/binaries/main/msi/Caudal-*.msi "$W/Caudal.msi"
