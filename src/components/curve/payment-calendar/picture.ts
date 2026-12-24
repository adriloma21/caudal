/**
 * A picture of the page, painted once from what is on screen: its boxes, words and icons. It only knows the few kinds of
 * element a page has. Bending one picture is far cheaper for a phone than bending copies of the page.
 */
const px = (v: string) => parseFloat(v) || 0;
const clear = (c: string) => c === "transparent" || c === "none" || /^rgba\(.*, 0\)$|\/ 0\)$/.test(c);

function corners(cs: CSSStyleDeclaration, w: number, h: number) {
  const one = (v: string) => Math.min(v.endsWith("%") ? (px(v) / 100) * w : px(v), w / 2, h / 2);
  return [cs.borderTopLeftRadius, cs.borderTopRightRadius, cs.borderBottomRightRadius, cs.borderBottomLeftRadius].map(one);
}
function outline(el: Element) {
  const n = (a: string) => px(el.getAttribute(a) ?? ""), p = new Path2D();
  switch (el.localName) {
    case "path": return new Path2D(el.getAttribute("d") ?? "");
    case "circle": p.arc(n("cx"), n("cy"), n("r"), 0, 7); return p;
    case "ellipse": p.ellipse(n("cx"), n("cy"), n("rx"), n("ry"), 0, 0, 7); return p;
    case "rect": p.roundRect(n("x"), n("y"), n("width"), n("height"), n("rx") || n("ry")); return p;
    case "line": p.moveTo(n("x1"), n("y1")); p.lineTo(n("x2"), n("y2")); return p;
    case "polyline": case "polygon": return new Path2D(`M${el.getAttribute("points")}${el.localName === "polygon" ? "Z" : ""}`);
  }
  return null;
}
function drawIcon(g: CanvasRenderingContext2D, svg: SVGSVGElement, w: number, h: number) {
  const box = svg.viewBox.baseVal;
  g.save();
  if (box?.width) { const k = Math.min(w / box.width, h / box.height); g.translate((w - box.width * k) / 2, (h - box.height * k) / 2); g.scale(k, k); }
  for (const el of svg.children) {
    const cs = getComputedStyle(el), at = (a: string) => px(el.getAttribute(a) ?? "");
    g.save();
    if (el instanceof SVGSVGElement) { g.translate(at("x"), at("y")); drawIcon(g, el, at("width"), at("height")); }
    else if (el instanceof SVGImageElement) { try { g.drawImage(el, 0, 0, at("width"), at("height")); } catch { /* not loaded yet: the tile keeps its colour */ } }
    else if (el instanceof SVGTextElement) { g.font = `${cs.fontWeight} ${cs.fontSize} ${cs.fontFamily}`; g.fillStyle = cs.fill; g.textAlign = "center"; g.textBaseline = "middle"; g.fillText(el.textContent ?? "", at("x"), at("y")); }
    else {
      const path = outline(el), m = (el as SVGGraphicsElement).transform?.baseVal.consolidate()?.matrix;
      if (path) {
        if (m) g.transform(m.a, m.b, m.c, m.d, m.e, m.f);
        if (!clear(cs.fill)) { g.fillStyle = cs.fill; g.fill(path); }
        if (!clear(cs.stroke)) { g.strokeStyle = cs.stroke; g.lineWidth = px(cs.strokeWidth); g.lineCap = cs.strokeLinecap as CanvasLineCap; g.lineJoin = cs.strokeLinejoin as CanvasLineJoin; g.stroke(path); }
      }
    }
    g.restore();
  }
  g.restore();
}

/** One square icon on its own, with the rounded corners it has in the app. */
export function iconPicture(svg: SVGSVGElement, size: number) {
  const c = document.createElement("canvas"), g = c.getContext("2d")!;
  c.width = c.height = size;
  g.beginPath(); g.roundRect(0, 0, size, size, size * .27); g.clip();
  g.fillStyle = getComputedStyle(svg).backgroundColor; g.fillRect(0, 0, size, size);
  drawIcon(g, svg, size, size);
  // half of the stroke falls outside the clip; it keeps white and black tiles apart from the ground
  g.beginPath(); g.roundRect(0, 0, size, size, size * .27); g.strokeStyle = "rgb(128 128 128 / .4)"; g.lineWidth = size / 24; g.stroke();
  return c;
}

export function picture(page: HTMLElement, scale: number, fibre: HTMLImageElement) {
  const c = document.createElement("canvas"), g = c.getContext("2d")!, from = page.getBoundingClientRect(), zoom = from.width / page.offsetWidth || 1;
  c.width = Math.ceil(page.offsetWidth * scale); c.height = Math.ceil(page.offsetHeight * scale);
  g.scale(scale, scale);
  const range = document.createRange();
  const fill = (cs: CSSStyleDeclaration, x: number, y: number, w: number, h: number) => { g.beginPath(); g.roundRect(x, y, w, h, corners(cs, w, h)); g.fillStyle = cs.backgroundColor; g.fill(); };
  const words = (node: Text, cs: CSSStyleDeclaration) => {
    const text = node.data;
    if (!text.trim()) return;
    g.font = `${cs.fontWeight} ${cs.fontSize} ${cs.fontFamily}`;
    g.letterSpacing = cs.letterSpacing === "normal" ? "0px" : cs.letterSpacing;
    g.fillStyle = cs.color; g.textBaseline = "alphabetic";
    // a canvas has no tabular figures, so those are set one by one, each where the page has it
    const each = cs.fontVariantNumeric.includes("tabular");
    g.textAlign = each ? "center" : "left";
    for (let i = 0; i < (each ? text.length : 1); i++) {
      range.setStart(node, i); range.setEnd(node, each ? i + 1 : text.length);
      const r = range.getBoundingClientRect(), part = each ? text[i]! : text, m = g.measureText(part);
      const high = m.fontBoundingBoxAscent + m.fontBoundingBoxDescent;
      g.fillText(part, ((each ? r.left + r.width / 2 : r.left) - from.left) / zoom, (r.top + r.height / 2 - from.top) / zoom - high / 2 + m.fontBoundingBoxAscent);
    }
  };
  const walk = (el: HTMLElement | SVGSVGElement, turned: number) => {
    const cs = getComputedStyle(el), r = el.getBoundingClientRect();
    if (cs.display === "none" || cs.visibility === "hidden") return;
    // measured from the middle, which stays put when a sticker is tilted
    const svg = el instanceof SVGSVGElement, w = svg ? px(cs.width) : el.offsetWidth, h = svg ? px(cs.height) : el.offsetHeight;
    const turn = turned + (cs.rotate === "none" ? 0 : (px(cs.rotate) * Math.PI) / 180), x = -w / 2, y = -h / 2;
    g.save();
    g.translate(((r.left + r.right) / 2 - from.left) / zoom, ((r.top + r.bottom) / 2 - from.top) / zoom);
    g.rotate(turn);
    if (el !== page && cs.boxShadow !== "none" && !turned) {
      g.save(); g.shadowColor = "rgb(0 0 0 / .22)"; g.shadowBlur = 5 * scale; g.shadowOffsetY = 2 * scale;
      g.beginPath(); g.roundRect(x + .5, y + .5, w - 1, h - 1, corners(cs, w, h)); g.fillStyle = clear(cs.backgroundColor) ? "#888" : cs.backgroundColor; g.fill(); g.restore();
    }
    if (!svg && !clear(cs.backgroundColor)) fill(cs, x, y, w, h);
    if (el === page) { const p = g.createPattern(fibre, "repeat"); if (p && fibre.naturalWidth) { p.setTransform(new DOMMatrix().scale(220 / fibre.naturalWidth)); g.beginPath(); g.roundRect(x, y, w, h, corners(cs, w, h)); g.translate(x, y); g.fillStyle = p; g.fill(); } }
    if (el.hasAttribute("data-on")) { const b = getComputedStyle(el, "::before"); fill(b, x + px(b.left), y + px(b.top), px(b.width), px(b.height)); }
    if (svg) { if (!clear(cs.backgroundColor)) { g.beginPath(); g.roundRect(x, y, w, h, corners(getComputedStyle(el.parentElement!), w, h)); g.fillStyle = cs.backgroundColor; g.fill(); g.clip(); } g.translate(x, y); drawIcon(g, el, w, h); }
    g.restore();
    if (svg) return;
    for (const node of el.childNodes) {
      if (node instanceof Text) words(node, cs);
      else if (node instanceof HTMLElement || node instanceof SVGSVGElement) walk(node, turn);
    }
  };
  walk(page, 0);
  return c;
}
