import { useLayoutEffect, useRef } from "react";
import { LockKeyhole } from "lucide-react";

/** Tapa toda la app, también las hojas abiertas. `idle`: se acaba de salir y aún no hay que pedir nada. */
export function Lock({ idle, onUnlock }: { idle: boolean; onUnlock: () => void }) {
  const ref = useRef<HTMLDialogElement>(null);
  useLayoutEffect(() => { ref.current?.showModal(); }, []);
  return (
    <dialog ref={ref} className="lock" aria-label="App bloqueada" onCancel={(e) => e.preventDefault()} onClose={() => ref.current?.showModal()}>
      {!idle && <><LockKeyhole aria-hidden="true" /><h1>Suscripciones</h1><p className="soft">La app está bloqueada</p><button type="button" className="main" onClick={onUnlock}>Desbloquear</button></>}
    </dialog>
  );
}
