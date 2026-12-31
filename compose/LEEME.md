# La app, en Kotlin con Jetpack Compose

- `cobros/`: todos los cálculos: cobros, edición, gasto, tope, monedas, avisos, widget, bloqueo y el archivo de Excel (`Excel.kt`).
- `comun/`: lo que hay dentro de las hojas y los formularios, escrito una vez para el móvil y la web con piezas que se llaman igual en la `ui/` de cada uno.
- `pantallas/`: lo que solo es del móvil: la lista, el detalle, los ajustes, el candado y el tour. `App.kt` las une con la barra de abajo y `Modelo.kt` guarda cada cambio.
- `patrimonio/`: los fondos, ETF, acciones y criptos. `Cuentas.kt` calcula, `Precios.kt` pregunta a Yahoo y CoinGecko, `Boveda.kt` lo guarda cifrado. Las ventas salen de lo más antiguo (FIFO) y en criptos cuenta la moneda entera, esté en el exchange o la wallet que esté, como dice la consulta V1550-25 de la DGT. Sus pantallas están en `comun/` y las une `ModeloPatrimonio.kt`. Las deudas se restan del resultado y de la gráfica «Todo» (`Total.kt`); no cuentan en las ganancias, la meta, el reparto ni la proyección, y la gráfica empieza cuando se sabe lo de todos los bancos y deudas.
- `pantallas/Tour.kt`: el tour de la primera apertura (se repite desde Ajustes), por apartados. Cada parada dice qué abrir; se pinta sobre el ejemplo, salvo la parte de Ajustes, y cada pantalla marca con `hito` (`ui/Hitos.kt`) lo que se puede señalar.
- `EjemploParaVer.kt`: «Ver un ejemplo». Es otro `Modelo` sobre un `Aparato` en memoria, con datos inventados: no guarda, no avisa y no toca el widget ni Drive.
- `ui/`: las piezas comunes. `Vivo.kt` saca el color de cada marca, `Hoja.kt` es la ventana que sube desde abajo y `Pliego.kt` la pantalla que crece desde lo que se toca.
- `fuera/` y `ChargesWidget.kt`: los avisos y el widget, que leen lo guardado sin abrir la app. Solo hay una alarma, la del siguiente aviso. El recordatorio de los saldos (`patrimonio/Saldos.kt`) usa la misma y abre la bóveda solo para saber de cuándo es cada saldo.
- `MainActivity.kt`: lo que la pantalla le pide a Android (`Movil.kt`): permiso, huella o PIN, guardar y compartir.
- `datos/`: lee y guarda los datos. `Drive.kt` habla con Google, `Copia.kt` dice qué lleva la copia (una sola, con suscripciones y patrimonio, en `caudal.json` o en un archivo) y `Nube.kt` decide qué lado manda en cada parte. La copia va siempre cifrada con contraseña (`patrimonio/Sobre.kt`). Lo que no se entiende se deja aparte, sin perderlo.
- `calendario/`: la hoja del mes (`Pagina.kt`), cómo se pasa (`Bloc.kt`) y cómo se dobla (`Curva.kt`).
- `app/src/test/resources/*.json`: miles de resultados que calculó la app web, la de antes de la 2.0, con los que se comprueba que los cálculos no cambian. Ya no se generan.

Hasta la 4.0 hubo versiones de prueba (alphas): sus notas siguen en Releases. Ahora los cambios se prueban en `develop`.

Tests y APK, con las herramientas de `C:\AndroidDev` y desde una ruta sin acentos: `gradlew detekt testDebugUnitTest assembleRelease`. `detekt` es el linter (`detekt.yml`).
Para probar algo sin tocar tus datos: `gradlew assembleRelease -Psufijo=.prueba`. Se instala aparte, como «Caudal (prueba)», con datos inventados.
Para probar la copia sin cuenta ni internet: `node compose/drive-falso.mjs` y `gradlew assembleRelease -Pdrive=http://10.0.2.2:8799`. Ese APK no se publica.

La app de prueba guarda su copia con otros nombres (`prueba-…`), para no mezclarse con la de verdad. Para conectarla hay que dar de alta en Google Cloud un segundo cliente de Android, igual que el primero pero con el paquete `com.adriloma.caudal.prueba`.

Las notas de versión se escriben en `assets/notas.json`, y `node scripts/notas.mjs` genera con ellas `CHANGELOG.md`.

En Android 8 y 9 el mes cambia sin doblar la hoja: allí la tarjeta gráfica no sabe curvar imágenes.

## La web

Usa los cálculos, los datos y el modelo del móvil (`app/src/main/java`); las pantallas son suyas. Lo que acaba en `Android.kt` o en `Jvm.kt` es solo del móvil.

- `sitio/`: la web (Kotlin/JS y HTML), un proyecto de Gradle aparte: `gradlew -p sitio jsBrowserDistribution`. Lo que comparte con el móvil está en su `build.gradle.kts`; sus estilos, en `caudal.css`.
- `node sitio/probar.mjs` le pasa a la web los tests del móvil, los mismos archivos, menos los de `pantallas/`. Las clases de Java que usa el código compartido (`BigDecimal`, `LocalDate`…) están en `sitio/src/jsMain/kotlin/java`.
- Se guarda en `localStorage`, cifrado con una llave del navegador que no se puede sacar (`CajaCifrada.kt` y `arca.js`). Si se borran los datos del sitio, se pierde todo: para eso están las copias.
- `intermediario/`: el servidor que hay detrás de `/api`. Pide los precios que un navegador no puede y mantiene conectado Google. No guarda datos de nadie. `node --test intermediario/probar.mjs` lo prueba.
- `node sitio/montar.mjs` junta la portada y la app en `publicar/`. Cómo se sube está en `CLAUDE.md`.
