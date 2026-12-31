<div align="center">

<img src="docs/capturas/cabecera-oscura.png" width="100%" alt="Caudal. Lo que pagas y lo que tienes, claro. Suscripciones y patrimonio, sin crear cuenta.">

[**Descargar**](https://github.com/adriloma21/caudal/releases/latest) · [**Abrir en la web**](https://caudal.adriloma.com/demo/) · [**Wiki**](https://github.com/adriloma21/caudal/wiki) · [Novedades](CHANGELOG.md)

<img src="docs/capturas/demo.gif" width="31%" alt="Recorrido por la app: el calendario de cobros, lo que se paga al mes y el patrimonio"> <img src="docs/capturas/patrimonio.png" width="31%" alt="Patrimonio, con cada inversión en un mapa de colores"> <img src="docs/capturas/futuro.png" width="31%" alt="Cálculo de cuánto podrían crecer las inversiones en 10 años">

<img src="docs/capturas/web-oscura.png" width="100%" alt="Caudal en la web: el calendario de cobros, el próximo cobro y lo que queda por pagar este mes">

<img src="docs/capturas/web-resumen.png" width="49%" alt="Patrimonio en la web, resumen: el total, su evolución en el último año y la meta de ahorro"> <img src="docs/capturas/web-tengo.png" width="49%" alt="Patrimonio en la web, lo que tengo: las inversiones en un mapa de colores y las cuentas del banco">
<img src="docs/capturas/web-ficha.png" width="49%" alt="La ficha de un fondo en la web, con su evolución y sus compras"> <img src="docs/capturas/web-crecer.png" width="49%" alt="Cuánto podrían crecer las inversiones en 10 años, en la web">

<sub>Capturas con datos inventados.</sub>

</div>

## Qué hace

- **Calendario de cobros** con el próximo arriba, avisos antes de cada uno y widget en el móvil.
- **Fácil de empezar**: un tour por toda la app la primera vez, un ejemplo con datos inventados para ver qué hace y varias suscripciones añadidas de golpe.
- **Cuánto gastas** al mes y al año, con estadísticas, tope mensual, con qué tarjeta o cuenta se paga cada cosa y lo que viene en los próximos 12 meses.
- **Lo compartido**: cuenta solo tu parte. Si pagas tú, ves quién te debe y preparas el mensaje para pedírselo.
- **Repaso**: cada pocos meses te pregunta si sigues usando cada suscripción y lo que te cuesta al año.
- **Patrimonio**: fondos, ETF, acciones, criptos y el dinero del banco, con lo que ganas o pierdes, repartido en Resumen, Lo que tengo y Analizar. La hipoteca y los préstamos se restan del total. Una vez al mes te recuerda poner al día los saldos del banco.
- **Para decidir**: meta de ahorro, cómo puede crecer tu dinero y comparación con el mundo y con la inflación.
- **Privada**: sin cuentas, y lo que apuntas no pasa por ningún servidor de Caudal. Patrimonio va cifrado y con huella o PIN.
- **Una sola copia de seguridad, siempre cifrada** con tu contraseña: en tu Google Drive, para tener lo mismo en todos tus aparatos, o en un archivo que guardas donde quieras.

## Instalar

| Dónde | Cómo |
|---|---|
| **Android** 8 o posterior | Descarga el `.apk` y ábrelo. Para actualizar, instálalo encima. |
| **iPhone, tablet y ordenador** | [En la web](https://caudal.adriloma.com/demo/), sin instalar nada. [Cómo tener lo mismo que en el móvil](https://github.com/adriloma21/caudal/wiki/Caudal-en-la-web). |

> [!WARNING]
> No desinstales la app del móvil para actualizarla: al desinstalarla **se borran sus datos**.

## Más en la wiki

[Instalar y actualizar](https://github.com/adriloma21/caudal/wiki/Instalar-y-actualizar) ·
[Suscripciones](https://github.com/adriloma21/caudal/wiki/Suscripciones) ·
[Patrimonio](https://github.com/adriloma21/caudal/wiki/Patrimonio) ·
[Copia en Google Drive](https://github.com/adriloma21/caudal/wiki/Copia-en-Google-Drive) ·
[Privacidad](https://github.com/adriloma21/caudal/wiki/Privacidad-y-seguridad) ·
[Caudal en la web](https://github.com/adriloma21/caudal/wiki/Caudal-en-la-web) ·
[Preguntas frecuentes](https://github.com/adriloma21/caudal/wiki/Preguntas-frecuentes)

## Para desarrollar

Kotlin y Jetpack Compose, en [`compose/`](compose/LEEME.md). En Windows, con Git Bash:

```sh
sh build-apk.sh   # tests y Caudal.apk
```

La clave de firma no está en el repositorio. Los detalles están en [Compilar y publicar](https://github.com/adriloma21/caudal/wiki/Compilar-y-publicar).

## Licencia

Caudal es software libre, con licencia [GPL-3.0](LICENSE): puedes usarlo, estudiarlo y cambiarlo. Si repartes una versión tuya, tiene que llevar la misma licencia y su código.

- Como permiso adicional (sección 7 de la GPL-3.0), puedes combinarlo con Google Play Services y repartir el resultado.
- La licencia no cubre el nombre ni el logotipo de Caudal, los nombres y logotipos de otras marcas, ni la música del tráiler: «Deep Urban», de Eugenio Mininni, con la licencia de Mixkit.
- Lo que Caudal usa de otras personas está en [licencias de terceros](compose/app/src/main/assets/licencias.txt).

---

El calendario es una adaptación de [Payment calendar de Curve UI](https://curveui.com/components/payment-calendar) (licencia MIT). Los nombres y logotipos pertenecen a sus dueños y solo se usan para identificar cada servicio. Caudal no tiene relación con ellos ni cuenta con su patrocinio.
