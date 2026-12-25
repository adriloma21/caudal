<div align="center">

<img src="docs/capturas/logo.png" width="96" alt="">

# Caudal

**Tus suscripciones y tu patrimonio, en el móvil y en el ordenador.**

Android · Windows · navegador

[**Descargar**](https://github.com/adriloma21/control-suscripciones/releases/latest) · [**Wiki**](https://github.com/adriloma21/control-suscripciones/wiki) · [Novedades](CHANGELOG.md)

<img src="docs/capturas/mes.png" width="240" alt="Calendario de diciembre con los cobros de cada día"> <img src="docs/capturas/cuotas.png" width="240" alt="Lo que se paga al mes, con un mapa del gasto"> <img src="docs/capturas/patrimonio.png" width="240" alt="Patrimonio total y la evolución de las inversiones">

<sub>Capturas con datos inventados.</sub>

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

> [!WARNING]
> No desinstales la app del móvil para actualizarla: al desinstalarla **se borran sus datos**.

## Más en la wiki

[Instalar y actualizar](https://github.com/adriloma21/control-suscripciones/wiki/Instalar-y-actualizar) ·
[Suscripciones](https://github.com/adriloma21/control-suscripciones/wiki/Suscripciones) ·
[Patrimonio](https://github.com/adriloma21/control-suscripciones/wiki/Patrimonio) ·
[Copia en Google Drive](https://github.com/adriloma21/control-suscripciones/wiki/Copia-en-Google-Drive) ·
[Privacidad](https://github.com/adriloma21/control-suscripciones/wiki/Privacidad-y-seguridad) ·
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
