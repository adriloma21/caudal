# La app, en Kotlin con Jetpack Compose

Es la app desde la versión 2.0. «La app web» es la de antes, hasta la 1.16.

- `cobros/`: todos los cálculos, pasados de `src/lib`: cobros, edición, gasto, tope, monedas, avisos, widget, bloqueo y el archivo de Excel (`Excel.kt`).
- `pantallas/`: la lista, el detalle, el buscador, el formulario, el tope, las estadísticas, los ajustes, el candado, las versiones de la copia y las notas. `App.kt` las une con la barra de abajo y `Modelo.kt` guarda cada cambio.
- `patrimonio/`: los fondos, ETF, acciones y criptos. `Cuentas.kt` calcula, `Precios.kt` pregunta a Yahoo y CoinGecko, `Boveda.kt` lo guarda cifrado y `NubePatrimonio.kt` lo copia a Drive cifrado con contraseña. Sus pantallas están en `pantallas/patrimonio/` y las une `ModeloPatrimonio.kt`.
- `ui/`: las piezas comunes. `Vivo.kt` saca el color de cada marca, `Hoja.kt` es la ventana que sube desde abajo y `Pliego.kt` la pantalla que crece desde lo que se toca.
- `fuera/` y `ChargesWidget.kt`: los avisos y el widget, que leen lo guardado sin abrir la app. Solo hay una alarma, la del siguiente aviso.
- `MainActivity.kt`: lo que la pantalla le pide a Android (`Movil.kt`): permiso, huella o PIN, guardar y compartir.
- `datos/`: lee y guarda en el mismo sitio y con el mismo formato que la app web, y entiende sus copias de Drive. `Drive.kt` habla con Google y `Nube.kt` decide qué lado manda. Si se pone contraseña, las copias van en el mismo sobre que el patrimonio (`patrimonio/Sobre.kt`). Lo que no se entiende se deja aparte, sin perderlo.
- `calendario/`: la hoja del mes (`Pagina.kt`), cómo se pasa (`Bloc.kt`) y cómo se dobla (`Curva.kt`).
- `herramientas.mjs`: genera los logos (`Marcas.kt`), los dibujos (`Iconos.kt`) y `casos.json`, `completo.json`, `formularios.json`, `estadisticas.json`, `excel.json` y `notas.json`: miles de resultados calculados por la app web con los que se comprueba que Kotlin da lo mismo.
- `vuelta.mjs`: después de los tests, comprueba que la app web entiende lo que escribe Kotlin.

Las etapas de la 2.0 y de la interfaz de color (2.1) se publicaron como alphas, con `alpha.sh`: están en `ALPHAS.md`.

Tests y APK, con las herramientas de `C:\AndroidDev` y desde una ruta sin acentos: `gradlew testDebugUnitTest assembleRelease`.
Para probar algo sin tocar tus datos: `gradlew assembleRelease -Psufijo=.prueba`. Se instala aparte, como «Caudal (prueba)», con datos inventados.
Para probar la copia sin cuenta ni internet: `node compose/drive-falso.mjs` y `gradlew assembleRelease -Pdrive=http://10.0.2.2:8799`. Ese APK no se publica.

La app de prueba guarda su copia con otros nombres (`prueba-…`), para no mezclarse con la de verdad. Para conectarla hay que dar de alta en Google Cloud un segundo cliente de Android, igual que el primero pero con el paquete `com.suscripciones.calendario.prueba`.

Las notas de versión (`assets/notas.json`) salen de `src/lib/notes.json` con `npm run notas`.

En Android 8 y 9 el mes cambia sin doblar la hoja: allí la tarjeta gráfica no sabe curvar imágenes.
