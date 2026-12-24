import { useEffect, useRef, type ReactNode } from "react";
import { X } from "lucide-react";

/** Hoja que sube desde abajo. `closing` la baja, y al terminar llama a `onGone`. */
export function Sheet({ title, closing, onClose, onGone, children }: { title: string; closing: boolean; onClose: () => void; onGone: () => void; children: ReactNode }) {
  const ref = useRef<HTMLDialogElement>(null), gone = useRef(onGone);
  gone.current = onGone;
  useEffect(() => { ref.current?.showModal(); }, []);
  useEffect(() => { if (!closing) return; const t = setTimeout(() => gone.current(), 200); return () => clearTimeout(t); }, [closing]);
  return (
    <dialog ref={ref} className="sheet" data-closing={closing || undefined} aria-label={title} onCancel={(e) => { e.preventDefault(); onClose(); }} onClick={(e) => { if (e.target === e.currentTarget) onClose(); }}>
      <div className="sheet-body">
        <header className="sheet-head"><h2>{title}</h2><button type="button" className="round" aria-label="Cerrar" onClick={onClose}><X /></button></header>
        {children}
      </div>
    </dialog>
  );
}
