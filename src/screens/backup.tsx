import type { Reason } from "@/lib/cloud";
import type { Cloud } from "@/lib/use-cloud";

export const PROBLEMS: Record<Reason, string> = {
  signin: "Google pide que vuelvas a conectar tu cuenta.",
  setup: "Google todavía no reconoce esta app. Revisa el paquete, la huella SHA-1 y que la API de Drive esté activada en Google Cloud.",
  noservices: "Este móvil no tiene los servicios de Google, o están desactualizados.",
  cancelled: "No se ha conectado la cuenta.",
  offline: "No hay conexión con Google. Se volverá a intentar solo.",
  unreadable: "La copia de Drive no se puede leer, así que no se ha tocado. Puede que sea de una versión más nueva de la app.",
  refused: "Google ha rechazado el acceso a Drive. Vuelve a conectar y acepta el permiso.",
  other: "Google ha dado un error inesperado. Inténtalo de nuevo más tarde.",
};
export const when = (iso: string) => new Date(iso).toLocaleString("es-ES", { day: "numeric", month: "long", hour: "2-digit", minute: "2-digit" });
export const many = (n: number) => (n === 1 ? "1 suscripción" : `${n} suscripciones`);

export function Backup({ cloud, count, onVersions }: { cloud: Cloud; count: number; onVersions: () => void }) {
  const { link, busy, problem, clash } = cloud;
  return (
    <section>
      <h2>Copia en Google Drive</h2>
      {!link && <p>Ahora tus datos están solo en este móvil. Conecta tu cuenta para guardar una copia en tu Drive y recuperarla en otro teléfono. La app no puede ver tus demás archivos.</p>}
      {link && !clash && <p role="status">{link.email}<br /><small>{busy ? "Copiando…" : link.savedAt ? `Última copia: ${when(link.savedAt)}` : "Todavía sin copia"}</small></p>}
      {problem && <p className="error" role="alert">{PROBLEMS[problem]}</p>}
      {clash ? (
        <div className="clash">
          <p>La copia de Drive y este móvil tienen datos distintos. Elige cuál conservar. La otra quedará en las versiones anteriores.</p>
          <button type="button" disabled={busy} onClick={() => cloud.keep("drive")}><b>La de Drive</b><small>{many(clash.subs.length)}, guardada el {when(clash.savedAt)}</small></button>
          <button type="button" disabled={busy} onClick={() => cloud.keep("phone")}><b>La de este móvil</b><small>{many(count)}</small></button>
        </div>
      ) : (
        <div className="chips">
          {!link || problem === "signin" || problem === "refused" ? <button type="button" className="small" disabled={busy} onClick={cloud.connect}>{busy ? "Conectando…" : link ? "Volver a conectar" : "Conectar con Google"}</button>
            : <button type="button" className="small" disabled={busy} onClick={cloud.sync}>Copiar ahora</button>}
          {link && <button type="button" className="small" onClick={onVersions}>Versiones anteriores</button>}
        </div>
      )}
      {link && <button type="button" className="unlink" disabled={busy} onClick={cloud.disconnect}>Desconectar y conservar la copia en Drive</button>}
    </section>
  );
}
