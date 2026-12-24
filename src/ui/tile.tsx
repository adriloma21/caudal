import { BookOpen, Car, Cloud, CreditCard, Dumbbell, Gamepad2, GraduationCap, HeartPulse, House, Music, Newspaper, PawPrint, ShieldCheck, Smartphone, Tv, Wifi, Zap, type LucideIcon } from "lucide-react";
import { BRANDS } from "@/lib/services";
import type { Look } from "@/lib/subs";

export const GLYPHS: Record<string, [LucideIcon, string]> = {
  dumbbell: [Dumbbell, "Pesa"], tv: [Tv, "Televisión"], music: [Music, "Música"], cloud: [Cloud, "Nube"], game: [Gamepad2, "Juego"], wifi: [Wifi, "Wifi"],
  phone: [Smartphone, "Móvil"], bolt: [Zap, "Energía"], home: [House, "Casa"], shield: [ShieldCheck, "Seguro"], car: [Car, "Coche"], book: [BookOpen, "Libro"],
  health: [HeartPulse, "Salud"], news: [Newspaper, "Prensa"], study: [GraduationCap, "Estudios"], pet: [PawPrint, "Mascota"], card: [CreditCard, "Tarjeta"],
};
/** Icono cuadrado de una suscripción. Llena el hueco que le den. */
export function Tile({ look, name }: { look: Look; name: string }) {
  const brand = look.brand ? BRANDS[look.brand] : undefined, Glyph = look.glyph ? GLYPHS[look.glyph]?.[0] : undefined;
  return (
    <svg viewBox="0 0 48 48" aria-hidden="true" style={{ background: brand?.bg ?? look.color, color: brand?.fg ?? "#fff" }}>
      {brand?.image ? <image href={brand.image} width="48" height="48" />
        : brand?.path ? <path d={brand.path} fill="currentColor" transform="translate(11 11) scale(1.0833)" />
        : Glyph ? <Glyph x={11} y={11} width={26} height={26} strokeWidth={2} />
        : <text x="24" y="25" fill="currentColor" fontSize="25" fontWeight="600" textAnchor="middle" dominantBaseline="central" fontFamily="var(--font-display)">{(name.trim()[0] ?? "?").toUpperCase()}</text>}
    </svg>
  );
}
