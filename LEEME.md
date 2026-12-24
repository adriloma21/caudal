# Suscripciones

App Android para llevar al día tus suscripciones. El calendario es una adaptación de
[Payment calendar de Curve UI](https://curveui.com/components/payment-calendar) (licencia MIT).

## Instalar en el móvil

1. Pasa `Suscripciones.apk` al móvil (cable, Drive, Telegram...).
2. Ábrelo y permite instalar aplicaciones de esa fuente cuando Android lo pida.
3. Al añadir la primera suscripción con aviso, acepta las notificaciones.

Necesita Android 8 o posterior y un "Android System WebView" actualizado (versión 111 o más).

## Cambiar la app

- `src/lib`: cálculo de cobros, avisos y guardado, con sus tests.
- `src/lib/services.ts`: lista de servicios con su logo y color.
- `src/screens` y `src/app.css`: pantallas y estilo.

`sh build-apk.sh` (en Git Bash) vuelve a generar el APK. Usa las herramientas de `C:\AndroidDev`
y compila allí una copia, porque Gradle falla en rutas con acentos o muy largas.
Para publicar una versión nueva, sube `versionCode` en `android/app/build.gradle`.

## No pierdas la firma

`android/signing` contiene la clave con la que se firma la app. Sin ella no podrás actualizarla
sin desinstalarla antes, y al desinstalarla se borran los datos. No la compartas.
