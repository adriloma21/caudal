# Caudal

App Android para llevar al día tus suscripciones y tu patrimonio: fondos indexados, ETF, acciones y criptos.
Hasta la 2.5 se llamaba Suscripciones. El calendario es una adaptación de
[Payment calendar de Curve UI](https://curveui.com/components/payment-calendar) (licencia MIT).

## Instalar en el móvil

1. Pasa `Caudal.apk` al móvil (cable, Drive, Telegram...).
2. Ábrelo y permite instalar aplicaciones de esa fuente cuando Android lo pida.
3. Al añadir la primera suscripción con aviso, acepta las notificaciones.

Necesita Android 8 o posterior. Si ya tienes una versión anterior, instálala encima sin desinstalar: conserva tus datos.

## Usarla en el ordenador

En Windows 10 u 11: descarga `Caudal.msi` de la versión y ábrelo. Windows avisará de «editor desconocido» porque el
instalador no va firmado: pulsa «Más información» y «Ejecutar de todas formas». No pide permisos de administrador y una
versión nueva se instala encima, sin perder nada. Los datos quedan cifrados en `%APPDATA%\Caudal`, y solo los abre tu
usuario de Windows. Al cerrar la ventana sigue junto al reloj para avisar de los cobros; desde el menú de su icono se
quita que arranque con Windows.

Para usarla en el navegador, pulsa con el botón derecho el icono de Caudal junto al reloj y elige **Abrir en el
navegador**. Funciona solo en ese ordenador y mientras Caudal esté encendido.

Para ver los mismos datos que en el móvil, conecta los dos a la copia de Google Drive con la misma cuenta.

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

Para el ordenador hace falta, además, un cliente **App de escritorio** en ese mismo proyecto
([Clientes](https://console.cloud.google.com/auth/clients) > Crear cliente). Descarga su JSON al crearlo y guárdalo como
`android/signing/google-escritorio.json`, que no se sube al repositorio. Sin él, el instalador no se conecta con Drive.

En el móvil no hay que copiar ninguna clave a la app. Google avisa de que los cambios pueden tardar entre 5 minutos y unas horas.

## La copia de seguridad

Es una sola, con las suscripciones y el patrimonio, y siempre cifrada con la contraseña que le pongas en
Ajustes > Copia de seguridad. **Si la olvidas, nadie puede abrirla.** Guárdala en un gestor de contraseñas.

- En Google Drive: al cambiar algo, la copia que había se guarda como versión anterior y se conservan las 10 más
  recientes. Se recuperan en Ajustes > Copia de seguridad > Versiones anteriores.
- En un archivo (`.caudal`): «Guardar en un archivo» y «Restaurar desde un archivo». No hace falta Google.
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
`sh build-windows.sh` genera `Caudal.msi`, el instalador de Windows, con la versión web dentro.
Para publicar una versión nueva, sube `versionCode` y `versionName` en `compose/app/build.gradle.kts`, apunta los cambios
en `src/lib/notes.json` y ejecuta `npm run notas`. De ahí salen las notas de la app, `CHANGELOG.md` y el texto de la
release (`node scripts/notas.mjs 3.0`). Un test falla si faltan.

## Publicar

Lo hace GitHub (`.github/workflows/publicar.yml`), sin ningún ordenador encendido. Al llegar a `main` un
`versionName` que no tiene release, compila, firma y publica el APK y, en cuanto termina, añade el `.msi`, que tarda
bastante más, a la misma release. Con las alphas, igual: publica cada
`## X-alpha.N:` de `compose/ALPHAS.md`, en la rama de las alphas, que no tenga release. Tarda unos minutos; el
progreso está en la pestaña **Actions**, y ahí el botón **Run workflow** lo repite si algo falló.

Para no gastar la cuota gratuita de GitHub, `scripts/pc-publica.ps1` (PowerShell como administrador) instala en el PC
el programa que compila allí las versiones. Con el PC encendido se compilan en él; apagado, en GitHub. Solo la firma y
la comprobación previa se hacen siempre en GitHub (un par de minutos por versión). Desde entonces, lo que llegue a `main`
o a la rama de las alphas se ejecuta en ese PC, así que el repositorio debe seguir siendo privado. Si el PC pasa 14 días
sin encenderse, GitHub lo da de baja y hay que ejecutar el script otra vez.

La firma está en los secretos del repositorio (*Settings > Secrets and variables > Actions*): `CAUDAL_CLAVE`
(`release.p12` en base64), `CAUDAL_CLAVE_PASSWORD` y `CAUDAL_GOOGLE` (`google-escritorio.json`). Quien pueda subir
cambios al repositorio podría llegar a usarlos, así que la cuenta de GitHub necesita verificación en dos pasos.
`build-apk.sh` y `build-windows.sh` siguen sirviendo para compilar en el ordenador.

## No pierdas la firma

`android/signing` contiene la clave con la que se firma la app. Sin ella no podrás actualizarla
sin desinstalarla antes, y al desinstalarla se borran los datos del móvil. No la compartas, y conserva tu copia:
la que guarda GitHub no se puede volver a descargar.
