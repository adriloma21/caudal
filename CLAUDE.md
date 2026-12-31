# Caudal

App Android (Kotlin y Compose) en `compose/`. `compose/LEEME.md` explica cada carpeta y cómo publicar está en `LEEME.md`.

## Probar en la nube

    eval "$(sh scripts/preparar-nube.sh)"          # SDK de Android y réplica de Maven (medio minuto la primera vez)
    cd compose && sh ./gradlew testDebugUnitTest   # unos 400 tests; los tests en sí tardan segundos

- No lances dos Gradle a la vez.
- Si tocas algo que comparte la web, comprueba que sigue compilando: `cd compose && node web/probar.mjs`.
- Los tests no abren las pantallas: un error al pintar en Compose los pasa todos. Pinta cada pantalla nueva antes de darla por buena.
- Al publicar, sube `versionCode` y `versionName`, apunta los cambios en `src/lib/notes.json` y ejecuta `npm run notas`.
- `src/` es lo que queda de la app web antigua: sus cálculos son el resultado esperado de muchos tests (`compose/herramientas.mjs`) y `src/lib/notes.json` guarda las novedades. No se ejecuta como app.

## La web

`sitio/` es lo que se ve en caudal.adriloma.com. Se sube a mano, a Cloudflare Pages (proyecto `caudal`):

    npx --yes wrangler@latest pages deploy sitio --project-name caudal --branch develop   # pruebas: https://develop.caudal-6vi.pages.dev
    npx --yes wrangler@latest pages deploy sitio --project-name caudal --branch main      # producción

- Los cambios van a `develop` y se prueban allí. Con el visto bueno de Adrián se pasan a `main` con un PR y se despliegan en producción.
- Ese PR se fusiona con «merge», no con «squash»: si no, las dos ramas se separan.

## Cuidado

- La clave de firma (`android/signing/`) no se sube nunca.
- `.github/workflows/publicar.yml` no debe tener `pull_request` ni `pull_request_target`: usa la clave de firma. Las acciones, solo las de GitHub.
- Fusionar en `main` mientras hay una publicación en cola la cancela: espera a que termine la anterior.
