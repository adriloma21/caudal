# Prototipo en Jetpack Compose

De momento se ve solo el calendario, con datos inventados. Se instala como otra app («Prueba Compose») y no toca la de verdad ni sus datos.

- `cobros/`: todos los cálculos, pasados de `src/lib`: cobros, edición, gasto, tope, monedas, avisos, widget y bloqueo.
- `datos/`: lee y guarda en el mismo sitio y con el mismo formato que la app web, y entiende sus copias de Drive. Lo que no se entiende se deja aparte, sin perderlo.
- `calendario/`: el total con rodillos (`Rodillos.kt`), la hoja del mes (`Pagina.kt`), cómo se pasa (`Bloc.kt`) y cómo se dobla (`Curva.kt`).
- `herramientas.mjs`: genera los logos (`Marcas.kt`) y `casos.json`, y `completo.json`: miles de resultados calculados por la app web con los que se comprueba que Kotlin da lo mismo.
- `vuelta.mjs`: después de los tests, comprueba que la app web entiende lo que escribe Kotlin.

Tests y APK, con las herramientas de `C:\AndroidDev` y desde una ruta sin acentos: `gradlew testDebugUnitTest assembleRelease`.
Para probar la actualización sobre la app de verdad (solo en un móvil virtual): `gradlew assembleRelease -Psufijo= -Pnumero=1000`.
En Android 8 y 9 el mes cambia sin doblar la hoja: allí la tarjeta gráfica no sabe curvar imágenes.
