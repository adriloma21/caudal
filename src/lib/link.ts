/** Una dirección web escrita a mano, con https si no lo lleva. null si no es una web: así nunca se abre otra cosa. */
export function parseLink(text: string): string | null {
  const t = text.trim();
  if (!t || /\s/.test(t)) return null;
  try {
    const url = new URL(/^[a-z][a-z\d+.-]*:(?!\d)/i.test(t) ? t : `https://${t}`);
    return /^https?:$/.test(url.protocol) && /^[^.]+(\.[^.]+)+$/.test(url.hostname) && !url.username && !url.password ? url.href : null;
  } catch { return null; }
}
export const searchLink = (name: string) => `https://www.google.com/search?q=${encodeURIComponent(`cómo cancelar la suscripción a ${name}`)}`;
