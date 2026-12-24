import fibre from "@/assets/fibre.png";
import { picture } from "./picture";

/**
 * Bends a page like paper. A picture of the page is taken once, and every frame draws it on one canvas in thin strips that
 * follow a curl. (The original bends copies of the page itself, which made phones repaint dozens of layers per frame.)
 */
const STRIPS = 36;
/** Sharper than this is not seen while the paper moves, and costs a phone a lot. */
const SHARP = 2.5;
const PERSPECTIVE = 1900;
const grain = new Image();
grain.src = fibre;
void grain.decode?.().catch(() => {});
/** The most the curl may lean, in radians. */
const LEAN = 0.34;
/** How far the paper rolls before it runs straight again: a little short of folding flat. */
const ROLL = 2.7;

export interface Sheet {
  /** p: how much paper is off the pad, in px from the lowest corner. lean: radians, negative lifts the right corner. tear: 0 to 1, leaving the pad. */
  draw(p: number, lean: number, tear: number): void;
  dispose(): void;
}

const clamp = (v: number, a: number, b: number) => Math.min(b, Math.max(a, v));
const radius = (p: number) => 20 + p * 0.12;
/** Where paper that lay at distance s from the corner is now: along the pad, and above it. */
function place(s: number, p: number): [number, number] {
  const a = p - s, r = radius(p);
  if (a <= 0) return [s, 0];
  if (a < r * ROLL) return [p - r * Math.sin(a / r), r * (1 - Math.cos(a / r))];
  const rest = a - r * ROLL;
  return [p - r * Math.sin(ROLL) - rest * Math.cos(ROLL), r * (1 - Math.cos(ROLL)) + rest * Math.sin(ROLL)];
}

/** How much paper has to be off the pad for its corner to be under the pointer. */
export function pull(dx: number, dy: number, height: number) {
  const lean = clamp(Math.atan2(dx, Math.max(1, -dy)), -LEAN, -0.05), away = Math.max(0, dx * Math.sin(lean) - dy * Math.cos(lean));
  const far = away * 1.07 + Math.min(16, away * 0.3); // the rounded corner and the perspective hold it back by this much
  let low = 0, high = height;
  for (let i = 0; i < 18; i++) { const mid = (low + high) / 2; if (place(0, mid)[0] < far) low = mid; else high = mid; }
  return { p: far ? low : 0, lean };
}

/** An exact, lifeless copy of the page. */
export function copyPage(page: HTMLElement) {
  const copy = page.cloneNode(true) as HTMLElement;
  copy.inert = true;
  copy.setAttribute("aria-hidden", "true");
  for (const el of [copy, ...copy.querySelectorAll("[id]")]) el.removeAttribute("id");
  return copy;
}


const sharpness = () => Math.min(devicePixelRatio || 1, SHARP);
/** A picture taken ahead of time, and what it depends on besides the page itself. */
export interface Photo { image: HTMLCanvasElement; look: string }
const lookOf = (page: HTMLElement) => [page.offsetWidth, page.offsetHeight, sharpness(), document.documentElement.dataset.theme].join();
export const takePhoto = (page: HTMLElement): Photo => ({ image: picture(page, sharpness(), grain), look: lookOf(page) });

/** stage sits exactly over the page. */
export function mountSheet(stage: HTMLElement, page: HTMLElement, ready: Photo | null): Sheet {
  const css = getComputedStyle(page), prop = (n: string) => css.getPropertyValue(n).trim();
  const deep = Number(prop("--shade-strength")) || 1, shine = Number(prop("--shine-strength")) || 1, shade = prop("--shade").replace(/\)$/, ""), reverse = prop("--paper-back");
  const dim = (a: number) => `${shade} / ${Math.min(0.92, a * deep).toFixed(3)})`;
  const w = page.offsetWidth, h = page.offsetHeight, corner = parseFloat(css.borderBottomLeftRadius) || 0, scale = sharpness();
  const photo = (ready?.look === lookOf(page) ? ready : takePhoto(page)).image, shape = new Path2D();
  shape.roundRect(-w / 2, -h / 2, w, h, [0, 0, corner, corner]);
  // room for the paper to rise and lean outside the page
  const left = Math.round(w * 0.2), above = Math.round(h * 0.75), wide = w + left * 2, high = h * 1.05 + above;
  const canvas = document.createElement("canvas"), g = canvas.getContext("2d")!;
  canvas.width = Math.ceil(wide * scale); canvas.height = Math.ceil(high * scale);
  canvas.style.cssText = `position:absolute;left:${-left}px;top:${-above}px;width:${wide}px;height:${high}px;will-change:opacity;`;
  stage.append(canvas);
  const size = Math.hypot(w, h) + 4, tall = size / STRIPS;

  const light = (roll: number, front: boolean) => {
    const lit = (front ? 1 : -1) * (0.55 * Math.sin(roll) + 0.84 * Math.cos(roll));
    return front ? 0.84 - lit : 0.61 - lit; // over 0 is shade, under 0 is a highlight
  };
  const ink = (v: number) => (v > 0 ? dim(clamp(v * 0.4, 0, 0.52)) : `rgb(255 255 255 / ${(clamp(-v * 0.8, 0, 0.5) * shine).toFixed(3)})`);
  const ramp = (y0: number, y1: number, stops: [number, string][]) => { const l = g.createLinearGradient(0, y0, 0, y1); for (const [at, c] of stops) l.addColorStop(clamp(at, 0, 1), c); return l; };

  return {
    draw(p, lean, tear) {
      // from here on, y runs down the paper from its middle, along the lean
      const low = (w / 2) * Math.abs(Math.sin(lean)) + (h / 2) * Math.cos(lean), r = radius(p), rise = tear * tear, c = Math.cos(lean), n = Math.sin(lean);
      canvas.style.opacity = String(1 - clamp((tear - 0.35) / 0.6, 0, 1));
      g.setTransform(1, 0, 0, 1, 0, 0);
      g.clearRect(0, 0, canvas.width, canvas.height);
      g.scale(scale, scale);
      g.translate(left + w / 2, above + h / 2);
      const paper = new Path2D();
      paper.addPath(shape, new DOMMatrix([c, -n, n, c, 0, 0])); // the page as the leaning strips see it

      const dark = 0.34 * Math.min(1, p / 70) * (1 - tear);
      if (dark > 0.002) {
        const y = low - p, end = y + r * 3.2, begin = y - r, at = (v: number) => (v - begin) / (end - begin);
        g.save(); g.rotate(lean);
        g.fillStyle = ramp(begin, end, [[0, dim(0)], [at(y), dim(dark)], [at(y + r), dim(dark * 0.35)], [1, dim(0)]]);
        g.fill(paper); g.restore();
      }

      g.translate(0, -rise * h * 0.5);
      g.rotate(lean);
      const ox = (-0.2 + rise * 0.5) * h * n, oy = (-0.2 + rise * 0.5) * h * c; // where the eye is, on the leaning paper
      const near = (() => { const over = p - Math.min(0, p - place(0, p)[0]); return (at: number) => (p > 1 && at > p ? 0.42 * Math.min(1, p / 80) * Math.exp(-Math.max(0, at - over) / (r * 0.7)) : 0); })();
      /** Draws the paper between two heights where it now belongs. */
      const strip = (y0: number, y1: number, to0: number, to1: number, k: number, front: boolean, tint: CanvasGradient | null) => {
        const span = to1 - to0;
        if (Math.abs(span) < 0.02) return;
        const stretch = span / (y1 - y0), over = 0.6 / Math.abs(stretch);
        g.save();
        g.translate(ox * (1 - k), to0); g.scale(k, stretch); g.translate(0, -y0);
        g.beginPath(); g.rect(-size, y0, size * 2, y1 - y0 + Math.min(over, tall)); g.clip();
        if (front) { g.save(); g.rotate(-lean); g.drawImage(photo, -w / 2, -h / 2, w, h); g.restore(); }
        else { g.fillStyle = reverse; g.fill(paper); }
        if (tint) { g.fillStyle = tint; g.fill(paper); }
        g.restore();
      };

      const tilt = PERSPECTIVE / (PERSPECTIVE - rise * 60), edge = low - p;
      if (edge > -low) {
        const reach = Math.min(r * 7, edge + low);
        strip(-size / 2, edge, oy + (-size / 2 - oy) * tilt, oy + (edge - oy) * tilt, tilt, true,
          p > 1 ? ramp(edge - reach, edge, Array.from({ length: 12 }, (_, i) => [i / 11, dim(near(p + (1 - i / 11) * reach) * 0.4)])) : null);
      }
      // the lifted part, from the fold to the corner: what comes later lies on top
      const count = Math.ceil(Math.min(p, low * 2) / tall), first = Math.max(edge, -low), step = (low - first) / count;
      for (let i = 0; i < count; i++) {
        const y0 = first + i * step, y1 = y0 + step, s0 = low - y0, s1 = low - y1, [a0, z0] = place(s0, p), [a1, z1] = place(s1, p);
        const k0 = PERSPECTIVE / (PERSPECTIVE - z0 - rise * 60), k1 = PERSPECTIVE / (PERSPECTIVE - z1 - rise * 60);
        const to0 = oy + (low - a0 - oy) * k0, to1 = oy + (low - a1 - oy) * k1, front = to1 > to0;
        const roll0 = clamp((p - s0) / r, 0, ROLL), roll1 = clamp((p - s1) / r, 0, ROLL);
        strip(y0, y1, to0, to1, (k0 + k1) / 2, front, p > 0.5 ? ramp(y0, y1, [[0, ink(light(roll0, front))], [1, ink(light(roll1, front))]]) : null);
      }
    },
    dispose() { canvas.remove(); },
  };
}
