# Caudal

App Android para llevar al día tus suscripciones y tu patrimonio: fondos indexados, ETF, acciones y criptos.
Hasta la 2.5 se llamaba Suscripciones. El calendario es una adaptación de
[Payment calendar de Curve UI](https://curveui.com/components/payment-calendar) (licencia MIT).

## Instalar en el móvil

1. Pasa `Caudal.apk` al móvil (cable, Drive, Telegram...).
2. Ábrelo y permite instalar aplicaciones de esa fuente cuando Android lo pida.
3. Al añadir la primera suscripción con aviso, acepta las notificaciones.

Necesita Android 8 o posterior. Si ya tienes una versión anterior, instálala encima sin desinstalar: conserva tus datos.

## Activar la copia en Google Drive

Es opcional y gratis. Lo configura una sola vez quien publica la app, en [Google Cloud](https://console.cloud.google.com/).
Después, cada persona conecta su propia cuenta y su copia queda en su Drive. Los nombres de los menús pueden variar un poco.

1. Crea un proyecto nuevo y activa en él la [Google Drive API](https://console.cloud.google.com/apis/library/drive.googleapis.com).
   Uno en modo **Personal** no sirve: solo funciona con la cuenta que lo crea y no se puede convertir.
2. En [Google Auth Platform](https://console.cloud.google.com/auth/overview), pon el nombre, tu correo y el público **Externo**.
3. En **Acceso a datos** añade solo `https://www.googleapis.com/auth/drive.appdata`.
4. En [Clientes](https://console.cloud.google.com/auth/clients), crea uno de tipo **Android**:
   - Paquete: `com.adriloma.caudal`
   - SHA-1: `74:E6:8F:E9:9B:47:B7:65:F6:B7:1E:28:74:93:43:E0:55:86:7A:91`
5. En **Público**, pulsa **Publicar aplicación**. En modo «Prueba» solo entran las cuentas que añadas a mano y el permiso
   caduca a los 7 días.
6. En la app: **Ajustes > Copia en Google Drive > Conectar con Google**.

La carpeta de las copias va ligada al proyecto de Google: al cambiar de proyecto no se ven las que hizo el anterior.
Antes de cambiar, guarda la copia en un archivo.

Hasta la 4.6.3 el paquete era `com.suscripciones.calendario`. Para Android son dos apps distintas: la 4.7 se instala al
lado, vacía, y los datos se pasan con «Guardar en un archivo» y «Restaurar desde un archivo».

En el móvil no hay que copiar ninguna clave a la app. Google avisa de que los cambios pueden tardar entre 5 minutos y unas horas.

## La copia de seguridad

Es una sola, con las suscripciones, el patrimonio y los ajustes, y siempre cifrada con la contraseña que le pongas en
Ajustes > Copia en Google Drive. **Si la olvidas, nadie puede abrirla.** Guárdala en un gestor de contraseñas.

- En Google Drive: al cambiar algo, la copia que había se guarda como versión anterior y se conservan las 10 más
  recientes. Se recuperan en Ajustes > Copia en Google Drive > Versiones anteriores.
- En un archivo (`.caudal`): «Guardar en un archivo» y «Restaurar desde un archivo». No hace falta Google.
- Los ajustes que lleva son el tope mensual, el tema, la hora de los avisos, el bloqueo, el recordatorio de saldos y el
  repaso. Se ponen al restaurar un archivo o al conectar un aparato nuevo; después, cada uno sigue con los suyos.
- El Excel solo sirve para mirar los datos: no lo lleva todo y no se puede volver a meter.
- Las copias de antes de la 4.1 (dos archivos) se juntan al escribir la contraseña. No se borran solas: hay un botón
  para borrarlas, y conviene haber actualizado antes todos los aparatos.

La copia está en una carpeta oculta de tu Drive. Puedes borrarla desde la web de Drive, en
Configuración > Gestionar aplicaciones.

## Patrimonio y privacidad

- En el móvil se guarda cifrado con AES-256 y una clave de Android que no sale de él. La pestaña pide siempre huella o PIN.
- Fuera del móvil solo sale dentro de la copia de seguridad, ya cifrado.
- Los precios salen de Yahoo Finance (un acceso no oficial, que podría fallar) y de CoinGecko, y el cambio de moneda, del
  Banco Central Europeo. Ven qué producto se consulta y tu IP, nunca cuánto tienes. Siempre puedes poner el precio a mano.
- Las cuentas de ventas van primero con lo más antiguo (FIFO) y son orientativas.
- Las suscripciones se guardan sin cifrar en el móvil. En Drive y en los archivos de copia van cifradas.

## Cambiar la app

La app está en `compose/`, y [compose/LEEME.md](compose/LEEME.md) explica cada carpeta.
`src/lib` guarda los cálculos de la app web, con los que se comprueban los nuevos.

`sh build-apk.sh` (en Git Bash) pasa los tests y genera el APK. Usa las herramientas de `C:\AndroidDev`
y compila allí una copia, porque Gradle falla en rutas con acentos o muy largas.
Para publicar una versión nueva, sube `versionCode` y `versionName` en `compose/app/build.gradle.kts`, apunta los cambios
en `src/lib/notes.json` y ejecuta `npm run notas`. De ahí salen las notas de la app, `CHANGELOG.md` y el texto de la
release (`node scripts/notas.mjs 3.0`). Un test falla si faltan.

## Publicar

Lo hace GitHub (`.github/workflows/publicar.yml`), sin ningún ordenador encendido. Al llegar a `main` un
`versionName` que no tiene release, compila, firma y publica el APK. Tarda unos minutos; el progreso está en la pestaña
**Actions**, y ahí el botón **Run workflow** lo repite si algo falló.

A `main` solo se llega con un PR, y las etiquetas de las versiones no se pueden mover ni borrar (*Settings > Rules*).

La firma está en el entorno `publicar` (*Settings > Environments*), que solo se abre desde `main`: `CAUDAL_CLAVE`
(`release.p12` en base64) y `CAUDAL_CLAVE_PASSWORD`. Quien entre en la cuenta de GitHub podría llegar a usarlos, así que
necesita verificación en dos pasos.
`build-apk.sh` sigue sirviendo para compilar en el ordenador.

## Avisar de una versión nueva

La app (desde la 4.10) lee una vez al día `https://caudal.adriloma.com/version.json`, que es `sitio/version.json`:

    { "ultima": "4.11", "minima": "4.8", "motivo": "" }

- `ultima`: quien tenga una anterior ve «Hay una versión nueva», con **Actualizar** y **Ahora no**. Súbela cuando la release
  ya esté publicada, no antes.
- `minima`: quien tenga una anterior no puede usar la app hasta actualizar, aunque se quede sin conexión. Solo puede guardar
  una copia en un archivo, y su copia de Drive no se toca. Para no obligar a nadie, déjala como está.
- `motivo`: la frase que se enseña al obligar, hasta 300 caracteres. Vacía, dice «Esta versión ya no funciona bien.».

El cambio vale al desplegar la web en producción. Para dejar de obligar, baja `minima` y despliega otra vez: la app
bloqueada lo mira cada vez que se abre. Si el archivo no se puede leer o está mal escrito, la app sigue como estaba.
Las versiones anteriores a la 4.10 no lo leen: a ellas no les llega ningún aviso.

## No pierdas la firma

`android/signing` contiene la clave con la que se firma la app. Sin ella no podrás actualizarla
sin desinstalarla antes, y al desinstalarla se borran los datos del móvil. No la compartas, y conserva tu copia:
la que guarda GitHub no se puede volver a descargar.
