import { useCallback, useEffect, useRef, useState } from "react";
import { Preferences } from "@capacitor/preferences";
import { getText, onResume } from "./device";
import { ECB, isOld, parseRates, readRates, type Rates } from "./rates";

const KEY = "rates";
export interface Exchange { rates: Rates | null; busy: boolean; failed: boolean; load(): void }
/** El cambio del BCE. Solo se consulta si `wanted` o cuando se elige otra moneda. */
export function useRates(wanted: boolean): Exchange {
  const [rates, setRates] = useState<Rates | null>(null), [ready, setReady] = useState(false), [busy, setBusy] = useState(false), [failed, setFailed] = useState(false);
  const now = useRef({ rates, busy: false });
  now.current.rates = rates;
  const load = useCallback(async () => {
    if (now.current.busy || !isOld(now.current.rates, Date.now())) return;
    now.current.busy = true;
    setBusy(true); setFailed(false);
    try {
      const fresh = parseRates(await getText(ECB), Date.now());
      if (!fresh) throw new Error("rates");
      setRates(fresh);
      await Preferences.set({ key: KEY, value: JSON.stringify(fresh) });
    } catch { setFailed(true); }
    now.current.busy = false;
    setBusy(false);
  }, []);
  useEffect(() => { void Preferences.get({ key: KEY }).then(({ value }) => { setRates(readRates(value)); setReady(true); }); }, []);
  useEffect(() => { if (!wanted || !ready) return; void load(); return onResume(() => void load()); }, [wanted, ready, load]);
  return { rates, busy, failed, load: () => void load() };
}
