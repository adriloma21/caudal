# La app, en Kotlin con Jetpack Compose

Es la app desde la versión 2.0. «La app web» es la de antes, hasta la 1.16.

- `cobros/`: todos los cálculos, pasados de `src/lib`: cobros, edición, gasto, tope, monedas, avisos, widget, bloqueo y el archivo de Excel (`Excel.kt`).
- `pantallas/`: la lista, el detalle, el buscador, el formulario, el tope, las estadísticas, los ajustes, el candado, las versiones de la copia y las notas. `App.kt` las une con la barra de abajo y `Modelo.kt` guarda cada cambio.
- `patrimonio/`: los fondos, ETF, acciones y criptos. `Cuentas.kt` calcula, `Precios.kt` pregunta a Yahoo y CoinGecko, `Boveda.kt` lo guarda cifrado. Las ventas salen de lo más antiguo (FIFO) y en criptos cuenta la moneda entera, esté en el exchange o la wallet que esté, como dice la consulta V1550-25 de la DGT. Sus pantallas están en `pantallas/patrimonio/` y las une `ModeloPatrimonio.kt`. Las deudas se restan del resultado y de la gráfica «Todo» (`Total.kt`); no cuentan en las ganancias, la meta, el reparto ni la proyección, y la gráfica empieza cuando se sabe lo de todos los bancos y deudas.
- `pantallas/Tour.kt`: el tour de la primera apertura (se repite desde Ajustes), por apartados. Cada parada dice qué abrir; se pinta sobre el ejemplo, salvo la parte de Ajustes, y cada pantalla marca con `hito` (`ui/Hitos.kt`) lo que se puede señalar.
- `EjemploParaVer.kt`: «Ver un ejemplo». Es otro `Modelo` sobre un `Aparato` en memoria, con datos inventados: no guarda, no avisa y no toca el widget ni Drive.
- `ui/`: las piezas comunes. `Vivo.kt` saca el color de cada marca, `Hoja.kt` es la ventana que sube desde abajo y `Pliego.kt` la pantalla que crece desde lo que se toca.
- `fuera/` y `ChargesWidget.kt`: los avisos y el widget, que leen lo guardado sin abrir la app. Solo hay una alarma, la del siguiente aviso. El recordatorio de los saldos (`patrimonio/Saldos.kt`) usa la misma y abre la bóveda solo para saber de cuándo es cada saldo.
- `MainActivity.kt`: lo que la pantalla le pide a Android (`Movil.kt`): permiso, huella o PIN, guardar y compartir.
- `datos/`: lee y guarda en el mismo sitio y con el mismo formato que la app web, y entiende sus copias de Drive. `Drive.kt` habla con Google, `Copia.kt` dice qué lleva la copia (una sola, con suscripciones y patrimonio, en `caudal.json` o en un archivo) y `Nube.kt` decide qué lado manda en cada parte. La copia va siempre cifrada con contraseña (`patrimonio/Sobre.kt`). Lo que no se entiende se deja aparte, sin perderlo.
- `calendario/`: la hoja del mes (`Pagina.kt`), cómo se pasa (`Bloc.kt`) y cómo se dobla (`Curva.kt`).
- `herramientas.mjs`: genera los logos (`Marcas.kt`), los dibujos (`Iconos.kt`) y `casos.json`, `completo.json`, `formularios.json`, `estadisticas.json`, `excel.json` y `notas.json`: miles de resultados calculados por la app web con los que se comprueba que Kotlin da lo mismo.
- `vuelta.mjs`: después de los tests, comprueba que la app web entiende lo que escribe Kotlin.

Hasta la 4.0 hubo versiones de prueba (alphas): sus notas siguen en Releases. Ahora los cambios se prueban en `develop`.

Tests y APK, con las herramientas de `C:\AndroidDev` y desde una ruta sin acentos: `gradlew testDebugUnitTest assembleRelease`.
Para probar algo sin tocar tus datos: `gradlew assembleRelease -Psufijo=.prueba`. Se instala aparte, como «Caudal (prueba)», con datos inventados.
Para probar la copia sin cuenta ni internet: `node compose/drive-falso.mjs` y `gradlew assembleRelease -Pdrive=http://10.0.2.2:8799`. Ese APK no se publica.

La app de prueba guarda su copia con otros nombres (`prueba-…`), para no mezclarse con la de verdad. Para conectarla hay que dar de alta en Google Cloud un segundo cliente de Android, igual que el primero pero con el paquete `com.adriloma.caudal.prueba`.

Las notas de versión (`assets/notas.json`) salen de `src/lib/notes.json` con `npm run notas`.

En Android 8 y 9 el mes cambia sin doblar la hoja: allí la tarjeta gráfica no sabe curvar imágenes.

## La web

Usa los cálculos, los datos y el modelo del móvil (`app/src/main/java`); las pantallas son suyas. Lo que acaba en `Android.kt` o en `Jvm.kt` es solo del móvil.

- `sitio/`: la web (Kotlin/JS y HTML), un proyecto de Gradle aparte: `gradlew -p sitio jsBrowserDistribution`. Lo que comparte con el móvil está en su `build.gradle.kts`; sus estilos, en `caudal.css`.
- `web/`: no se publica. Compila el código del móvil para el navegador y le pasa sus tests: `node web/probar.mjs`. De ahí salen también las clases de Java (`java/`) que usa `sitio/`. `skia/` es lo que necesita para compilar el paso de hoja.
- Se guarda en `localStorage`, cifrado con una llave del navegador que no se puede sacar (`CajaCifrada.kt` y `arca.js`). Si se borran los datos del sitio, se pierde todo: para eso están las copias.
- `intermediario/`: el servidor que hay detrás de `/api`. Pide los precios que un navegador no puede y mantiene conectado Google. No guarda datos de nadie. `node --test intermediario/probar.mjs` lo prueba.
- `node sitio/montar.mjs` junta la portada y la app en `publicar/`. Cómo se sube está en `CLAUDE.md`.
