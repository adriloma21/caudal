import { App } from "@capacitor/app";
import { Capacitor, CapacitorHttp, registerPlugin, SystemBars, SystemBarsStyle, type Plugin } from "@capacitor/core";
import { LocalNotifications } from "@capacitor/local-notifications";
import { localToday } from "../components/curve/payment-calendar/dates";
import { planReminders } from "./reminders";
import type { Sub } from "./subs";
import { widgetItems } from "./widget";
import { iconsOf } from "./widget-icons";

export const native = Capacitor.isNativePlatform();
export type Allowed = "yes" | "no" | "ask";
const read = (s: string): Allowed => (s === "granted" ? "yes" : s === "denied" ? "no" : "ask");

export const allowed = async (): Promise<Allowed> => (native ? read((await LocalNotifications.checkPermissions()).display) : "ask");
export const askAllowed = async (): Promise<Allowed> => (native ? read((await LocalNotifications.requestPermissions()).display) : "ask");

const PAY = "charge", LATE = 2 * 3_600_000;
async function reschedule(subs: Sub[], time: string) {
  if ((await allowed()) !== "yes") return;
  const { notifications: old } = await LocalNotifications.getPending();
  const now = new Date(), all = planReminders(subs, localToday(), new Date(now.getTime() - LATE), time), next = all.filter((r) => r.at > now);
  // Android puede entregarlos con retraso: los que ya tocaban y aún no han salido se dejan estar
  const late = new Set(all.filter((r) => r.at <= now).map((r) => r.id)), drop = old.filter(({ id }) => !late.has(id));
  if (drop.length) await LocalNotifications.cancel({ notifications: drop.map(({ id }) => ({ id })) });
  await LocalNotifications.registerActionTypes({ types: [{ id: PAY, actions: [{ id: "paid", title: "Pagado" }] }] });
  await LocalNotifications.createChannel({ id: "charges", name: "Próximos cobros", importance: 4 });
  if (next.length) await LocalNotifications.schedule({ notifications: next.map(({ id, at, title, body, sub, day, pay }) => ({ id, title, body, extra: { sub, day }, ...(pay && { actionTypeId: PAY }), channelId: "charges", isExactNotification: false, schedule: { at, allowWhileIdle: true } })) });
}
// de uno en uno: dos a la vez podrían borrar lo que acaba de programar el otro
let queue: Promise<unknown> = Promise.resolve();
export const syncReminders = (subs: Sub[], time: string): Promise<void> => {
  const run = queue.then(() => reschedule(subs, time));
  queue = run.catch(() => {});
  return run;
};

/** Al tocar un aviso o su botón «Pagado». Si la app estaba cerrada, llega en cuanto se escucha. */
export const onReminder = (fn: (r: { sub: string; day: string; paid: boolean }) => void) => {
  if (!native) return () => {};
  const h = LocalNotifications.addListener("localNotificationActionPerformed", ({ actionId, notification }) => {
    const { sub, day } = notification?.extra ?? {};
    if (typeof sub === "string" && typeof day === "string") fn({ sub, day, paid: actionId === "paid" });
  });
  return () => void h.then((x) => x.remove());
};

const Widget = registerPlugin<{ set(o: { data: string }): Promise<void> } & Plugin>("Widget");
let drawing: Promise<unknown> = Promise.resolve();
export const syncWidget = (subs: Sub[]): void => {
  if (!native) return;
  drawing = drawing.then(async () => {
    const items = widgetItems(subs, localToday()), used = new Set(items.map((i) => i.sub));
    await Widget.set({ data: JSON.stringify({ count: subs.length, items, icons: await iconsOf(subs.filter((s) => used.has(s.id))) }) });
  }).catch((e) => console.error("widget", e));
};
/** Al tocar un cobro del widget. */
export const onWidget = (fn: (r: { sub: string; day: string }) => void) => {
  if (!native) return () => {};
  const h = Widget.addListener("open", fn);
  return () => void h.then((x) => x.remove());
};

const Copy = registerPlugin<{ text(o: { text: string }): Promise<void> }>("Copy");
export const copyText = (text: string): Promise<void> => (native ? Copy.text({ text }) : navigator.clipboard.writeText(text));

/** Desde el lado nativo: el BCE no deja que lo lea una página. En el navegador, solo el texto de prueba. */
export const getText = async (url: string): Promise<string> => {
  if (!native) { const t = (globalThis as any).ecb; if (typeof t === "string") return t; throw new Error("offline"); }
  const { status, data } = await CapacitorHttp.get({ url, responseType: "text", connectTimeout: 10_000, readTimeout: 10_000 });
  if (status !== 200) throw new Error(`http ${status}`);
  return typeof data === "string" ? data : JSON.stringify(data);
};

// en el navegador solo sirve para probar la pantalla durante el desarrollo
const Lock = registerPlugin<{ ask(o: { title: string }): Promise<{ ok: boolean; secure: boolean }>; hide(o: { on: boolean }): Promise<void> }>("Lock", import.meta.env.DEV ? { web: { ask: async () => (globalThis as any).answer ?? { ok: true, secure: true }, hide: async () => {} } } : {});
export const askLock = (title: string) => Lock.ask({ title });
export const hideRecents = (on: boolean) => { if (native) void Lock.hide({ on }).catch((e) => console.error("lock", e)); };
/** Al dejar de verse la app y al volver a verse. */
export const onActive = (fn: (active: boolean) => void) => { const h = App.addListener("appStateChange", ({ isActive }) => fn(isActive)); return () => void h.then((x) => x.remove()); };

interface Packed { name: string; type: string; data: string }
const download = async ({ name, type, data }: Packed) => { const a = document.createElement("a"); a.href = `data:${type};base64,${data}`; a.download = name; a.click(); return { saved: true }; };
const Export = registerPlugin<{ save(o: Packed): Promise<{ saved: boolean }>; share(o: Packed): Promise<void> }>("Export", import.meta.env.DEV ? { web: { save: download, share: download } } : {});
export interface Out { name: string; type: string; bytes: Uint8Array }
const packed = ({ name, type, bytes }: Out): Packed => { let s = ""; for (const b of bytes) s += String.fromCharCode(b); return { name, type, data: btoa(s) }; };
/** true si se ha guardado; false si se cierra sin elegir dónde. */
export const saveFile = async (o: Out): Promise<boolean> => (await Export.save(packed(o))).saved;
/** Siempre false: Android no dice qué ha hecho la otra app con él. */
export const shareFile = async (o: Out): Promise<boolean> => { await Export.share(packed(o)); return false; };

const Backdrop = registerPlugin<{ paint(o: { color: string }): Promise<void> }>("Backdrop");
export const paintBars = (dark: boolean) => {
  if (!native) return;
  void SystemBars.setStyle({ style: dark ? SystemBarsStyle.Dark : SystemBarsStyle.Light });
  void Backdrop.paint({ color: dark ? "#151413" : "#F7F4EF" });
};
export const onResume = (fn: () => void) => { const h = App.addListener("resume", fn); return () => void h.then((x) => x.remove()); };
/** `back` devuelve false cuando ya no queda nada que cerrar. */
export const onBack = (back: () => boolean) => { if (!native) return () => {}; const h = App.addListener("backButton", () => { if (!back()) void App.minimizeApp(); }); return () => void h.then((x) => x.remove()); };
