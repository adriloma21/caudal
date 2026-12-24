# Prototipo en Jetpack Compose

Solo el calendario, con datos inventados. Se instala como otra app («Prueba Compose») y no toca la de verdad ni sus datos.

- `cobros/`: el cálculo de cobros, pasado de `src/lib/subs.ts`.
- `calendario/`: el total con rodillos (`Rodillos.kt`), la hoja del mes (`Pagina.kt`), cómo se pasa (`Bloc.kt`) y cómo se dobla (`Curva.kt`).
- `herramientas.mjs`: genera los logos (`Marcas.kt`) y `casos.json`, miles de cobros calculados por la app web con los que se comprueba que Kotlin da lo mismo.

Tests y APK, con las herramientas de `C:\AndroidDev` y desde una ruta sin acentos: `gradlew testDebugUnitTest assembleRelease`.
En Android 8 y 9 el mes cambia sin doblar la hoja: allí la tarjeta gráfica no sabe curvar imágenes.
