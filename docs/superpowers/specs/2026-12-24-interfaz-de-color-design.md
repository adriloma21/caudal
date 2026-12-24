# Interfaz de color: diseño (aprobado en el chat el 2026-12-24)

**Para qué:** que la app deje de parecer genérica. El color lo ponen las suscripciones, no un fondo crema con acento amarillo. Cambia el aspecto; los datos, los cálculos, los avisos y la copia siguen igual.

**Referencia:** `docs/propuesta-interfaz/` (`plantilla.html` es la fuente; `node docs/propuesta-interfaz/montar.mjs` genera `index.html`).

**Reglas**
- Fondo blanco o casi negro, neutro. Sin segundo color: lo seleccionado se invierte.
- Color vivo de una marca: el más vivo de los dos suyos. Si ninguno lo es (GitHub, Notion), el del texto. Encima, blanco si contrasta 4,5 a 1; si no, casi negro.
- Letra Archivo; más ancha en títulos y cifras.
- Tres movimientos: abrir la ficha, pasar la hoja del mes y marcar pagado.

**Pantallas**
- *Mes:* arriba, el próximo cobro con el color de su marca y «Ya está pagado» (se puede deshacer). Debajo, el mes: vivo por pagar, apagado pagado, borde rojo fallido. Tocar un día con un cobro abre su ficha; si tiene varios, los muestra. Arrastrar elige varios días.
- *Suscripciones:* mapa con el área según lo que cuesta al mes, tope y lista.
- *Ficha:* cabecera con el color de la marca, abierta desde lo tocado, y pagos del año.
- *Barra:* de lado a lado, con tres destinos y añadir.

**Enfoques:** retocar la interfaz de papel (menos cambio, mismo problema); esta (elegida); calendario de papel y color en el resto (dos estilos a la vez).

**Se conserva de la anterior:** pasar la hoja del mes. El resto del papel queda en la rama `interfaz-papel`, que es la 2.0.

**Etapas**, cada una en su rama `feature/…`, fusionada en `interfaz-color` con su alpha:
1. `color-mes`: colores, letra, barra y pantalla del mes.
2. `color-suscripciones`: mapa y lista.
3. `color-ficha`: ficha y su apertura.
4. `color-resto`: formulario, buscador, estadísticas, ajustes, bloqueo y widget.
5. `version-2.1`: notas y versión. Solo entonces, `interfaz-color` pasa a `main`.
