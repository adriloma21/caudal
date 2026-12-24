import type { Allowed } from "@/lib/device";
import type { Theme } from "@/lib/store";
import type { Cloud } from "@/lib/use-cloud";
import { Backup } from "./backup";

const THEMES: [Theme, string][] = [["auto", "Automático"], ["light", "Claro"], ["dark", "Oscuro"]];
export function Settings({ theme, onTheme, allowed, onAsk, cloud, count }: { theme: Theme; onTheme: (t: Theme) => void; allowed: Allowed; onAsk: () => void; cloud: Cloud; count: number }) {
  return (
    <>
      <h1>Ajustes</h1>
      <section><h2>Aspecto</h2><div className="chips">{THEMES.map(([k, t]) => <label key={k} className="chip"><input type="radio" name="theme" checked={theme === k} onChange={() => onTheme(k)} />{t}</label>)}</div></section>
      <section><h2>Avisos</h2>
        {allowed === "yes" ? <p>Activados. Llegan entre las 10:00 y las 11:00, con la antelación que elijas en cada suscripción.</p>
          : allowed === "no" ? <p>Android los tiene bloqueados. Actívalos en Ajustes del móvil, Aplicaciones, Suscripciones, Notificaciones.</p>
          : <><p>Recibe un aviso antes de cada cobro.</p><button type="button" className="small" onClick={onAsk}>Activar avisos</button></>}
      </section>
      <Backup cloud={cloud} count={count} />
      <p className="note credit">Calendario adaptado de Curve UI (licencia MIT). Los logos pertenecen a sus marcas.</p>
    </>
  );
}
