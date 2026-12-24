#!/bin/sh
# Publica una alpha: sh compose/alpha.sh <número> <commit> <apk>. Las notas salen de ALPHAS.md.
set -e
cd "$(git -C "$(dirname "$0")" rev-parse --show-toplevel)"
v="2.0-alpha.$1"; titulo=$(sed -n "s/^## \($v: .*\)/\1/p" compose/ALPHAS.md); [ -n "$titulo" ]
notas=$(awk -v v="## $v:" 'index($0, v) == 1 { si = 1; next } /^## / { si = 0 } si' compose/ALPHAS.md)
git tag -a "v$v" "$2" -m "$titulo"; git push -q origin "refs/tags/v$v"
copia="$(mktemp -d)/Suscripciones-$v.apk"; cp "$3" "$copia"
printf '%s\n\nVersión de prueba en Jetpack Compose: se instala aparte de tu app, con datos inventados.\n' "$notas" | gh release create "v$v" "$(cygpath -m "$copia")" --title "$titulo" --notes-file - --prerelease --latest=false --verify-tag
