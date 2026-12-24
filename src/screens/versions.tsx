import { useEffect, useState } from "react";
import { ChevronRight } from "lucide-react";
import { CloudError, compare, type Version } from "@/lib/cloud";
import type { Sub } from "@/lib/subs";
import type { Cloud } from "@/lib/use-cloud";
import { many, PROBLEMS, when } from "./backup";

const names = (list: Sub[]) => list.map((s) => s.name).join(", ");
export function Versions({ cloud, subs, onDone }: { cloud: Cloud; subs: Sub[]; onDone: () => void }) {
  const [list, setList] = useState<Version[] | null>(null), [chosen, setChosen] = useState<{ version: Version; subs: Sub[] } | null>(null), [opening, setOpening] = useState(""), [trouble, setTrouble] = useState("");
  const fail = (e: unknown) => setTrouble(e instanceof CloudError && e.reason === "unreadable" ? "Esta versión no se puede leer. Prueba con otra." : PROBLEMS[e instanceof CloudError ? e.reason : "other"]);
  const look = () => { setTrouble(""); cloud.versions().then(setList, fail); };
  useEffect(look, []);
  const open = (version: Version) => { setOpening(version.file); setTrouble(""); cloud.open(version).then((s) => setChosen({ version, subs: s }), fail).finally(() => setOpening("")); };
  const error = trouble && <p className="error" role="alert">{trouble}</p>;

  if (chosen) {
    const { back, gone, changed } = compare(subs, chosen.subs), same = !back.length && !gone.length && !changed.length;
    const go = async () => { setTrouble(""); if (await cloud.restore(chosen.subs)) onDone(); else setTrouble("No se ha podido recuperar. No se ha cambiado nada; inténtalo de nuevo."); };
    return (
      <>
        <p><b>{when(chosen.version.savedAt)}</b><br /><small className="soft">{many(chosen.subs.length)}</small></p>
        {same ? <p className="note">Es igual que lo que tienes ahora.</p> : <dl className="diff">
          {back.length > 0 && <div><dt>Volverán</dt><dd>{names(back)}</dd></div>}
          {gone.length > 0 && <div><dt>Desaparecerán</dt><dd>{names(gone)}</dd></div>}
          {changed.length > 0 && <div><dt>Volverán a como estaban</dt><dd>{names(changed)}</dd></div>}
        </dl>}
        {!same && <p className="note">Lo que tienes ahora se guarda también como versión anterior, por si te arrepientes.</p>}
        {error}
        {!same && <button type="button" className="main" disabled={cloud.busy} onClick={() => void go()}>{cloud.busy ? "Espera…" : "Volver a esta versión"}</button>}
        <button type="button" className="unlink" onClick={() => { setChosen(null); setTrouble(""); }}>Ver las demás versiones</button>
      </>
    );
  }
  return (
    <>
      {error}
      {!list ? trouble ? <button type="button" className="small" onClick={look}>Reintentar</button> : <p className="soft" role="status">Buscando versiones…</p>
        : !list.length ? <p className="empty">Todavía no hay ninguna. Se guardará una cada vez que cambies algo y se actualice la copia.</p>
        : <ul className="rows">{list.map((v) => <li key={v.file}><button type="button" className="row" disabled={!!opening} onClick={() => open(v)}><span className="grow"><b>{when(v.savedAt)}</b><small>{opening === v.file ? "Abriendo…" : many(v.count)}</small></span><ChevronRight aria-hidden="true" className="soft" /></button></li>)}</ul>}
    </>
  );
}
