# Notas de versión

<!-- Se genera con «node scripts/notas.mjs» a partir de compose/app/src/main/assets/notas.json -->

## 4.10.3: Más rápida

1 de enero de 2027

### Mejorado

- La web se abre antes, sobre todo la primera vez.
- «Ver un ejemplo» se abre antes.
- La app mira si hay una versión nueva cada cuatro horas, en vez de una vez al día.

## 4.10.2: Ajustes de la web y arreglos

31 de diciembre de 2026

### Añadido

- Uber Eats, con su logo, entre los servicios que puedes añadir.

### Mejorado

- En la web, Ajustes es la misma lista corta que en el móvil: ves cómo está cada cosa y la abres para cambiarla.
- Los periodos de la gráfica del patrimonio van juntos en una barra, y todas las gráficas del móvil se leen dejando el dedo pulsado.
- Arreglado: en la web, cerrar el aviso de un gestor de contraseñas podía abrir Patrimonio sin comprobar que eras tú.
- Arreglado: Patrimonio podía quedarse abierto si salías de él tocando un aviso.

### Eliminado

- Ya no se leen los datos ni las copias guardados con versiones anteriores a la 4.8.

## 4.10.1: Bancos con iniciales

31 de diciembre de 2026

### Mejorado

- Cajamar, Laboral Kutxa, Openbank, imagin y MyInvestor llevan sus iniciales en lugar de su logo. Tus cuentas no cambian.
- Caudal pasa a ser software libre, con licencia GPL-3.0.

## 4.10: Avisos de versión nueva

31 de diciembre de 2026

### Añadido

- Cuando haya una versión nueva, la app te avisa y te lleva a descargarla. Puedes dejarlo para otro día.
- Si una versión deja de funcionar bien, la app te pide actualizar antes de seguir. Tus datos no se tocan y antes puedes guardar una copia.

## 4.9: Ajustes más claros

31 de diciembre de 2026

### Mejorado

- Ajustes es ahora una lista corta: ves cómo está cada cosa y la tocas para cambiarla.
- Si la copia de Drive se para o Android bloquea los avisos, sale en rojo en su línea.
- El aviso de que la copia está parada te lleva directamente a arreglarla.

## 4.8.2: Mejor cerrada

31 de diciembre de 2026

### Mejorado

- Cambiar la contraseña de la copia pide tu huella o tu PIN.
- Con la app bloqueada, el botón «Pagado» de un aviso no apunta nada hasta que la desbloqueas.
- Un teclado conectado al móvil no puede tocar nada mientras la app está bloqueada.

## 4.8.1: Cambiar la contraseña

31 de diciembre de 2026

### Mejorado

- Al cambiar la contraseña de la copia, el primer campo ya no parpadea como si hubiera un error.
- Cambiarla tarda menos: las versiones anteriores de Drive se pasan a la nueva mientras sigues usando la app.

## 4.8: La copia lleva los ajustes

31 de diciembre de 2026

### Añadido

- La copia de seguridad incluye también el tope mensual y los ajustes: tema, hora de los avisos, bloqueo al abrir, recordatorio de saldos y repaso.
- Al restaurar un archivo ves qué ajustes van a cambiar. Los archivos guardados con una versión anterior no los llevan.

### Mejorado

- Un móvil nuevo que se conecta a Google Drive coge los ajustes de la copia. Después, cada aparato sigue con los suyos.

## 4.7: Nueva identidad en Android

30 de diciembre de 2026

### Mejorado

- Caudal cambia su identificador interno a «com.adriloma.caudal» para poder publicarse. Android la instala como una app nueva, junto a la anterior.
- Para pasar tus datos: en la app anterior, Ajustes > Copia de seguridad > «Guardar en un archivo»; en esta, «Restaurar desde un archivo». Comprueba que está todo antes de borrar la anterior.
- Después vuelve a poner el widget y a permitir los avisos.

## 4.6.3: Gasta menos

27 de diciembre de 2026

### Mejorado

- La app abre más rápido y gasta menos batería al abrirse. Se nota cuando el móvil termina de prepararla, cosa que suele hacer solo mientras carga.
- Volver a la app ya no baja dos veces la copia de Drive, ni la vuelve a bajar si la acaba de mirar: menos datos.
- Corregida una errata en el aviso de cuando dos copias no coinciden.

## 4.6.2: Seis arreglos

27 de diciembre de 2026

### Mejorado

- «Ver un ejemplo» y el recorrido inicial ya no cierran la app en abril.
- Sincronizar con un aparato sin actualizar ya no borra con quién compartes, lo que te han devuelto, la tarjeta o cuenta ni el repaso. Actualiza todos tus aparatos: los que sigan con una versión anterior avisarán de que no pueden leer la copia y la dejarán como está.
- Al añadir o quitar a alguien de una suscripción compartida, lo que ya te debían los demás no cambia.
- Al añadir varias de golpe, «Crear» ya no desmarca una que habías marcado.
- El ejemplo enseña siempre un cobro para hoy, también a fin de mes.
- Al pulsar «Ahora no» en los saldos se quita también la notificación del móvil.

## 4.6.1: Quién paga lo compartido

26 de diciembre de 2026

### Añadido

- Al compartir una suscripción puedes decir quién la paga: «La pago yo» u «Otra persona».

### Mejorado

- Si la paga otra persona, ya no se piden nombres ni sale «Quién te debe»: solo cuenta tu parte.
- En «Tarjetas y cuentas», en las que pagas tú sale el recibo entero aunque no hayas puesto nombres.
- En las que ya compartías sin nombres, eliges quién la paga desde su ficha.

## 4.6: Repaso, tarjetas, tu parte y deudas

26 de diciembre de 2026

### Añadido

- Repaso de suscripciones: cada pocos meses, Caudal te pregunta una a una si sigues usándolas, con lo que cuesta cada una al año. Puedes hacerlo cuando quieras desde Cuotas, posponerlo, pasarlo a cada 6 meses o apagarlo en Ajustes > Avisos.
- Al acabar el repaso ves cuánto te ahorras al año con las que diste de baja y cuáles te faltan. La baja la haces tú en cada servicio: la app solo la apunta.
- Cada suscripción puede decir con qué se paga (una tarjeta o cuenta, solo el nombre). En Cuotas, «Tarjetas y cuentas» enseña qué va con cada una y cuánto saldrá en los próximos 30 días.
- Si compartes una suscripción, pon nombre a quienes la comparten: verás quién te debe, marcas quién ha pagado y preparas el mensaje para pedírselo.
- Patrimonio: apunta tu hipoteca o tus préstamos y se restan del total. Verás lo que tienes, lo que debes y el resultado.

### Mejorado

- La gráfica «Todo» también resta lo que debes. Al apuntar una deuda vuelve a empezar ese día, porque de antes no se sabe cuánto debías.
- El tour pasa también por todo lo nuevo.
- Si usas la copia de seguridad en varios aparatos, actualízalos todos antes de editar: una versión anterior que guarde la copia puede perder lo nuevo.

## 4.5: El tour, por toda la app

26 de diciembre de 2026

### Mejorado

- El tour ya no enseña solo las pestañas: abre la ficha, el alta, las estadísticas, el tope, cada apartado de Patrimonio, sus herramientas y los ajustes.
- Va por apartados: puedes saltarte el que no te interese, o ir directo a uno desde la primera pantalla. Se repite desde Ajustes > Tour por la app.

## 4.4.2: Cada precio, en cuanto llega

26 de diciembre de 2026

### Mejorado

- En Patrimonio, cada precio aparece en cuanto llega, sin esperar a tener todos. Mientras se actualizan, el total puede ir cambiando.

## 4.4.1: Menos esperas

26 de diciembre de 2026

### Mejorado

- Al abrir la app, la copia de Google Drive ya no se comprueba dos veces seguidas: gasta la mitad de datos en el arranque.
- Con criptos compradas hace más de un año, los precios llegan antes: no se vuelve a descargar todo su historial cada vez que se abre.
- Cuotas y las estadísticas calculan más rápido cuando hay suscripciones de hace años.

## 4.4: Un tour para conocer la app

26 de diciembre de 2026

### Añadido

- La primera vez que abres Caudal, un tour de un minuto señala lo importante de cada pestaña, con datos inventados. Se puede saltar en cualquier momento.
- Se repite cuando quieras desde Ajustes > Tour por la app. Si ya usabas Caudal, no te saldrá solo al actualizar.

## 4.3.1: Los nombres, enteros en Cuotas

26 de diciembre de 2026

### Mejorado

- En el mapa de colores de Cuotas, un nombre largo ocupa dos líneas si la casilla tiene sitio, en vez de cortarse.

## 4.3: Mira un ejemplo y añade varias de golpe

26 de diciembre de 2026

### Añadido

- «Ver un ejemplo»: la app llena de datos inventados, para ver lo que hace antes de apuntar nada. Lo tuyo no se toca ni se guarda nada de lo que hagas dentro. Está en las pantallas vacías y en Ajustes.
- En el buscador, «Añadir varias de golpe»: marca las que tengas y pon el importe y el día de todas en una sola pantalla.

## 4.2: Tus saldos, al día

26 de diciembre de 2026

### Añadido

- Si algún saldo del banco lleva un mes sin tocar, lo recuerda arriba de Patrimonio y con un aviso en el móvil, como mucho una vez al mes. El aviso no enseña cantidades.
- Una pantalla para actualizar todos los saldos seguidos: en Patrimonio > Lo que tengo > Actualizar saldos.
- El recordatorio se apaga en Ajustes > Avisos.

## 4.1.2: Lo oculto, oculto del todo

26 de diciembre de 2026

### Mejorado

- Con los importes ocultos, al tocar un banco, una operación, la meta o un aviso salen puntos en vez de una casilla vacía, y no se puede escribir. Un botón los vuelve a mostrar.
- «Vender todo» y «Todas» no salen con los importes ocultos, porque escribían la cantidad.
- Patrimonio ya no se puede capturar ni grabar, y sale en blanco entre las apps recientes.

## 4.1.1: La gráfica de tu total, arreglada

26 de diciembre de 2026

### Mejorado

- En Patrimonio, la gráfica de «Todo» empieza cuando se sabe el saldo de todos tus bancos. Antes pintaba meses en los que solo se sabían las inversiones y, al final, una subida que no había existido.
- La línea, las fechas y las cifras de encima son de los mismos días.
- Si apuntas un banco más adelante, la gráfica vuelve a empezar ese día y te lo dice. No se borra nada.

## 4.1: Una sola copia de seguridad, cifrada

25 de diciembre de 2026

### Añadido

- Guardar la copia en un archivo y restaurarla desde ese archivo, sin necesidad de Google: en Ajustes > Copia de seguridad.
- Antes de restaurar se enseña qué trae la copia y qué cambiaría.

### Mejorado

- Las suscripciones y el patrimonio van juntos en una sola copia, con una sola contraseña, y siempre cifrada. Sin contraseña no hay copia, y si la olvidas nadie puede abrirla.
- Si tenías copias de antes en Drive, escribe tu contraseña (la del patrimonio, si tenías dos) y se juntan. Las antiguas no se borran hasta que pulses «Borrar las copias de antes».
- Actualiza todos tus aparatos: uno sin actualizar no ve la copia nueva.
- Se guardan las 10 versiones anteriores, en vez de 5.
- El Excel queda para mirar y hacer cuentas; para recuperar tus datos está la copia.

## 4.0: Patrimonio, con mucho más y más ordenado

25 de diciembre de 2026

### Añadido

- Meta de ahorro: pon a cuánto quieres llegar y verás cuánto llevas y cuándo llegarás.
- «Cómo puede crecer»: lo que podrías tener dentro de unos años. Mantén pulsada la gráfica para verlo año a año.
- «Comparar con el mundo»: lo que tendrías hoy si hubieras metido el mismo dinero en el índice mundial.
- «Comparar con la inflación»: cuánto poder de compra pierde al año el dinero quieto en el banco.
- En cada inversión: los dividendos cobrados, la aportación de cada mes, «Si vendes hoy» y, en las criptos, moverlas de sitio.
- El reparto que quieres para tus inversiones, con dónde meter lo siguiente.
- El interés de tus cuentas remuneradas y lo que te dan al mes.
- Tu total en el tiempo, contando los bancos, y cuánto ha cambiado en el plazo que mires.
- En Cuotas: buscar entre tus suscripciones, lo que llevas pagado en cada una y lo que viene en los próximos 12 meses.
- Exportar el patrimonio a Excel, desde Ajustes.
- Accesos directos al mantener pulsado el icono de la app.

### Mejorado

- Patrimonio ya no es una página larga: el total arriba y, debajo, Resumen, Lo que tengo y Analizar. Al volver a la pestaña sigues donde estabas.

## 3.13: El ojo se acuerda

25 de diciembre de 2026

### Mejorado

- Si ocultas los importes de Patrimonio con el ojo, siguen ocultos la próxima vez que abras la app, hasta que vuelvas a tocarlo.

## 3.11: Logo nuevo

25 de diciembre de 2026

### Mejorado

- Caudal estrena icono: una gota hecha con cuatro bloques de color, porque la app ya no es solo un calendario de suscripciones.
- Los avisos llevan la misma gota.

## 3.10: Las filas de Patrimonio, alineadas

25 de diciembre de 2026

### Mejorado

- En «Nueva inversión», «Dinero en un banco» lleva el mismo recuadro que «Crear una propia», y los dibujos y los textos empiezan en el mismo sitio.
- Lo mismo en el resto de filas parecidas de Patrimonio, como añadir un banco o apuntar un traspaso.

## 3.9: El gráfico, de mayor a menor

25 de diciembre de 2026

### Mejorado

- En el gráfico de Patrimonio, las inversiones van ordenadas de mayor a menor, y una que vale menos ya no sale igual de grande que otra que vale más, ni con más datos.
- El gráfico de Suscripciones se ordena igual, y caben más nombres e importes.

## 3.8: Traspasos, regalos y dónde está cada cripto

25 de diciembre de 2026

### Añadido

- Los traspasos entre fondos se apuntan como tales y conservan la fecha y el coste de las compras de origen. Si ya apuntaste uno como compra, tócalo en su historial y cámbialo a «Traspaso».
- En cada cripto puedes elegir en qué exchange o cold wallet está, y ver cuánto tienes en cada sitio.
- Los regalos de criptos se apuntan aparte: no suman a «Has puesto» y todo su valor cuenta como ganancia.
- La copia de las suscripciones en Google Drive se puede cifrar con una contraseña, en Ajustes. Si la olvidas, nadie puede recuperar esa copia.
- Actualiza todos tus móviles antes de apuntar un traspaso, un sitio o un regalo, o de poner contraseña a la copia. La 3.7 y las anteriores no pueden abrir esos datos.

### Mejorado

- Cajamar, Laboral Kutxa, Openbank, imagin y MyInvestor salen con su logo.

## 3.7: Los fondos, como en la orden del banco

25 de diciembre de 2026

### Añadido

- Avisa si en la compra de un fondo pusiste lo que pediste invertir en vez del importe neto.

### Mejorado

- Con lo que pediste y el valor liquidativo, calcula las participaciones que da el banco y lo que se invierte de verdad.
- Al apuntar un fondo, los datos se llaman igual que en la orden: importe neto y valor liquidativo.

## 3.6: El precio que escribes se queda

25 de diciembre de 2026

### Mejorado

- Si apuntas una compra por su total y su precio, se guarda y se enseña ese precio. Antes salía el resultado de dividir el total entre la cantidad redondeada.
- Al corregirla se abre igual que la escribiste.

## 3.5: Avisa si una compra no cuadra

24 de diciembre de 2026

### Añadido

- Al apuntar o corregir una compra o una venta, la app la compara con lo que valía ese día y te avisa si no cuadra. Con un toque calcula la cantidad o pone el precio.
- En las compras y ventas de cada inversión se señalan las que conviene revisar.

## 3.4: Compras por el total y nombres enteros

24 de diciembre de 2026

### Mejorado

- Los fondos salen con su nombre entero, sin abreviaturas ni símbolos. También los que ya tenías.
- Al corregir una compra de un fondo se abre con su cantidad y su total. Si cambias a cantidad y precio, el otro importe ya sale calculado.

## 3.3: Tus bancos, en el patrimonio

24 de diciembre de 2026

### Añadido

- Apunta el dinero que tienes en cada banco y se suma a tu patrimonio. El saldo lo escribes tú: la app no se conecta con tu banco.
- 23 bancos para elegir, como BBVA, Santander, CaixaBank, ING, ABANCA, Revolut o Trade Republic. Si falta el tuyo, ponle tú el nombre.

### Mejorado

- El reparto dice cuánto está en bancos y cuánto invertido.

## 3.2: Compras que cuadran con tu banco

24 de diciembre de 2026

### Añadido

- Apunta una compra o una venta con el total y el precio: la cantidad la calcula la app, con los decimales que use tu banco.

### Mejorado

- En los fondos se pide la cantidad y el total, que es lo que cuadra al céntimo. Puedes elegir otra forma.
- Al corregir algo apuntado con su total, sale ese total.

## 3.1: El último valor de tus fondos

24 de diciembre de 2026

### Mejorado

- Los fondos usan el último valor publicado. Antes podían ir un día por detrás, y lo que valían no cuadraba con tu banco.

## 3.0: Caudal, ahora con tu patrimonio

24 de diciembre de 2026

### Añadido

- Pestaña Patrimonio para llevar tus fondos indexados, ETF, acciones y criptos: qué compraste, cuándo y a qué precio, y cuánto vale ahora.
- Busca un producto por su nombre, su sigla o su ISIN. El precio se actualiza solo con Yahoo Finance y CoinGecko, o lo pones tú.
- Logos de iShares, Vanguard, Bitcoin, Ethereum y Solana. Las demás inversiones llevan su sigla.
- Lo que ganas o pierdes en total, hoy y al año, la gráfica de su evolución y cómo se reparte.
- Ventas, con lo que ganaste en cada una y por año. Se vende primero lo más antiguo. Es orientativo.
- Patrimonio se guarda cifrado en el móvil y pide siempre tu huella o tu PIN. Un botón tapa los importes.
- Copia del patrimonio en tu Drive, solo si le pones una contraseña. Sube ya cifrada y, si la olvidas, nadie puede recuperarla.

### Mejorado

- La app pasa a llamarse Caudal, y la pestaña Suscripciones, Cuotas. Tus datos siguen igual.

## 2.5: El nombre ya no da un salto

24 de diciembre de 2026

### Mejorado

- Al volver de una suscripción, el nombre y el importe llegan con su tamaño exacto. Antes el nombre se veía doble un instante y cambiaba de tamaño de golpe.

## 2.4: La ficha, sin parpadeo

24 de diciembre de 2026

### Mejorado

- Al abrir una suscripción, su logo, su nombre, el importe y el botón ya no desaparecen: se mueven hasta su sitio en la ficha, y al volver hacen el camino contrario.
- Desde un día o una fila, viaja el logo.

## 2.3: Animaciones con más calma

24 de diciembre de 2026

### Mejorado

- La ficha crece desde lo que tocas, y vuelve a ello, más despacio y sin parpadeo.
- Al pulsar «Ya está pagado», el color del siguiente cobro se extiende también con más calma.

## 2.2: Solo las 5 últimas copias

24 de diciembre de 2026

### Mejorado

- En Drive quedan la copia actual y las 5 versiones anteriores más recientes. Antes podían juntarse unas 40.

### Eliminado

- La copia de cada día de los últimos 30. Las que sobren se borran la próxima vez que cambies algo.

## 2.1: Interfaz a color

24 de diciembre de 2026

### Añadido

- Arriba del todo, el próximo cobro con el color de su marca. «Ya está pagado» lo marca, y se puede deshacer.
- Un mapa del gasto en Suscripciones: cuanto más cuesta una al mes, más ocupa.
- Lo pagado este año en la ficha de cada suscripción, mes a mes.
- Los cobros del mes, debajo del calendario: por revisar, por pagar y pagados, con lo que suman.

### Mejorado

- Diseño nuevo en toda la app, el widget y el icono: blanco o negro, y el color lo ponen tus servicios.
- En el mes, el color vivo está por pagar, el apagado ya está pagado y el borde rojo ha fallado.
- La ficha ocupa toda la pantalla y crece desde lo que tocas. Al terminar de editar se vuelve a ella.
- Tocar un día con un solo cobro abre su suscripción.
- En Estadísticas, cada suscripción tiene una barra con lo que pesa.
- Con un teclado físico, Intro ya no pulsa lo que hay detrás de una ventana.

### Eliminado

- El aspecto de papel y la esquina que se arrastraba. El mes se pasa con las flechas.

## 2.0: Rehecha para Android

24 de diciembre de 2026

### Añadido

- Si Android tiene bloqueados los avisos, un botón te lleva a sus ajustes.

### Mejorado

- App hecha de nuevo como app nativa, con las mismas funciones y tus datos de siempre. Ya no necesita «Android System WebView».
- Los avisos y el widget se ponen al día solos al reiniciar el móvil o actualizar la app.
- Si el móvil estaba apagado a la hora de un aviso, al encenderlo dice los días que faltan de verdad.
- Si la copia en Drive falla por falta de conexión, se termina sola en cuanto vuelve.

## 1.16: Notas de versión

24 de diciembre de 2026

### Añadido

- Apartado «Notas de versión» en Ajustes, con lo añadido, mejorado y eliminado en cada versión.

## 1.15: Versiones anteriores de la copia

23 de diciembre de 2026

### Añadido

- Historial de la copia en Google Drive: puedes volver a una versión anterior y ver antes qué cambiará.

### Mejorado

- Si la copia de Drive y la del móvil no coinciden, la que descartes queda guardada en el historial.

## 1.14: Otras monedas

23 de diciembre de 2026

### Añadido

- Precios en dólares, libras y otras 10 monedas, sumados en euros.
- Cambio oficial del Banco Central Europeo, que se actualiza solo.
- El precio en su moneda aparece en la lista, la ficha, los avisos y el Excel.

## 1.13: Exportar a Excel

23 de diciembre de 2026

### Añadido

- Exportación de tus suscripciones y cobros a un archivo de Excel, para guardarlo o compartirlo.

## 1.12: Bloqueo de la app

23 de diciembre de 2026

### Añadido

- Bloqueo con huella, cara o PIN al abrir la app y al volver tras más de un minuto.

## 1.11: Notas y web para cancelar

23 de diciembre de 2026

### Añadido

- Cuenta, notas y web de cancelación en cada suscripción.
- Búsqueda de cómo cancelarla si no has puesto su web.

## 1.10: Tope mensual

23 de diciembre de 2026

### Añadido

- Tope de gasto al mes, con aviso cuando te pasas.

## 1.9: Estadísticas

23 de diciembre de 2026

### Añadido

- Pantalla de estadísticas con lo pagado cada mes y los cambios de precio.

## 1.8: Gastos compartidos

23 de diciembre de 2026

### Añadido

- Suscripciones compartidas: en los totales solo cuenta tu parte.

## 1.7: Widget

23 de diciembre de 2026

### Añadido

- Widget con los próximos cobros para la pantalla de inicio.

## 1.6: Hora de los avisos

23 de diciembre de 2026

### Añadido

- Puedes elegir la hora de los avisos.
- Botón «Pagado» en el propio aviso, que se puede deshacer.

## 1.5: Pagos únicos y pruebas gratis

23 de diciembre de 2026

### Añadido

- Pagos únicos, para lo que compras por un tiempo y no se renueva.
- Pruebas gratis, con la fecha en que empiezan a cobrarte.

## 1.4.1: Botones de los cobros

23 de diciembre de 2026

### Mejorado

- Los botones «Marcar fallido» y «Marcar pagado» ya no tapan el texto del cobro.

## 1.4: Periodo personalizado

23 de diciembre de 2026

### Añadido

- Opción «Personalizado» en «Se cobra cada», por ejemplo cada 3 años.

## 1.3: Animaciones más fluidas

23 de diciembre de 2026

### Mejorado

- Pasar de mes en el calendario va mucho más fluido.

### Eliminado

- Desenfoque de los números al cambiar, porque ralentizaba la app.

## 1.2: Copia en Google Drive

23 de diciembre de 2026

### Añadido

- Copia de seguridad en tu Google Drive, para recuperar tus datos en otro móvil.

## 1.1: Synergym

23 de diciembre de 2026

### Añadido

- Synergym en la lista de servicios, con su logo.

## 1.0: Primera versión

23 de diciembre de 2026

### Añadido

- Calendario con los cobros de cada mes.
- Alta, edición, pausa y baja de suscripciones, con los logos de los servicios más conocidos.
- Avisos antes de cada cobro.
- Tema claro y oscuro.
