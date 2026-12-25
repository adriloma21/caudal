# Patrimonio (versión 3.0)

Aprobado en el chat el 2026-12-24. Una pestaña para llevar al día fondos indexados, ETF, acciones y criptos: cuándo se compró, a qué precio, cuánto vale ahora y cómo va. La app pasa a llamarse **Caudal** (el paquete no cambia, para que se instale encima).

## Qué hace
- Resumen: valor, puesto, ganancia en euros y tanto por ciento, cambio de hoy, gráfica de evolución y reparto por clase.
- Por inversión: cantidad, precio medio, precio actual con su fecha, ganancia, lo realizado, comisiones, al año (TIR) e historial.
- Apuntar compras y ventas buscando por nombre, sigla o ISIN; o uno propio con el precio a mano.
- Ventas por año, primero lo más antiguo (FIFO). Orientativo.
- Traspasos entre fondos: lo que llega conserva la fecha y el coste de sus compras, y no cuenta como venta. El fondo de origen puede estar en la app (sale primero lo más antiguo) o escribirse a mano. Son dos operaciones con el mismo `id`, una en cada fondo. Con traspasos, el patrimonio se guarda con el formato 3, que las versiones anteriores no abren; sin ellos, como siempre.
- Criptos: cada operación puede decir en qué exchange o cold wallet está (`Sitios.kt`, o un nombre propio). El lugar no cambia las cuentas: el FIFO es uno por moneda, estén donde estén, como dice la consulta V1550-25 de la DGT. Al moverlas se corrige el lugar; no hay un movimiento para eso.
- Regalos de criptos (bonos, promociones): entran con coste cero, así que no suman a «Has puesto» y todo su valor es ganancia. Su `precio` es lo que valían al llegar, y se enseña por año junto a las ventas.
- Con lugares o regalos, el patrimonio se guarda con el formato 4, que las versiones anteriores no abren.

## Qué no hace
Aconsejar, operar, conectarse a brókers, dividendos, desdoblamientos ni calcular impuestos.

## Privacidad
- En el móvil: todo cifrado con AES-256-GCM y una clave de Android Keystore, también los precios guardados. La pestaña pide huella o PIN.
- En Drive: archivo aparte, cifrado con una contraseña (PBKDF2-HMAC-SHA256, 600.000 iteraciones, AES-256-GCM). Sin contraseña no se sube. No se puede recuperar.
- Las fuentes de precios ven qué producto se consulta y la IP, nunca cantidades. No se registra nada (Log) de lo que se tiene.
- Las suscripciones siguen como estaban.

## Formas que se pensaron
1. Cifrar todo con la contraseña también en el móvil: más fuerte, pero pediría la contraseña cada vez.
2. Solo la clave del móvil: cómodo, pero la copia de Drive no se podría abrir en otro.
3. **Elegida:** clave del móvil para lo local y contraseña para Drive.

## Precios
Yahoo Finance (no oficial) por ISIN o nombre, CoinGecko para criptos y el cambio del BCE que la app ya usa. Siempre se puede poner el precio a mano.

## Piezas y ramas
`patrimonio/Modelo.kt` y las firmas de cada archivo son el contrato. `-cuentas`: Cuentas.kt y Formulario.kt. `-boveda`: Boveda.kt, NubePatrimonio.kt y el cifrado. `-precios`: Precios.kt. `-pantallas`: pantallas/patrimonio. La integración (App, Modelo, Ajustes, nombre) va en `feature/patrimonio`.
