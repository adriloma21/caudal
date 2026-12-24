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

1. Crea un proyecto, por ejemplo "Suscripciones".
2. En [la biblioteca de APIs](https://console.cloud.google.com/apis/library/drive.googleapis.com), activa **Google Drive API**.
3. En [Google Auth Platform](https://console.cloud.google.com/auth/overview), pulsa "Comenzar": nombre de la app,
   tu correo y público **Externo**.
4. En **Acceso a datos**, añade el permiso `https://www.googleapis.com/auth/drive.appdata`.
5. En **Público**, pulsa **Publicar aplicación** para que quede "En producción". En modo de prueba el permiso caduca a los 7 días.
6. En **Clientes**, crea un cliente de tipo **Android** con estos datos:
   - Paquete: `com.suscripciones.calendario`
   - SHA-1: `74:E6:8F:E9:9B:47:B7:65:F6:B7:1E:28:74:93:43:E0:55:86:7A:91`
7. En la app: **Ajustes > Conectar con Google**.

No hay que copiar ninguna clave a la app. Google avisa de que los cambios pueden tardar entre 5 minutos y unas horas.

La copia está en una carpeta oculta de tu Drive. Puedes borrarla desde la web de Drive, en
Configuración > Gestionar aplicaciones.

## Cambiar la app

- `src/lib`: cálculo de cobros, avisos y guardado, con sus tests.
- `src/lib/cloud.ts` y `use-cloud.ts`: copia en Drive. `GooglePlugin.java`: permiso de Google.
- `src/lib/services.ts`: lista de servicios con su logo y color.
- `src/screens` y `src/app.css`: pantallas y estilo.

`sh build-apk.sh` (en Git Bash) vuelve a generar el APK. Usa las herramientas de `C:\AndroidDev`
y compila allí una copia, porque Gradle falla en rutas con acentos o muy largas.
Para publicar una versión nueva, sube `versionCode` en `android/app/build.gradle`.

## No pierdas la firma

`android/signing` contiene la clave con la que se firma la app. Sin ella no podrás actualizarla
sin desinstalarla antes, y al desinstalarla se borran los datos del móvil. No la compartas.
