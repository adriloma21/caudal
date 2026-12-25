<div align="center">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/capturas/cabecera-oscura.png">
  <img src="docs/capturas/cabecera-clara.png" alt="Caudal. Lo que pagas y lo que tienes, claro. Suscripciones y patrimonio, sin crear cuenta.">
</picture>

[**Descargar**](https://github.com/adriloma21/control-suscripciones/releases/latest) · [**Wiki**](https://github.com/adriloma21/control-suscripciones/wiki) · [Novedades](CHANGELOG.md)

<img src="docs/capturas/demo.gif" width="31%" alt="Recorrido por la app: el calendario de cobros, lo que se paga al mes y el patrimonio"> <img src="docs/capturas/patrimonio.png" width="31%" alt="Patrimonio, con cada inversión en un mapa de colores"> <img src="docs/capturas/futuro.png" width="31%" alt="Cálculo de cuánto podrían crecer las inversiones en 10 años">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/capturas/web-oscura.png">
  <img src="docs/capturas/web-clara.png" alt="Muy pronto, Caudal en la web para iPhone, Mac, Linux y Windows: el calendario de cobros en el ordenador y el patrimonio en el iPhone">
</picture>

<sub>Capturas con datos inventados. La web todavía no está publicada.</sub>

</div>

## Qué hace

- **Calendario de cobros** con el próximo arriba, avisos antes de cada uno y widget en el móvil.
- **Cuánto gastas** al mes y al año, con estadísticas, tope mensual, cuotas compartidas y lo que viene en los próximos 12 meses.
- **Patrimonio**: fondos, ETF, acciones, criptos y el dinero del banco, con lo que ganas o pierdes, repartido en Resumen, Lo que tengo y Analizar.
- **Para decidir**: meta de ahorro, cómo puede crecer tu dinero y comparación con el mundo y con la inflación.
- **Privada**: sin servidor propio. Patrimonio va cifrado y con huella o PIN.
- **Copia opcional en tu Google Drive**, con contraseña si quieres, para tener lo mismo en todos tus aparatos.

## Instalar

| Dónde | Cómo |
|---|---|
| **Android** 8 o posterior | Descarga el `.apk` y ábrelo. Para actualizar, instálalo encima. |
| **Windows** 10 u 11 (desde la 3.12) | Descarga el `.msi` y ábrelo. Si avisa de «editor desconocido»: **Más información > Ejecutar de todas formas**. |
| **Navegador** | Con el programa de Windows: botón derecho en su icono junto al reloj, **Abrir en el navegador**. |
| **iPhone, Mac y Linux** | Muy pronto, en la web. [Qué tendrá](https://github.com/adriloma21/control-suscripciones/wiki/Caudal-en-la-web). |

> [!WARNING]
> No desinstales la app del móvil para actualizarla: al desinstalarla **se borran sus datos**.

## Más en la wiki

[Instalar y actualizar](https://github.com/adriloma21/control-suscripciones/wiki/Instalar-y-actualizar) ·
[Suscripciones](https://github.com/adriloma21/control-suscripciones/wiki/Suscripciones) ·
[Patrimonio](https://github.com/adriloma21/control-suscripciones/wiki/Patrimonio) ·
[Copia en Google Drive](https://github.com/adriloma21/control-suscripciones/wiki/Copia-en-Google-Drive) ·
[Privacidad](https://github.com/adriloma21/control-suscripciones/wiki/Privacidad-y-seguridad) ·
[Caudal en la web](https://github.com/adriloma21/control-suscripciones/wiki/Caudal-en-la-web) ·
[Preguntas frecuentes](https://github.com/adriloma21/control-suscripciones/wiki/Preguntas-frecuentes)

## Para desarrollar

Kotlin y Jetpack Compose, en [`compose/`](compose/LEEME.md). En Windows, con Git Bash:

```sh
sh build-apk.sh       # tests y Caudal.apk
sh build-windows.sh   # tests y Caudal.msi
```

La clave de firma no está en el repositorio. Los detalles están en [Compilar y publicar](https://github.com/adriloma21/control-suscripciones/wiki/Compilar-y-publicar).

---

El calendario es una adaptación de [Payment calendar de Curve UI](https://curveui.com/components/payment-calendar) (licencia MIT). Los logos pertenecen a sus marcas.
