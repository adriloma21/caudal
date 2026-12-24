import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { Preferences } from "@capacitor/preferences";
import { CalendarDays, List as ListIcon, Plus, SlidersHorizontal } from "lucide-react";
import { PaymentCalendar } from "@/components/curve/payment-calendar/payment-calendar";
import { localToday } from "@/components/curve/payment-calendar/dates";
import { allowed as readAllowed, askAllowed, onBack, onReminder, onResume, onWidget, paintBars, syncReminders, syncWidget, type Allowed } from "@/lib/device";
import { useLock } from "@/lib/use-lock";
import { refreshRates } from "@/lib/rates";
import { useRates } from "@/lib/use-rates";
import { useCloud } from "@/lib/use-cloud";
import { load, save, type Data, type Theme } from "@/lib/store";
import { createSub, editSub, markCharge, monthCharges, renewSub, setState, settleCharge, stateOf, termOf, unmarkCharge, type Draft, type Sub } from "@/lib/subs";
import { monthlyOf } from "@/lib/budget";
import { Budget } from "@/screens/budget";
import { Detail } from "@/screens/detail";
import { Form, Picker, type Start } from "@/screens/form";
import { List } from "@/screens/list";
import { Lock } from "@/screens/lock";
import { Settings } from "@/screens/settings";
import { Stats } from "@/screens/stats";
import { Notes } from "@/screens/notes";
import { Versions } from "@/screens/versions";
import { Sheet } from "@/ui/sheet";

type Tab = "calendar" | "list" | "settings";
type Open = { kind: "pick" } | { kind: "stats" } | { kind: "budget" } | { kind: "versions" } | { kind: "notes" } | { kind: "new"; start: Start } | { kind: "edit"; id: string } | { kind: "renew"; id: string } | { kind: "detail"; id: string; day?: string };
const TABS = [["calendar", "Calendario", CalendarDays], ["list", "Suscripciones", ListIcon], ["settings", "Ajustes", SlidersHorizontal]] as const;
const dark = matchMedia("(prefers-color-scheme: dark)");

export function App() {
  const [data, setData] = useState<Data | null>(null), [problem, setProblem] = useState("");
  const [tab, setTab] = useState<Tab>("calendar"), [open, setOpen] = useState<Open | null>(null), [closing, setClosing] = useState(false);
  const [today, setToday] = useState(localToday), [allowed, setAllowed] = useState<Allowed>("ask");
  const subs = data?.subs, theme = data?.theme ?? "auto", time = data?.time, ready = data !== null;
  const loaded = useRef<Data | null>(null), latest = useRef(data);
  latest.current = data;
  const lock = useLock(data?.lock ?? false), waiting = useRef<Open | null>(null), shut = useRef(lock.shut);
  shut.current = lock.shut;

  useEffect(() => {
    load(Preferences).then(({ damaged, ...d }) => {
      loaded.current = d;
      setData(d);
      if (damaged) setProblem("Parte de los datos guardados estaba dañada y no se ha podido leer.");
    }).catch(() => setProblem("No se han podido leer tus datos. Cierra la app y vuelve a abrirla."));
    void readAllowed().then(setAllowed);
  }, []);
  useEffect(() => { if (data && data !== loaded.current) save(Preferences, data).catch(() => setProblem("No se ha podido guardar el último cambio.")); }, [data]);
  useEffect(() => { if (subs && time && allowed === "yes") syncReminders(subs, time).catch(() => setProblem("No se han podido programar los avisos.")); }, [subs, time, allowed, today]);
  useEffect(() => { if (subs) syncWidget(subs); }, [subs, today]);
  useEffect(() => {
    const fresh = () => { setToday(localToday()); void readAllowed().then(setAllowed); };
    const off = onResume(fresh), t = setInterval(() => setToday(localToday()), 60_000);
    return () => { off(); clearInterval(t); };
  }, []);
  useEffect(() => {
    const paint = () => { const on = theme === "dark" || (theme === "auto" && dark.matches); document.documentElement.dataset.theme = on ? "dark" : "light"; paintBars(on); };
    paint();
    dark.addEventListener("change", paint);
    return () => dark.removeEventListener("change", paint);
  }, [theme]);

  const cloud = useCloud(subs, async (next) => {
    const old = latest.current;
    if (!old) return;
    await save(Preferences, { ...old, subs: next });
    setData((d) => d && { ...d, subs: next });
  });
  const exchange = useRates(!!subs?.some((s) => termOf(s).fx && stateOf(s) === "active")), { rates } = exchange;
  useEffect(() => { if (rates && cloud.settled) setData((d) => { if (!d) return d; const next = refreshRates(d.subs, rates, today); return next === d.subs ? d : { ...d, subs: next }; }); }, [rates, cloud.settled, subs, today]);
  const close = useCallback(() => setClosing(true), []);
  const show = (o: Open) => { setClosing(false); setOpen(o); };
  useEffect(() => onBack(() => {
    if (shut.current) return false;
    if (open) { close(); return true; }
    if (tab !== "calendar") { setTab("calendar"); return true; }
    return false;
  }), [open, tab, close]);

  // solo con los datos ya leídos; hasta entonces el aviso espera
  useEffect(() => {
    if (!ready) return;
    const go = ({ sub, day, paid }: { sub: string; day: string; paid?: boolean }) => {
      if (!latest.current?.subs.some((s) => s.id === sub)) return;
      if (paid) setData((d) => d && { ...d, subs: d.subs.map((s) => (s.id === sub ? settleCharge(s, day, localToday()) : s)) });
      const next: Open = { kind: "detail", id: sub, day };
      if (shut.current) waiting.current = next; else show(next);
    };
    const offs = [onReminder(go), onWidget(go)];
    return () => offs.forEach((off) => off());
  }, [ready]);

  // lo que se tocó fuera con la app bloqueada se abre al desbloquear
  useEffect(() => { if (!lock.shut && waiting.current) { show(waiting.current); waiting.current = null; } }, [lock.shut]);

  const charges = useCallback((month: string) => monthCharges(subs ?? [], month, today), [subs, today]);
  const current = useMemo(() => (open && "id" in open ? subs?.find((s) => s.id === open.id) : undefined), [open, subs]);
  const change = (next: (subs: Sub[]) => Sub[]) => setData((d) => d && { ...d, subs: next(d.subs) });
  const update = (id: string, f: (s: Sub) => Sub) => change((all) => all.map((s) => (s.id === id ? f(s) : s)));
  const ask = () => void askAllowed().then(setAllowed);
  const add = (draft: Draft) => { change((all) => [...all, createSub(crypto.randomUUID(), draft)]); close(); if (draft.remind !== null && allowed === "ask") ask(); };

  const title = !open ? "" : open.kind === "pick" ? "Nueva suscripción" : open.kind === "stats" ? "Estadísticas" : open.kind === "budget" ? "Tope al mes" : open.kind === "versions" ? "Versiones anteriores" : open.kind === "notes" ? "Notas de versión" : open.kind === "new" ? open.start.name || "Nueva suscripción" : open.kind === "edit" ? "Editar" : open.kind === "renew" ? "Renovar" : current?.name ?? "";
  return (
    <>
      <main key={tab} data-tab={tab}>
        {problem && <p className="problem" role="alert">{problem}</p>}
        {cloud.link && tab !== "settings" && (cloud.clash || cloud.problem === "signin") && <button type="button" className="problem" onClick={() => setTab("settings")}>{cloud.clash ? "La copia de Drive no coincide con este móvil. Elige cuál conservar." : "La copia en Drive está parada. Vuelve a conectar tu cuenta."}</button>}
        {data && tab === "calendar" && <>
          <PaymentCalendar charges={charges} today={today} onOpen={(c) => show({ kind: "detail", id: c.sub.id, day: c.day })} />
          {data.subs.length === 0 && <button type="button" className="main first" onClick={() => show({ kind: "pick" })}>Añade tu primera suscripción</button>}
        </>}
        {data && tab === "list" && <List subs={data.subs} today={today} budget={data.budget} onBudget={() => show({ kind: "budget" })} onStats={() => show({ kind: "stats" })} onOpen={(s) => show({ kind: "detail", id: s.id })} />}
        {data && tab === "settings" && <Settings theme={theme} onTheme={(t: Theme) => setData({ ...data, theme: t })} time={data.time} onTime={(t) => setData({ ...data, time: t })} allowed={allowed} onAsk={ask} lock={data.lock} onLock={(on) => { if (on) lock.open(); setData((d) => d && { ...d, lock: on }); }} cloud={cloud} subs={data.subs} onVersions={() => show({ kind: "versions" })} onNotes={() => show({ kind: "notes" })} />}
      </main>
      <div className="dock">
        <nav aria-label="Secciones">{TABS.map(([k, label, Icon]) => <button key={k} type="button" aria-current={tab === k ? "page" : undefined} onClick={() => { setTab(k); scrollTo(0, 0); }}><Icon aria-hidden="true" /><span>{label}</span></button>)}</nav>
        <button type="button" className="add" aria-label="Añadir suscripción" disabled={!data} onClick={() => show({ kind: "pick" })}><Plus /></button>
      </div>
      {open && (
        <Sheet title={title} closing={closing} onClose={close} onGone={() => { setOpen(null); setClosing(false); }}>
          {open.kind === "budget" && data && <Budget budget={data.budget} spent={monthlyOf(data.subs, today)} onSave={(budget) => { setData((d) => d && { ...d, budget }); close(); }} />}
          {open.kind === "versions" && subs && <Versions cloud={cloud} subs={subs} onDone={close} />}
          {open.kind === "notes" && <Notes />}
          {open.kind === "stats" && subs && <Stats subs={subs} today={today} onOpen={(s) => show({ kind: "detail", id: s.id })} />}
          {open.kind === "pick" && <Picker onPick={(start) => show({ kind: "new", start })} />}
          {open.kind === "new" && <Form start={open.start} today={today} subs={subs ?? []} budget={data?.budget ?? null} exchange={exchange} onSave={add} />}
          {open.kind === "edit" && current && <Form sub={current} start={current} today={today} subs={subs ?? []} budget={data?.budget ?? null} exchange={exchange} onSave={(d) => { update(current.id, (s) => editSub(s, d, today)); close(); if (d.remind !== null && allowed === "ask") ask(); }} />}
          {open.kind === "renew" && current && <Form key="renew" sub={current} again start={current} today={today} subs={subs ?? []} budget={data?.budget ?? null} exchange={exchange} onSave={(d) => { update(current.id, (s) => renewSub(s, d)); close(); }} />}
          {open.kind === "detail" && current && <Detail sub={current} day={open.day} today={today} onEdit={() => show({ kind: "edit", id: current.id })} onRenew={() => show({ kind: "renew", id: current.id })} onState={(st) => update(current.id, (s) => setState(s, st, today))}
            onMark={(d, m) => update(current.id, (s) => markCharge(s, d, m))} onUnmark={(d) => update(current.id, (s) => unmarkCharge(s, d))} onDelete={() => { change((all) => all.filter((s) => s.id !== current.id)); close(); }} />}
        </Sheet>
      )}
      {lock.shut && <Lock idle={!lock.locked} onUnlock={() => void lock.unlock()} />}
    </>
  );
}
