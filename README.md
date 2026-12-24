# control-suscripciones

**Caudal**, una app Android para llevar al día las suscripciones y el patrimonio (fondos, ETF, acciones y criptos).

- Instalación, copia en Google Drive y cómo cambiar la app: [LEEME.md](LEEME.md).
- Qué cambió en cada versión: [CHANGELOG.md](CHANGELOG.md). Los APK están en [Releases](https://github.com/adriloma21/control-suscripciones/releases).
- La clave de firma no está en el repositorio. Hay que ponerla en `android/signing/` para generar el APK.

## Ramas y versiones

Cada función se hace en su rama (`feature/...` o `fix/...`). Cuando se genera su APK, se fusiona en `main` y se etiqueta con la versión.

Desde la 2.0 la app está hecha en Kotlin con Jetpack Compose, en [compose/](compose/LEEME.md). Se preparó por etapas en la rama `compose`, cada una con su alpha (`v2.0-alpha.N`): [compose/ALPHAS.md](compose/ALPHAS.md).

La 2.1 estrenó la interfaz de color, preparada en la rama `interfaz-color` con sus alphas (`v2.1-alpha.N`). La anterior, con aspecto de papel, se conserva en la rama `interfaz-papel`, que es la 2.0.

La 3.0 añadió Patrimonio y el nombre Caudal. Se hizo en `feature/patrimonio`, con una rama por pieza (`-cuentas`, `-boveda`, `-precios`, `-pantallas`) y la alpha `v3.0-alpha.1`.

Hasta la 1.16 era una app web con Capacitor (`src/` y `android/`). Ya no se publica: se conserva para comprobar que la nueva da los mismos resultados.
