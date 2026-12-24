import { createRoot } from "react-dom/client";
import { flushSync } from "react-dom";
import { iconPicture } from "@/components/curve/payment-calendar/picture";
import { Tile } from "@/ui/tile";
import type { Sub } from "./subs";

const SIZE = 96, done = new Map<string, string>();
const keyOf = (s: Sub) => JSON.stringify([s.look, s.name.trim()[0]]);
/** El mosaico de cada suscripción como PNG en base64, que es lo que puede enseñar un widget. */
export async function iconsOf(subs: Sub[]): Promise<Record<string, string>> {
  const fresh = subs.filter((s) => !done.has(keyOf(s)));
  if (fresh.length) {
    await document.fonts.ready;
    const host = document.createElement("div"), root = createRoot(host);
    host.style.cssText = "position:fixed;left:-999px;top:0;width:48px;visibility:hidden";
    host.setAttribute("aria-hidden", "true");
    document.body.append(host);
    try {
      flushSync(() => root.render(fresh.map((s) => <Tile key={s.id} look={s.look} name={s.name} />)));
      await Promise.all([...host.querySelectorAll("image")].map((i) => new Promise<void>((ok) => { i.addEventListener("load", () => ok()); i.addEventListener("error", () => ok()); setTimeout(ok, 2000); })));
      [...host.children].forEach((svg, i) => done.set(keyOf(fresh[i]!), iconPicture(svg as SVGSVGElement, SIZE).toDataURL("image/png").split(",")[1]!));
    } finally { root.unmount(); host.remove(); }
  }
  return Object.fromEntries(subs.map((s) => [s.id, done.get(keyOf(s))!]));
}
