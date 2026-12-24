# control-suscripciones

App Android para llevar al día las suscripciones: plataformas, gimnasio, seguros...

- Instalación, copia en Google Drive y cómo cambiar la app: [LEEME.md](LEEME.md).
- Qué cambió en cada versión: [CHANGELOG.md](CHANGELOG.md). Los APK están en [Releases](https://github.com/adriloma21/control-suscripciones/releases).
- La clave de firma no está en el repositorio. Hay que ponerla en `android/signing/` para generar el APK.

## Ramas y versiones

Cada función se hace en su rama (`feature/...` o `fix/...`). Cuando se genera su APK, se fusiona en `main` y se etiqueta con la versión.

La 2.0, pasada a Jetpack Compose, se prepara en la rama `compose`. Cada etapa tiene su alpha (`v2.0-alpha.N`), marcada como «Pre-release»: [compose/ALPHAS.md](compose/ALPHAS.md).
