# Suscripciones: plan de implementación

**Goal:** APK Android para seguir suscripciones con el calendario de Curve UI.
**Architecture:** React + Vite dentro de Capacitor. `src/lib` tiene la lógica pura con tests; `src/screens`, la interfaz.
**Tech Stack:** React, TypeScript, Vite, Vitest, Capacitor 9, local-notifications, preferences, app, simple-icons.
**Spec:** ../specs/2026-12-23-suscripciones-design.md

## Global Constraints
Español, EUR, céntimos enteros, días como "AAAA-MM-DD" sin zona horaria, sin llamadas de red.

## Review Focus
- Día 31 en meses cortos: último día, y vuelve al 31 después.
- Subida de precio: los cobros pasados conservan el importe antiguo.
- Pausar y reanudar: sin cobros en medio, misma cadencia después.
- Importe con coma ("12,99") y entradas inválidas.
- Datos guardados corruptos: la app abre y no los sobrescribe sin copia.

## Tareas
1. `lib/subs.ts`: `Sub`, `chargesIn(sub, from, to, today)`, `nextCharge`, `editSub`, `setState`, `markCharge`, `monthlyCents`, `parseAmount`. Test: `subs.test.ts`.
2. `lib/reminders.ts`: `planReminders(subs, now)`, como mucho 200 avisos en 400 días. Test: `reminders.test.ts`.
3. `lib/store.ts`: carga y guardado con validación. Test: `store.test.ts`.
4. Calendario adaptado: recibe cobros calculados por `lib/subs`, textos en español, filas pulsables.
5. Pantallas: calendario, suscripciones, formulario, detalle de cobro, ajustes.
6. Android: icono, arranque, permisos, avisos, botón atrás, APK firmado.
7. Verificación en navegador y en emulador.
