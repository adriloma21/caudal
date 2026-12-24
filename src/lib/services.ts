import { siApplemusic, siAppletv, siAudible, siClaude, siCrunchyroll, siDazn, siDiscord, siDropbox, siDuolingo, siFigma, siGithub, siGoogledrive, siHbomax, siHeadspace, siIcloud, siMovistar, siNetflix, siNordvpn, siNotion, siOrange, siParamountplus, siPlaystation, siSpotify, siSteam, siStrava, siTelegram, siTidal, siTwitch, siVodafone, siYoutube, siYoutubemusic } from "simple-icons";
import synergym from "@/assets/synergym.png";
import type { Category, Look } from "./subs";

/** `image` llena el mosaico entero. Sin `path` ni `image`, el mosaico muestra la inicial: esas marcas no permiten usar su logo en la colección. */
export interface Brand { name: string; category: Category; bg: string; fg: string; path?: string; image?: string }
const b = (name: string, category: Category, bg: string, fg = "#fff", icon?: { path: string }): Brand => ({ name, category, bg, fg, path: icon?.path });

export const BRANDS: Record<string, Brand> = {
  synergym: { ...b("Synergym", "sport", "#181818"), image: synergym },
  netflix: b("Netflix", "video", "#0d0d0d", "#e50914", siNetflix),
  spotify: b("Spotify", "music", "#121212", "#1ed760", siSpotify),
  prime: b("Amazon Prime", "video", "#0f79af"),
  disney: b("Disney+", "video", "#0c2c6b"),
  hbomax: b("HBO Max", "video", "#0d0d0d", "#fff", siHbomax),
  youtube: b("YouTube Premium", "video", "#ffffff", "#ff0000", siYoutube),
  icloud: b("iCloud+", "software", "#ffffff", "#3693f3", siIcloud),
  googleone: b("Google One", "software", "#ffffff", "#4285f4", siGoogledrive),
  playstation: b("PlayStation Plus", "games", "#0070d1", "#fff", siPlaystation),
  chatgpt: b("ChatGPT", "software", "#0f7a60"),
  claude: b("Claude", "software", "#f3ece3", "#d97757", siClaude),
  appletv: b("Apple TV", "video", "#0d0d0d", "#fff", siAppletv),
  applemusic: b("Apple Music", "music", "#fa243c", "#fff", siApplemusic),
  dazn: b("DAZN", "video", "#0c161c", "#f8f8f5", siDazn),
  crunchyroll: b("Crunchyroll", "video", "#ff5e00", "#fff", siCrunchyroll),
  filmin: b("Filmin", "video", "#00765f"),
  paramount: b("Paramount+", "video", "#0064ff", "#fff", siParamountplus),
  twitch: b("Twitch", "video", "#9146ff", "#fff", siTwitch),
  ytmusic: b("YouTube Music", "music", "#ffffff", "#ff0000", siYoutubemusic),
  tidal: b("TIDAL", "music", "#0d0d0d", "#fff", siTidal),
  audible: b("Audible", "other", "#232f3e", "#f8991c", siAudible),
  xbox: b("Xbox Game Pass", "games", "#107c10"),
  nintendo: b("Nintendo Switch Online", "games", "#d10011"),
  steam: b("Steam", "games", "#14283d", "#fff", siSteam),
  basicfit: b("Basic-Fit", "sport", "#c94a00"),
  strava: b("Strava", "sport", "#fc4c02", "#fff", siStrava),
  headspace: b("Headspace", "sport", "#ffffff", "#f47d31", siHeadspace),
  microsoft: b("Microsoft 365", "software", "#b83200"),
  adobe: b("Adobe Creative Cloud", "software", "#c80d00"),
  dropbox: b("Dropbox", "software", "#0061ff", "#fff", siDropbox),
  notion: b("Notion", "software", "#ffffff", "#0d0d0d", siNotion),
  figma: b("Figma", "software", "#1e1e1e", "#f24e1e", siFigma),
  github: b("GitHub", "software", "#181717", "#fff", siGithub),
  duolingo: b("Duolingo", "software", "#58cc02", "#fff", siDuolingo),
  nordvpn: b("NordVPN", "software", "#4687ff", "#fff", siNordvpn),
  discord: b("Discord Nitro", "software", "#5865f2", "#fff", siDiscord),
  telegram: b("Telegram Premium", "software", "#26a5e4", "#fff", siTelegram),
  movistar: b("Movistar", "home", "#019df4", "#fff", siMovistar),
  vodafone: b("Vodafone", "home", "#e60000", "#fff", siVodafone),
  orange: b("Orange", "home", "#0d0d0d", "#ff7900", siOrange),
};
/** Lo que no es una marca: aparece al principio del buscador. */
export const COMMON: { name: string; category: Category; look: Look }[] = [
  { name: "Gimnasio", category: "sport", look: { glyph: "dumbbell", color: "#b3372b" } },
  { name: "Internet", category: "home", look: { glyph: "wifi", color: "#2b5fb3" } },
  { name: "Móvil", category: "home", look: { glyph: "phone", color: "#20756b" } },
  { name: "Seguro", category: "home", look: { glyph: "shield", color: "#6a4aa8" } },
];
export const COLORS = ["#b3372b", "#b35a12", "#8a6a00", "#3f7a35", "#20756b", "#2b5fb3", "#6a4aa8", "#a83a78", "#2a2826"];
export const plain = (s: string) => s.normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase().trim();
