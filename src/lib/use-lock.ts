import { useCallback, useEffect, useLayoutEffect, useRef, useState } from "react";
import { askLock, hideRecents, onActive, onResume } from "./device";
import { enter, leave, opens, type Gate } from "./lock";

/** `on` es el ajuste. Mientras `shut`, no debe verse nada. */
export function useLock(on: boolean) {
  const [gate, setGate] = useState<Gate>("locked"), asking = useRef(false), asked = useRef(0);
  const locked = on && gate === "locked", shut = on && gate !== "open", now = useRef(locked);
  now.current = locked;
  const unlock = useCallback(async () => {
    asking.current = true;
    const a = await askLock("Desbloquea Suscripciones").catch(() => ({ ok: false, secure: true }));
    asking.current = false;
    asked.current = Date.now();
    if (opens(a)) setGate("open");
  }, []);
  useEffect(() => onActive((active) => setGate((g) => (active ? enter : leave)(g, Date.now()))), []);
  useEffect(() => { if (locked && !asking.current) void unlock(); }, [locked, unlock]);
  // al volver se pregunta otra vez, salvo que la vuelta sea la de la propia pregunta al cancelarla
  useEffect(() => onResume(() => { if (now.current && !asking.current && Date.now() - asked.current > 1000) void unlock(); }), [unlock]);
  useEffect(() => hideRecents(on), [on]);
  useLayoutEffect(() => { document.documentElement.toggleAttribute("data-shut", shut); }, [shut]);
  return { locked, shut, unlock, open: () => setGate("open") };
}
