/** Cuánto se puede estar fuera sin que vuelva a pedir la huella. */
export const GRACE = 60_000;
/** Abierta, cerrada, o la hora a la que se salió de la app. */
export type Gate = "open" | "locked" | number;
export const leave = (g: Gate, now: number): Gate => (g === "open" ? now : g);
export const enter = (g: Gate, now: number): Gate => (typeof g !== "number" ? g : now >= g && now - g < GRACE ? "open" : "locked");
/** Sin PIN ni huella en el móvil no hay con qué cerrar: mejor abrir que dejar fuera a su dueño. */
export const opens = (a: { ok: boolean; secure: boolean }) => a.ok || !a.secure;
