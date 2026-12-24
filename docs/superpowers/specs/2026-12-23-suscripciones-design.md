# Suscripciones: diseño (aprobado en el chat el 2026-12-23)

**Para qué:** tener al día todas las suscripciones, de plataformas o del gimnasio: qué se cobra, cuándo y cuánto suma.

**Incluye**
- Calendario Curve UI (MIT) como inicio, en español y euros. Tocar un día muestra sus cobros.
- Lista de suscripciones, gasto mensual y anual, reparto por categoría.
- Alta y edición: servicio conocido con logo, o propio con icono y color. Precio, frecuencia y fecha.
- Frecuencias: semanal, mensual, trimestral, semestral y anual.
- Aviso antes de cada cobro: un día antes por defecto, configurable en cada suscripción.
- Un cobro pasado cuenta como pagado; se puede marcar como fallido. Pausar y cancelar conservan el historial.
- Papel cálido, modo claro y oscuro. Datos solo en el móvil, sin cuenta ni banco.

**No incluye:** conexión bancaria, sincronización, varias monedas, Google Play.

**Enfoques**
1. *React + Capacitor (elegido):* usa el componente real, con su gesto de pasar página.
2. *Kotlin/Compose:* más nativo, pero habría que imitar el componente.
3. *PWA:* sin APK, y con avisos locales poco fiables.

**Decisiones mías**
- Importes en céntimos. Cambiar precio, frecuencia o fecha solo afecta desde hoy; lo pasado no se reescribe.
- Avisos desde las 10:00, sin alarmas exactas: Android puede retrasarlos hasta una hora. Copia automática de Android desactivada, para que los datos no salgan del móvil.
