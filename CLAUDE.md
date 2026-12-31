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

La portada (`sitio/`) va en `/`, la app en `/demo` (`compose/web`, el mismo código que Android compilado a Kotlin/Wasm) y un servidor mínimo en `/api` (`functions/` y `compose/intermediario/`: precios y permiso de Google). `montar.mjs` lo junta todo en `publicar/`, que se sube a mano a Cloudflare Pages (proyecto `caudal`):

    node compose/web/montar.mjs      # unos 2 minutos
    npx --yes wrangler@latest pages deploy publicar --project-name caudal --branch develop   # pruebas: https://develop.caudal-6vi.pages.dev
    npx --yes wrangler@latest pages deploy publicar --project-name caudal --branch main      # producción: caudal.adriloma.com

- Sube siempre `publicar`, no `sitio`, y desde la raíz del repo: si no, desaparecen `/demo` o `/api`.
- Los cambios van a `develop` y se prueban allí. Con el visto bueno de Adrián se pasan a `main` con un PR y se despliegan en producción.
- Ese PR se fusiona con «merge», no con «squash»: si no, las dos ramas se separan.
- El servidor se prueba con `node --test compose/intermediario/probar.mjs`.

## Reparto del trabajo

El agente principal (Opus) planifica, reparte, revisa el diff, ejecuta las pruebas y pinta las pantallas. Lo pequeño lo hace él: cada subagente empieza de cero. Si eres un subagente, haz tu encargo sin delegar.

| Trabajo | Quién | Cómo se comprueba |
|---|---|---|
| Buscar, renombrar, textos, `notes.json` | Haiku | `git diff` |
| Función o corrección con el plan decidido (`compose/`) | `builder` (Sonnet) | `testDebugUnitTest` y, si es código común, `node web/probar.mjs` |
| Portada y privacidad (`sitio/`) | `builder` (Sonnet) | abrirla a 320, 390 y 1280 px, en claro y oscuro |
| Copias, cifrado, bloqueo, Google, `/api`, `_headers`, permisos | `builder` y después `seguridad` (Opus) | `compose/intermediario/probar.mjs` y los tests |
| Portada antes de producción | `seo-aeo` (Sonnet) | su informe |
| Plan, formato de los datos guardados, revisión final | Opus, sin delegar | |

- Cada encargo dice objetivo, archivos permitidos, qué no debe cambiar, datos exactos, criterio de aceptación y comando de comprobación. Si falta un dato, el subagente pregunta.
- Dos a la vez solo si uno no edita o cada uno tiene su worktree. Aun así, **un solo Gradle en marcha en todo el equipo**, y un solo agente con el emulador.
- El código común (`compose/app/src/main`) es también el de la web: un encargo «solo de Android» puede romperla.
- Publicar, desplegar, fusionar, tocar DNS o secretos y reescribir historial no se delega. Salvo desplegar en `develop`, necesita el visto bueno de Adrián.
- Ningún subagente abre `android/signing/`, copias de seguridad reales ni archivos `.env`.
- Si un encargo falla dos veces, pasa al modelo superior.

## Cuidado

- La clave de firma (`android/signing/`) no se sube nunca.
- `.github/workflows/publicar.yml` no debe tener `pull_request` ni `pull_request_target`: usa la clave de firma. Las acciones, solo las de GitHub.
- Fusionar en `main` mientras hay una publicación en cola la cancela: espera a que termine la anterior.
