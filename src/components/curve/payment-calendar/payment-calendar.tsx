// Curve UI, Payment calendar (licencia MIT), https://curveui.com/components/payment-calendar
// Adaptado: los cobros llegan ya calculados desde lib/subs, los textos están en español y las filas se pueden pulsar.
import { useEffect, useLayoutEffect, useMemo, useRef, useState, type HTMLAttributes, type KeyboardEvent, type PointerEvent as ReactPointerEvent } from "react";
import { flushSync } from "react-dom";
import { Check, ChevronLeft, ChevronRight, TriangleAlert } from "lucide-react";
import { animate } from "motion/react";
import { SlotText } from "../slot-text/slot-text";
import { addDays, addMonths, localToday, sameDay, show, weeksOf } from "./dates";
import { copyPage, mountSheet, pull, takePhoto, type Photo, type Sheet } from "./peel";
import { money, type Charge, type Status } from "@/lib/subs";
import { Tile as Face } from "@/ui/tile";
import styles from "./payment-calendar.module.css";

export interface PaymentCalendarProps extends HTMLAttributes<HTMLDivElement> {
  /** Los cobros de un mes "2026-12", en orden. */
  charges: (month: string) => Charge[];
  /** "2026-12-17" */
  today: string;
  locale?: string;
  /** 0 is Sunday. */
  weekStartsOn?: 0 | 1 | 6;
  onOpen: (charge: Charge) => void;
}
const words: Record<Status, string> = { paid: "pagado", due: "pendiente", failed: "fallido", ends: "caduca" };
/** A steady, slightly careless angle for each sticker. */
const tilt = (id: string) => ([...id].reduce((n, c) => (n * 31 + c.charCodeAt(0)) % 997, 7) % 9) - 4;
const Tile = ({ charge, className }: { charge: Charge; className?: string }) => <span className={[styles.tile, className].filter(Boolean).join(" ")} aria-hidden="true"><Face look={charge.sub.look} name={charge.sub.name} /></span>;

export function PaymentCalendar({ charges, today, locale = "es-ES", weekStartsOn = 1, onOpen, className, ...rest }: PaymentCalendarProps) {
  const [month, setOwn] = useState(today.slice(0, 7));
  // the page on the pad can be a month ahead while the one above it is being peeled
  const [ahead, setAhead] = useState<string | null>(null);
  const shown = ahead ?? month;
  const [range, setRange] = useState<[string, string] | null>(null);
  const [cursor, setCursor] = useState(today);
  const [moving, setMoving] = useState(false);
  const page = useRef<HTMLDivElement>(null), stage = useRef<HTMLDivElement>(null), under = useRef<HTMLDivElement>(null);
  const sheet = useRef<Sheet | null>(null), run = useRef<{ stop: () => void; done: () => void } | null>(null);
  const hold = useRef<{ x: number; y: number; id: number; p: number; lean: number; moved: boolean; taken: boolean } | null>(null);
  const picking = useRef<string | null>(null);
  // the page's picture is taken while nothing happens, so a turn starts at once; any new render makes it stale
  const photo = useRef<Photo | null>(null);
  useLayoutEffect(() => {
    photo.current = null;
    if (moving || matchMedia("(prefers-reduced-motion: reduce)").matches) return;
    let gone = false;
    const t = setTimeout(() => void document.fonts.ready.then(() => {
      if (gone || sheet.current || !page.current || !stage.current) return;
      photo.current = takePhoto(page.current);
      if (warm) return;
      // the first bend of all also has to build the phone's drawing programs: do it once, unseen
      warm = true;
      const s = mountSheet(stage.current, page.current, photo.current);
      s.draw(page.current.offsetHeight * 0.6, -0.15, 0.94);
      requestAnimationFrame(() => requestAnimationFrame(() => s.dispose()));
    }), 350);
    return () => { gone = true; clearTimeout(t); };
  });

  const weeks = useMemo(() => weeksOf(shown, weekStartsOn), [shown, weekStartsOn]);
  const onPage = useMemo(() => charges(shown), [charges, shown]);
  const dues = useMemo(() => charges(month), [charges, month]);
  const [from, to] = range ? [...range].sort() as [string, string] : ["", ""];
  const focusable = cursor.slice(0, 7) === shown ? cursor : `${shown}-01`;
  const name = (m: string) => show(`${m}-01`, locale, { month: "long" }), title = (m: string) => name(m).replace(/^./, (c) => c.toUpperCase());

  const chosen = range ? dues.filter((d) => d.day >= from && d.day <= to) : null;
  const open = dues.filter((d) => d.status === "due" || d.status === "failed"), paid = dues.some((d) => d.status === "paid"), current = month === today.slice(0, 7);
  const list = chosen ?? (open.length ? dues.filter((d) => d.status !== "paid" && (d.status !== "ends" || d.day >= today)) : dues);
  const total = list.reduce((n, d) => n + d.cents, 0);
  const days = (a: string, b: string) => (a === b ? show(a, locale, { month: "long", day: "numeric" }) : `${show(a, locale, { month: "short", day: "numeric" })} al ${show(b, locale, { month: "short", day: "numeric" })}`);
  const caption = range ? days(from, to) : !open.length && paid ? `Pagado en ${name(month)}` : current ? "Queda por pagar este mes" : month < today.slice(0, 7) ? `Sin pagar en ${name(month)}` : `Por pagar en ${name(month)}`;

  const choose = setRange;
  const commit = (next: string) => {
    if (range) choose(null);
    setOwn(next);
  };
  const clear = () => { sheet.current?.dispose(); sheet.current = null; run.current = null; setMoving(false); };
  const settle = () => { if (run.current) { run.current.stop(); run.current.done(); } };
  const play = (ms: number, ease: [number, number, number, number], step: (q: number) => void, done: () => void) => {
    const a = animate(0, 1, { duration: ms / 1000, ease, onUpdate: step, onComplete: () => run.current?.done() });
    run.current = { stop: () => a.stop(), done };
  };
  /** Lifts the page off the pad, from wherever it is now, and lets it go. */
  const tearOff = (p: number, lean: number) => {
    const h = page.current!.offsetHeight, end = h * 1.12;
    play(p ? 560 : 620, p ? [0.3, 0.15, 0.3, 1] : [0.36, 0.1, 0.3, 1], (q) => {
      const at = p + (end - p) * q;
      sheet.current?.draw(at, lean + (-0.07 - lean) * q, Math.min(1, Math.max(0, (at / h - 0.72) / 0.4)));
    }, clear);
  };
  /** Gets the strips made while the finger is still going down, so the page can follow at once. */
  const ready = () => { if (sheet.current || matchMedia("(prefers-reduced-motion: reduce)").matches) return; lift(); sheet.current!.draw(0, -LEAN_START, 0); };
  const unready = () => { if (sheet.current && !run.current && !hold.current) clear(); };
  const lift = () => { sheet.current = mountSheet(stage.current!, page.current!, photo.current); };

  const turn = (by: 1 | -1) => {
    settle();
    const next = addMonths(month, by), still = matchMedia("(prefers-reduced-motion: reduce)").matches;
    if (still || !page.current || !stage.current) return commit(next);
    if (by > 0) {
      ready();
      flushSync(() => { setMoving(true); commit(next); });
      return tearOff(0, -LEAN_START);
    }
    // going back: the earlier page comes down over the one that is there now
    clear();
    const below = copyPage(page.current);
    below.classList.add(styles.below!);
    flushSync(() => { setMoving(true); commit(next); });
    lift();
    under.current!.prepend(below);
    const h = page.current.offsetHeight, end = h * 1.12;
    sheet.current!.draw(end, -0.07, 1);
    play(620, [0.3, 0.1, 0.2, 1], (q) => { const at = end * (1 - q); sheet.current?.draw(at, -0.07 - (LEAN_START - 0.07) * q, Math.min(1, Math.max(0, (at / h - 0.72) / 0.4))); }, () => { below.remove(); clear(); });
  };
  useEffect(() => () => { run.current?.stop(); sheet.current?.dispose(); sheet.current = null; run.current = null; }, []);

  /* The corner: drag it to peel the page, press it to turn the page. */
  const grab = (e: ReactPointerEvent<HTMLButtonElement>) => {
    if (e.button || matchMedia("(prefers-reduced-motion: reduce)").matches) return;
    settle();
    e.currentTarget.setPointerCapture(e.pointerId);
    hold.current = { x: e.clientX, y: e.clientY, id: e.pointerId, p: 0, lean: -LEAN_START, moved: false, taken: false };
    ready();
  };
  const drag = (e: ReactPointerEvent) => {
    const h = hold.current;
    if (!h || h.id !== e.pointerId || h.taken) return;
    const zoom = page.current!.getBoundingClientRect().width / page.current!.offsetWidth || 1, dx = (e.clientX - h.x) / zoom, dy = (e.clientY - h.y) / zoom;
    if (!h.moved) {
      if (Math.hypot(dx, dy) < 4) return;
      h.moved = true;
      ready();
      flushSync(() => { setMoving(true); setAhead(addMonths(month, 1)); });
    }
    const tall = page.current!.offsetHeight, next = pull(dx, dy, tall);
    h.p = next.p; h.lean = next.lean;
    sheet.current?.draw(h.p, h.lean, 0);
    if (Math.hypot(Math.min(0, dx), Math.min(0, dy)) < tall * ENOUGH) return;
    // far enough to know what they want: the page does the rest, even while the finger is still down
    h.taken = true;
    flushSync(() => { setAhead(null); commit(addMonths(month, 1)); });
    tearOff(h.p, h.lean);
  };
  const drop = (e: ReactPointerEvent) => {
    const h = hold.current;
    if (!h || h.id !== e.pointerId) return;
    if (h.taken) return;
    if (!h.moved) { hold.current = null; if (e.type === "pointercancel") unready(); return; } // the click turns the page
    const { p, lean } = h;
    play(260, [0.22, 1, 0.36, 1], (q) => sheet.current?.draw(p * (1 - q), lean, 0), () => { flushSync(() => setAhead(null)); clear(); });
  };
  const press = () => {
    if (hold.current?.moved) { hold.current = null; return; }
    hold.current = null;
    turn(1);
  };

  /* Days: press one, or run across several. */
  const dayAt = (x: number, y: number) => document.elementFromPoint(x, y)?.closest<HTMLElement>("[data-day]")?.dataset.day;
  const pickStart = (e: ReactPointerEvent<HTMLDivElement>) => {
    const day = dayAt(e.clientX, e.clientY);
    if (e.button || !day || e.shiftKey || moving) return;
    picking.current = day;
  };
  const pickMove = (e: ReactPointerEvent<HTMLDivElement>) => {
    if (!picking.current || !(e.buttons & 1)) return;
    const day = dayAt(e.clientX, e.clientY);
    if (day && page.current?.contains(e.target as Node) && (day !== picking.current || range) && (range?.[1] !== day || range[0] !== picking.current)) { setCursor(day); choose([picking.current, day]); }
  };
  const pick = (day: string, extend: boolean) => {
    const start = picking.current;
    picking.current = null;
    if (start && start !== day) return; // it was a run, already chosen
    setCursor(day);
    if (extend) return choose([range?.[0] ?? cursor, day]);
    choose(range && range[0] === day && range[1] === day ? null : [day, day]);
  };
  const keys = (e: KeyboardEvent<HTMLDivElement>) => {
    const here = (e.target as HTMLElement).dataset.day ?? focusable;
    const step = { ArrowLeft: -1, ArrowRight: 1, ArrowUp: -7, ArrowDown: 7 }[e.key];
    if (e.key === "Escape" && range) { e.preventDefault(); return choose(null); }
    if (!step && e.key !== "PageUp" && e.key !== "PageDown") return;
    e.preventDefault();
    const by = e.key === "PageUp" ? -1 : e.key === "PageDown" ? 1 : 0;
    const next = by ? sameDay(here, addMonths(month, by)) : addDays(here, step!), over = by || next.slice(0, 7).localeCompare(month);
    if (over) turn(over > 0 ? 1 : -1);
    flushSync(() => setCursor(next));
    if (!over && e.shiftKey) choose([range?.[0] ?? here, next]);
    page.current?.querySelector<HTMLElement>(`[data-day="${next}"]`)?.focus({ preventScroll: true });
  };

  return (
    <div className={[styles.root, className].filter(Boolean).join(" ")} {...rest}>
      <div className={styles.sum}>
        <SlotText className={styles.total} value={total} format={money} announce={false} />
        <p className={styles.caption}>{caption}</p>
        <p className={styles.spoken} aria-live="polite">{`${caption}: ${money(total)}`}</p>
      </div>

      <div className={styles.pad} data-moving={moving || undefined}>
        <span className={styles.binding} aria-hidden="true" />
        <div ref={page} className={`${styles.sheet} ${styles.page}`}>
          <div data-row="" className={styles.head}>
            <h3 aria-live="off">{title(shown)} <span>{shown.slice(0, 4)}</span></h3>
            <button type="button" aria-label="Mes anterior" onClick={() => turn(-1)}><ChevronLeft aria-hidden="true" /></button>
            <button type="button" aria-label="Mes siguiente" onPointerDown={() => { if (!run.current) ready(); }} onPointerLeave={unready} onPointerCancel={unready} onClick={() => turn(1)}><ChevronRight aria-hidden="true" /></button>
          </div>
          <div role="grid" aria-label={`Cobros, ${name(shown)} ${shown.slice(0, 4)}`} aria-multiselectable="true" className={styles.grid} onKeyDown={keys} onPointerDown={pickStart} onPointerMove={pickMove}>
            <div role="row" className={styles.names}>{weeks[0]!.map((d) => <span key={d} role="columnheader" aria-label={show(d, locale, { weekday: "long" })}>{show(d, locale, { weekday: "short" })}</span>)}</div>
            {weeks.map((week) => (
              <div key={week[0]} role="row" data-row="" className={styles.week}>
                {week.map((day) => {
                  if (day.slice(0, 7) !== shown) return <span key={day} role="gridcell" className={styles.other}>{Number(day.slice(8))}</span>;
                  const here = onPage.filter((d) => d.day === day), on = Boolean(range) && day >= from && day <= to, bad = here.some((d) => d.status === "failed"), paid = here.length > 0 && here.every((d) => d.status === "paid");
                  return (
                    <span key={day} role="gridcell" aria-selected={on} className={styles.cell} data-on={on || undefined} data-first={day === from || undefined} data-last={day === to || undefined}>
                      <button type="button" data-day={day} tabIndex={day === focusable ? 0 : -1} aria-current={day === today ? "date" : undefined} className={styles.day} onClick={(e) => pick(day, e.shiftKey)}
                        aria-label={[show(day, locale, { weekday: "long", month: "long", day: "numeric" }), ...here.map((d) => d.status === "ends" ? `${d.sub.name} caduca` : `${d.sub.name} ${money(d.cents)}, ${words[d.status]}`)].join(". ")}>
                        {here.length ? (
                          <span className={styles.stickers} data-many={here.length > 1 || undefined}>
                            {here.slice(0, 2).map((d) => <span key={d.key} className={styles.sticker} style={{ rotate: `${tilt(d.sub.id)}deg` }}><Tile charge={d} /></span>)}
                            <span className={styles.tag} data-status={bad ? "failed" : paid ? "paid" : "due"}>{bad ? <TriangleAlert aria-hidden="true" /> : paid ? <Check aria-hidden="true" /> : null}{Number(day.slice(8))}</span>
                          </span>
                        ) : <span className={styles.number}>{Number(day.slice(8))}</span>}
                      </button>
                    </span>
                  );
                })}
              </div>
            ))}
          </div>
        </div>
        <div ref={under} className={styles.under} aria-hidden="true" />
        <button type="button" tabIndex={-1} className={styles.corner} aria-label="Pasar la hoja" onPointerDown={grab} onPointerMove={drag} onPointerUp={drop} onPointerCancel={drop} onClick={press} />
        <div ref={stage} className={styles.stage} aria-hidden="true" />
      </div>

      <div className={styles.list}>
        <p className={styles.listHead}>{range ? from === to ? "Ese día" : "Esos días" : open.length ? "Por pagar" : paid ? "Pagado" : "Este mes"}{range && <button type="button" onClick={() => choose(null)}>Ver el mes</button>}</p>
        {list.length ? (
          <ul key={`${month}-${from}-${to}`}>
            {list.map((d) => (
              <li key={d.key}><button type="button" onClick={() => onOpen(d)}>
                <Tile charge={d} className={styles.small} />
                <span className={styles.who}><span>{d.sub.name}</span><span data-status={d.status}>{d.status === "failed" ? "Falló, " : ""}{d.day === today ? "Hoy" : d.day === addDays(today, 1) ? "Mañana" : show(d.day, locale, { weekday: "short", month: "short", day: "numeric" })}</span></span>
                <span className={styles.amount}>{d.status !== "ends" ? money(d.cents) : d.day > today ? "Caduca" : d.day === today ? "Caduca hoy" : "Caducó"}</span>
              </button></li>
            ))}
          </ul>
        ) : <p className={styles.none}>No hay cobros.</p>}
      </div>
    </div>
  );
}
let warm = false;
/** How much the curl leans when the page turns by itself. */
const LEAN_START = 0.24;
/** How far to pull before the page turns by itself, as a part of its height. */
const ENOUGH = 0.1;

export default PaymentCalendar;
