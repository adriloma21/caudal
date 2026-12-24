# Suscripciones

App Android para llevar al día tus suscripciones. El calendario es una adaptación de
[Payment calendar de Curve UI](https://curveui.com/components/payment-calendar) (licencia MIT).

## Instalar en el móvil

1. Pasa `Suscripciones.apk` al móvil (cable, Drive, Telegram...).
2. Ábrelo y permite instalar aplicaciones de esa fuente cuando Android lo pida.
3. Al añadir la primera suscripción con aviso, acepta las notificaciones.

Necesita Android 8 o posterior y un "Android System WebView" actualizado (versión 111 o más).

## Activar la copia en Google Drive

Es opcional y gratis. Se hace una sola vez, en [Google Cloud](https://console.cloud.google.com/) y con tu cuenta.
Los nombres de los menús pueden variar un poco.

Se usa el modo **Personal** de Google: solo funciona con la cuenta que lo crea, no pide web ni política
de privacidad y el permiso no caduca a los 7 días.

1. Abre la [página del modo Personal](https://console.cloud.google.com/auth/overview/personal) con la misma cuenta de
   Google que usarás en la app.
2. Deja que cree un proyecto nuevo. Un proyecto "Externo" que ya tengas no se puede convertir.
3. En tipo de aplicación elige **Android** (puede venir marcado "Aplicación web") y pon estos datos:
   - Paquete: `com.suscripciones.calendario`
   - SHA-1: `74:E6:8F:E9:9B:47:B7:65:F6:B7:1E:28:74:93:43:E0:55:86:7A:91`
4. Acepta las condiciones y pulsa **Continuar**.
5. Con ese proyecto nuevo seleccionado arriba, activa
   [Google Drive API](https://console.cloud.google.com/apis/library/drive.googleapis.com).
6. En la app: **Ajustes > Conectar con Google**, con esa misma cuenta.

Si ya habías creado un cliente Android con estos datos en otro proyecto, bórralo antes: Google puede rechazar
el paquete y la huella por estar repetidos.

No hay que copiar ninguna clave a la app. Google avisa de que los cambios pueden tardar entre 5 minutos y unas horas.

Al cambiar algo, la copia que había se guarda como versión anterior (las 10 últimas y una por día, hasta 30 días con cambios).
Se recuperan en Ajustes > Copia en Google Drive > Versiones anteriores.

La copia está en una carpeta oculta de tu Drive. Puedes borrarla desde la web de Drive, en
Configuración > Gestionar aplicaciones.

## Cambiar la app

- `src/lib`: cálculo de cobros, avisos y guardado, con sus tests.
- `src/lib/cloud.ts` y `use-cloud.ts`: copia en Drive. `GooglePlugin.java`: permiso de Google.
- `src/lib/services.ts`: lista de servicios con su logo y color.
- `src/screens` y `src/app.css`: pantallas y estilo.

`sh build-apk.sh` (en Git Bash) vuelve a generar el APK. Usa las herramientas de `C:\AndroidDev`
y compila allí una copia, porque Gradle falla en rutas con acentos o muy largas.
Para publicar una versión nueva, sube `versionCode` y `versionName` en `android/app/build.gradle`, apunta los cambios
en `src/lib/notes.json` y ejecuta `npm run notas`. De ahí salen las notas de la app, `CHANGELOG.md` y el texto de la
release (`node scripts/notas.mjs 1.16`). Un test falla si faltan.

## No pierdas la firma

`android/signing` contiene la clave con la que se firma la app. Sin ella no podrás actualizarla
sin desinstalarla antes, y al desinstalarla se borran los datos del móvil. No la compartas.
