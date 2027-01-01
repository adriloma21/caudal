# Caudal

App Android (Kotlin y Compose) en `compose/`. `compose/LEEME.md` explica cada carpeta y cómo publicar está en `LEEME.md`.

## Probar en la nube

    eval "$(sh scripts/preparar-nube.sh)"          # SDK de Android y réplica de Maven (medio minuto la primera vez)
    cd compose && sh ./gradlew testDebugUnitTest   # unos 400 tests; los tests en sí tardan segundos

- No lances dos Gradle a la vez.
- Si tocas algo que comparte la web, pásale sus tests: `cd compose && node sitio/probar.mjs` (son los del móvil, en Node).
- `sh ./gradlew detekt` pasa el linter (segundos, móvil y web). Sus límites están en `compose/detekt.yml` y solo se bajan: si una función no cabe, se parte en piezas que signifiquen algo. Un aviso del compilador es un error.
- Los tests no abren las pantallas: un error al pintar en Compose los pasa todos. Pinta cada pantalla nueva antes de darla por buena.
- Al publicar, sigue la lista de «Publicar una versión».
- `compose/app/src/test/resources/*.json` son miles de resultados que calculó la app web antigua. Ya no se generan: si un cálculo cambia a propósito, se corrigen a mano.

## Cómo se escribe

- Una cosa se escribe una vez. Lo que dicen y hacen las hojas y los formularios va en `comun/`, con piezas que se llaman igual en `ui/` del móvil y de la web; cada una las pinta a su manera.
- Las opciones cerradas son un `enum` o una `sealed interface`, nunca un texto ni varios `Boolean`, y el `when` las nombra todas: sin `else`, el compilador avisa si falta una.
- Sin `!!`. Lo que puede faltar se decide donde se lee.
- Antes de crear una clase, un parámetro o una opción, mira si ya hay una que sirva. Lo que solo se usa una vez no se abstrae.
- Quita lo que deje de usarse en el mismo cambio.

## La web

La portada (`sitio/`) va en `/`, la app en `/demo` (`compose/sitio`: los cálculos y datos de Android, con pantallas propias para el ordenador) y un servidor mínimo en `/api` (`functions/` y `compose/intermediario/`: precios y permiso de Google). `montar.mjs` lo junta todo en `publicar/`, que se sube a mano a Cloudflare Pages (proyecto `caudal`):

    node compose/sitio/montar.mjs develop   # unos 2 minutos; para producción, sin «develop»
    npx --yes wrangler@latest pages deploy publicar --project-name caudal --branch develop   # pruebas: https://caudal-dev.adriloma.com
    npx --yes wrangler@latest pages deploy publicar --project-name caudal --branch main      # producción: caudal.adriloma.com

- Sube siempre `publicar`, no `sitio`, y desde la raíz del repo: si no, desaparecen `/demo` o `/api`.
- Los cambios van a `develop` y se prueban allí. Con el visto bueno de Adrián se pasan a `main` con un PR y se despliegan en producción.
- Ese PR se fusiona con «merge», no con «squash»: si no, las dos ramas se separan.
- La web tiene su diseño: menú a la izquierda, calendario a todo lo ancho y ventanas centradas. No se cambia por el del móvil. Una pantalla o un ajuste nuevo en Android hay que hacerlo también en `compose/sitio`, con sus textos.
- `caudal-dev` y todo `pages.dev` son privados (Cloudflare Access): solo entra Adrián, y un 302 ahí es normal. No lo quites; para probar sin él, `npx wrangler pages dev publicar`.
- Para probar Google Drive en `caudal-dev`, usa `/demo/?prueba`: tiene datos y copia aparte. Sin `?prueba`, conectar Google toca la copia de verdad.
- La imagen para compartir (`sitio/miniatura-2.jpg`) lleva lo importante en el cuadrado central, porque WhatsApp a veces la recorta. Si cambia, cámbiale el nombre: guardan la anterior.
- El tráiler de la portada (`sitio/trailer-1.mp4`) es un archivo normal, sin función: así no gasta de las 100.000 peticiones gratis al día, que son para `/api`. Safari lo pide por partes, y eso solo lo hace Cloudflare en un dominio con el proxy activado (nube naranja), no en `pages.dev`: `caudal.adriloma.com` y `caudal-dev.adriloma.com` tienen que tenerlo. Si cambia el vídeo, cámbiale el número a él y a la carátula.
- `sitio/version.json` es lo que lee la app para avisar de una versión nueva u obligar a actualizar. `ultima` se sube cuando el APK ya está publicado, y `minima` solo si Adrián lo pide: deja sin app a quien tenga una anterior. Solo cuenta lo que hay en producción.
- El servidor se prueba con `node --test compose/intermediario/probar.mjs`.

## Publicar una versión

Hazlo todo sin que Adrián tenga que pedirlo. Solo espera su visto bueno para fusionar en `main` y desplegar en producción.

Antes, en `develop`:
1. Sube `versionCode` y `versionName`, apunta los cambios en `compose/app/src/main/assets/notas.json` y ejecuta `node scripts/notas.mjs`.
2. Haz en la web lo que sea nuevo en Android, y al revés, o di por qué no.
3. Pasa los tests de Android y de la web, y pinta las pantallas nuevas en claro, en oscuro y con la letra grande.
4. Pon al día lo que haya dejado de ser verdad en `sitio/` (portada, privacidad y condiciones, con su fecha), `README.md` y sus capturas, `LEEME.md` y `compose/LEEME.md`. Todo dato nuevo que salga del aparato va en la privacidad.
5. Despliega en `develop` y pruébalo allí.

Con el visto bueno:
1. Despliega la web en producción y compruébala. Después, PR a `main` con «merge», y espera a que salga la release con su APK.
2. Pon la versión en `ultima`, en `sitio/version.json`, y despliega otra vez. `minima` no se toca si Adrián no lo pide.
3. Actualiza la wiki (`caudal.wiki.git`): trae antes lo que haya, las páginas empiezan sin título y sus capturas también cuentan. Busca en ella y en el README lo que ya no sea cierto, como «muy pronto».
4. Termina con un resumen corto: qué se ha publicado, qué no se ha probado y qué tiene que hacer él.

Si se añade el logo o el nombre de una marca, el aviso de que pertenece a su dueño sigue en Ajustes, condiciones, README y wiki, y no se usa como reclamo.

## Reparto del trabajo

El agente principal (Opus) planifica, reparte, revisa el diff, ejecuta las pruebas y pinta las pantallas. Lo pequeño lo hace él: cada subagente empieza de cero. Si eres un subagente, haz tu encargo sin delegar.

| Trabajo | Quién | Cómo se comprueba |
|---|---|---|
| Buscar, renombrar, textos, `notas.json` | Haiku; en el equipo de Orca, DeepSeek por Vercel | `git diff` |
| Función o corrección con el plan decidido (`compose/`) | `builder` (Sonnet); en el equipo de Orca, DeepSeek por Vercel | `testDebugUnitTest` y, si es código común, `node sitio/probar.mjs` |
| Pantallas y estilos de la app web (`compose/sitio`), con el plan decidido | `builder` (Sonnet); en el equipo de Orca, DeepSeek por Vercel | `node sitio/probar.mjs` y abrirla en claro y oscuro |
| Portada y privacidad (`sitio/`) | `builder` (Sonnet); en el equipo de Orca, DeepSeek por Vercel | abrirla a 320, 390 y 1280 px, en claro y oscuro |
| Copias, cifrado, bloqueo, Google, `/api`, `_headers`, permisos | `builder` y después `seguridad` (Opus) | `compose/intermediario/probar.mjs` y los tests |
| Portada antes de producción | `seo-aeo` (Sonnet) | su informe |
| Plan, formato de los datos guardados, revisión final | Opus, sin delegar | |

- En el equipo de Orca, DeepSeek busca y escribe el código, con el encargo masticado por Claude: archivos y funciones exactas, pasos, valores decididos y pruebas esperadas. Claude comprueba lo que encuentra antes de usarlo y lanza Gradle. Copias, cifrado, bloqueo, Google y `/api` siguen en Claude.
- Cada encargo dice objetivo, archivos permitidos, qué no debe cambiar, datos exactos, criterio de aceptación y comando de comprobación. Si falta un dato, el subagente pregunta.
- Dos a la vez solo si uno no edita o cada uno tiene su worktree. Aun así, **un solo Gradle en marcha en todo el equipo**, y un solo agente con el emulador.
- La web usa los cálculos, los datos y el modelo de `compose/app/src/main`: un encargo «solo de Android» puede romperla. Si se tocan, compila también `compose/sitio`.
- Publicar, desplegar, fusionar, tocar DNS o secretos y reescribir historial no se delega. Salvo desplegar en `develop`, necesita el visto bueno de Adrián.
- Ningún subagente abre `android/signing/`, copias de seguridad reales ni archivos `.env`.
- Si un encargo falla dos veces, pasa al modelo superior.

## Cuidado

- La clave de firma (`android/signing/`) no se sube nunca.
- `.github/workflows/publicar.yml` no debe tener `pull_request` ni `pull_request_target`: usa la clave de firma. Las acciones, solo las de GitHub.
- Fusionar en `main` mientras hay una publicación en cola la cancela: espera a que termine la anterior.
