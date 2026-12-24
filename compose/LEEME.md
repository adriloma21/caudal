# Prototipo en Jetpack Compose

De momento están el calendario, la lista, el detalle, el formulario para añadir, editar y renovar, el tope mensual, las estadísticas, los avisos, el widget, el bloqueo y la exportación a Excel, con datos inventados. Se instala como otra app («Prueba Compose») y no toca la de verdad ni sus datos.

- `cobros/`: todos los cálculos, pasados de `src/lib`: cobros, edición, gasto, tope, monedas, avisos, widget, bloqueo y el archivo de Excel (`Excel.kt`).
- `pantallas/`: la lista, el detalle, el buscador, el formulario, el tope, las estadísticas, los ajustes y el candado. `App.kt` las une con la barra de abajo y `Modelo.kt` guarda cada cambio.
- `fuera/` y `ChargesWidget.kt`: los avisos y el widget, que leen lo guardado sin abrir la app. Solo hay una alarma, la del siguiente aviso.
- `MainActivity.kt`: lo que la pantalla le pide a Android (`Movil.kt`): permiso, huella o PIN, guardar y compartir.
- `datos/`: lee y guarda en el mismo sitio y con el mismo formato que la app web, y entiende sus copias de Drive. Lo que no se entiende se deja aparte, sin perderlo.
- `calendario/`: el total con rodillos (`Rodillos.kt`), la hoja del mes (`Pagina.kt`), cómo se pasa (`Bloc.kt`) y cómo se dobla (`Curva.kt`).
- `herramientas.mjs`: genera los logos (`Marcas.kt`), los dibujos (`Iconos.kt`) y `casos.json`, `completo.json`, `formularios.json`, `estadisticas.json` y `excel.json`: miles de resultados calculados por la app web con los que se comprueba que Kotlin da lo mismo.
- `vuelta.mjs`: después de los tests, comprueba que la app web entiende lo que escribe Kotlin.

Cada etapa se publica como alpha: se apunta en `ALPHAS.md`, se fusiona en la rama `compose` y se sube con `sh compose/alpha.sh <número> <commit> <apk>`.

Tests y APK, con las herramientas de `C:\AndroidDev` y desde una ruta sin acentos: `gradlew testDebugUnitTest assembleRelease`.
Para probar la actualización sobre la app de verdad (solo en un móvil virtual): `gradlew assembleRelease -Psufijo= -Pnumero=1000`.
En Android 8 y 9 el mes cambia sin doblar la hoja: allí la tarjeta gráfica no sabe curvar imágenes.
