import { useState, type FormEvent } from "react";
import { money, parseAmount } from "@/lib/subs";

export function Budget({ budget, spent, onSave }: { budget: number | null; spent: number; onSave: (budget: number | null) => void }) {
  const [amount, setAmount] = useState(budget === null ? "" : (budget / 100).toFixed(2).replace(".", ",")), [tried, setTried] = useState(false);
  const cents = parseAmount(amount), bad = tried && cents === null;
  const submit = (e: FormEvent) => { e.preventDefault(); setTried(true); if (cents !== null) onSave(cents); };
  return (
    <form onSubmit={submit} noValidate>
      <div className="hero">
        <label className="amount" data-bad={bad || undefined}>
          <input inputMode="decimal" autoComplete="off" placeholder="0,00" aria-label="Tope al mes en euros" aria-invalid={bad} value={amount} onChange={(e) => setAmount(e.target.value)} style={{ width: `${Math.max(4, amount.length) - 0.35}ch` }} /><span>€</span>
        </label>
        <p className="soft">al mes</p>
        {bad && <p className="error" role="alert">Escribe un importe, por ejemplo 50</p>}
      </div>
      <p className="note">Ahora gastas {money(spent)} al mes de media. Los pagos anuales o más largos se reparten entre sus meses.</p>
      <button className="main">Guardar tope</button>
      {budget !== null && <button type="button" className="quiet" onClick={() => onSave(null)}>Quitar tope</button>}
    </form>
  );
}
