import { useState } from "react";
import { askLock, type Allowed } from "@/lib/device";
import type { Theme } from "@/lib/store";
import type { Cloud } from "@/lib/use-cloud";
import type { Sub } from "@/lib/subs";
import { Backup } from "./backup";
import { NOTES } from "@/lib/notes";
import { Export } from "./export";

const THEMES: [Theme, string][] = [["auto", "Automático"], ["light", "Claro"], ["dark", "Oscuro"]];
export function Settings({ theme, onTheme, time, onTime, allowed, onAsk, lock, onLock, cloud, subs, onVersions, onNotes }: { theme: Theme; onTheme: (t: Theme) => void; time: string; onTime: (t: string) => void; allowed: Allowed; onAsk: () => void; lock: boolean; onLock: (on: boolean) => void; cloud: Cloud; subs: Sub[]; onVersions: () => void; onNotes: () => void }) {
  const [trouble, setTrouble] = useState("");
  // se comprueba antes de activarlo, para no cerrar con una llave que no funciona
  const turnOn = () => { setTrouble(""); askLock("Activar el bloqueo").then((a) => (a.ok ? onLock(true) : setTrouble(a.secure ? "No se ha activado, porque no se ha confirmado." : "Tu móvil no tiene huella, PIN ni patrón. Ponlo primero en los ajustes del móvil.")), () => setTrouble("No se ha podido activar.")); };
  return (
    <>
      <h1>Ajustes</h1>
      <section><h2>Aspecto</h2><div className="chips">{THEMES.map(([k, t]) => <label key={k} className="chip"><input type="radio" name="theme" checked={theme === k} onChange={() => onTheme(k)} />{t}</label>)}</div></section>
      <section><h2>Avisos</h2>
        {allowed === "yes" ? <><label className="field"><span>Hora</span><input type="time" value={time} onChange={(e) => e.target.value && onTime(e.target.value)} /></label>
            <p>Android puede retrasarlos hasta una hora para ahorrar batería. Los días de antelación se eligen en cada suscripción.</p></>
          : allowed === "no" ? <p>Android los tiene bloqueados. Actívalos en Ajustes del móvil, Aplicaciones, Suscripciones, Notificaciones.</p>
          : <><p>Recibe un aviso antes de cada cobro.</p><button type="button" className="small" onClick={onAsk}>Activar avisos</button></>}
      </section>
      <section><h2>Bloqueo</h2>
        <div className="chips"><label className="chip"><input type="radio" name="lock" checked={!lock} onChange={() => { setTrouble(""); onLock(false); }} />Sin bloqueo</label><label className="chip"><input type="radio" name="lock" checked={lock} onChange={turnOn} />Huella, cara o PIN</label></div>
        {trouble && <p className="error" role="alert">{trouble}</p>}
        <p>{lock ? "Se pide al abrir la app y al volver tras más de un minuto. Los avisos y el widget se siguen viendo fuera de la app." : "Usa el mismo bloqueo que tu móvil para que nadie más abra la app."}</p>
      </section>
      <Backup cloud={cloud} count={subs.length} onVersions={onVersions} />
      <Export subs={subs} />
      <section><h2>Notas de versión</h2><p>Tienes la versión {NOTES[0]!.version}.</p><button type="button" className="small" onClick={onNotes}>Ver qué ha cambiado</button></section>
      <p className="note credit">Calendario adaptado de Curve UI (licencia MIT). Los logos pertenecen a sus marcas.</p>
    </>
  );
}
