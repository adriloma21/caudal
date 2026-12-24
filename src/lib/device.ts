import { App } from "@capacitor/app";
import { Capacitor, registerPlugin, SystemBars, SystemBarsStyle } from "@capacitor/core";
import { LocalNotifications } from "@capacitor/local-notifications";
import { localToday } from "../components/curve/payment-calendar/dates";
import { planReminders } from "./reminders";
import type { Sub } from "./subs";

export const native = Capacitor.isNativePlatform();
export type Allowed = "yes" | "no" | "ask";
const read = (s: string): Allowed => (s === "granted" ? "yes" : s === "denied" ? "no" : "ask");

export const allowed = async (): Promise<Allowed> => (native ? read((await LocalNotifications.checkPermissions()).display) : "ask");
export const askAllowed = async (): Promise<Allowed> => (native ? read((await LocalNotifications.requestPermissions()).display) : "ask");

async function reschedule(subs: Sub[]) {
  if ((await allowed()) !== "yes") return;
  const { notifications: old } = await LocalNotifications.getPending();
  if (old.length) await LocalNotifications.cancel({ notifications: old.map(({ id }) => ({ id })) });
  await LocalNotifications.createChannel({ id: "charges", name: "Próximos cobros", importance: 4 });
  const next = planReminders(subs, localToday(), new Date());
  if (next.length) await LocalNotifications.schedule({ notifications: next.map(({ id, at, title, body }) => ({ id, title, body, channelId: "charges", isExactNotification: false, schedule: { at, allowWhileIdle: true } })) });
}
// de uno en uno: dos a la vez podrían borrar lo que acaba de programar el otro
let queue: Promise<unknown> = Promise.resolve();
export const syncReminders = (subs: Sub[]): Promise<void> => {
  const run = queue.then(() => reschedule(subs));
  queue = run.catch(() => {});
  return run;
};

const Backdrop = registerPlugin<{ paint(o: { color: string }): Promise<void> }>("Backdrop");
export const paintBars = (dark: boolean) => {
  if (!native) return;
  void SystemBars.setStyle({ style: dark ? SystemBarsStyle.Dark : SystemBarsStyle.Light });
  void Backdrop.paint({ color: dark ? "#151413" : "#F7F4EF" });
};
export const onResume = (fn: () => void) => { const h = App.addListener("resume", fn); return () => void h.then((x) => x.remove()); };
/** `back` devuelve false cuando ya no queda nada que cerrar. */
export const onBack = (back: () => boolean) => { if (!native) return () => {}; const h = App.addListener("backButton", () => { if (!back()) void App.minimizeApp(); }); return () => void h.then((x) => x.remove()); };
