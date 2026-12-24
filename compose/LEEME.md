# Prototipo en Jetpack Compose

Ya está todo lo de la app actual, con datos inventados. Se instala como otra app («Prueba Compose») y no toca la de verdad ni sus datos.

- `cobros/`: todos los cálculos, pasados de `src/lib`: cobros, edición, gasto, tope, monedas, avisos, widget, bloqueo y el archivo de Excel (`Excel.kt`).
- `pantallas/`: la lista, el detalle, el buscador, el formulario, el tope, las estadísticas, los ajustes, el candado, las versiones de la copia y las notas. `App.kt` las une con la barra de abajo y `Modelo.kt` guarda cada cambio.
- `fuera/` y `ChargesWidget.kt`: los avisos y el widget, que leen lo guardado sin abrir la app. Solo hay una alarma, la del siguiente aviso.
- `MainActivity.kt`: lo que la pantalla le pide a Android (`Movil.kt`): permiso, huella o PIN, guardar y compartir.
- `datos/`: lee y guarda en el mismo sitio y con el mismo formato que la app web, y entiende sus copias de Drive. `Drive.kt` habla con Google y `Nube.kt` decide qué lado manda. Lo que no se entiende se deja aparte, sin perderlo.
- `calendario/`: el total con rodillos (`Rodillos.kt`), la hoja del mes (`Pagina.kt`), cómo se pasa (`Bloc.kt`) y cómo se dobla (`Curva.kt`).
- `herramientas.mjs`: genera los logos (`Marcas.kt`), los dibujos (`Iconos.kt`) y `casos.json`, `completo.json`, `formularios.json`, `estadisticas.json`, `excel.json` y `notas.json`: miles de resultados calculados por la app web con los que se comprueba que Kotlin da lo mismo.
- `vuelta.mjs`: después de los tests, comprueba que la app web entiende lo que escribe Kotlin.

Cada etapa se publica como alpha: se apunta en `ALPHAS.md`, se fusiona en la rama `compose` y se sube con `sh compose/alpha.sh <número> <commit> <apk>`.

Tests y APK, con las herramientas de `C:\AndroidDev` y desde una ruta sin acentos: `gradlew testDebugUnitTest assembleRelease`.
Para probar la actualización sobre la app de verdad (solo en un móvil virtual): `gradlew assembleRelease -Psufijo= -Pnumero=1000`.
Para probar la copia sin cuenta ni internet: `node compose/drive-falso.mjs` y `gradlew assembleRelease -Pdrive=http://10.0.2.2:8799`. Ese APK no se publica.

La app de prueba guarda su copia con otros nombres (`prueba-…`), para no mezclarse con la de verdad. Para conectarla hay que dar de alta en Google Cloud un segundo cliente de Android, igual que el primero pero con el paquete `com.suscripciones.calendario.prueba`.

Las notas de versión (`notas.json`) salen de `ALPHAS.md` y de `src/lib/notes.json` al ejecutar `herramientas.mjs`.

En Android 8 y 9 el mes cambia sin doblar la hoja: allí la tarjeta gráfica no sabe curvar imágenes.
