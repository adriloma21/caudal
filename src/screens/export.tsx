import { useState } from "react";
import { localToday } from "@/components/curve/payment-calendar/dates";
import { saveFile, shareFile } from "@/lib/device";
import { sheetsOf } from "@/lib/export";
import type { Sub } from "@/lib/subs";
import { TYPE_XLSX, workbook } from "@/lib/xlsx";

export function Export({ subs }: { subs: Sub[] }) {
  const [busy, setBusy] = useState(false), [done, setDone] = useState(""), [trouble, setTrouble] = useState("");
  const run = async (how: typeof saveFile) => {
    setBusy(true); setDone(""); setTrouble("");
    try {
      const today = localToday();
      if (await how({ name: `Suscripciones ${today}.xlsx`, type: TYPE_XLSX, bytes: workbook(sheetsOf(subs, today)) })) setDone("Archivo guardado.");
    } catch { setTrouble("No se ha podido crear el archivo. Prueba en otra carpeta."); }
    setBusy(false);
  };
  return (
    <section>
      <h2>Exportar a Excel</h2>
      <p>{subs.length ? "Un archivo con tus suscripciones y todos los pagos hasta hoy. Incluye tus cuentas y notas: tenlo en cuenta si lo compartes." : "Cuando tengas alguna suscripción podrás llevártela a un archivo de Excel."}</p>
      {trouble && <p className="error" role="alert">{trouble}</p>}
      {done && <p className="soft" role="status">{done}</p>}
      {subs.length > 0 && <div className="chips"><button type="button" className="small" disabled={busy} onClick={() => void run(saveFile)}>Guardar archivo</button><button type="button" className="small" disabled={busy} onClick={() => void run(shareFile)}>Compartir</button></div>}
    </section>
  );
}
