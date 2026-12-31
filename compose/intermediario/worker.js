// El intermediario de la web de Caudal: /api en Cloudflare Pages (functions/api). Hace dos cosas que un navegador no puede:
// pedir precios a fuentes que no contestan a una web, y mantener Google conectado (Google solo da permisos
// duraderos a quien guarda un secreto). No guarda nada de nadie: la llave de Google de cada persona viaja
// cifrada en una galleta de su propio navegador, que el código de la web no puede leer.
//
// Secretos, con `wrangler pages secret put … --project-name caudal`: GOOGLE_CLIENT_ID y GOOGLE_CLIENT_SECRET. Sin ellos solo hay precios.

/** Lo único que se pide en nombre de la web: qué rutas y con qué parámetros. */
const FUENTES = {
  'query1.finance.yahoo.com': { '/v1/finance/search': ['q', 'quotesCount', 'newsCount'], '/v7/finance/spark': ['symbols', 'range', 'interval'], '/v8/finance/chart/': ['period1', 'period2', 'interval', 'events'] },
  'servicios.ine.es': { '/wstempus/js/ES/DATOS_SERIE/': ['nult'] },
  'www.ecb.europa.eu': { '/stats/eurofxref/eurofxref-daily.xml': [] },
};
/** Dónde está la app dentro de la web. */
const APP = '/demo/';
const PERMISO = 'https://www.googleapis.com/auth/drive.appdata';
const AUTORIZAR = 'https://accounts.google.com/o/oauth2/v2/auth';
const CANJEAR = 'https://oauth2.googleapis.com/token';
// la versión de prueba tiene su propia llave, para que no toque la cuenta de verdad
const LLAVE = '__Host-caudal-google', LLAVE_PRUEBA = '__Host-caudal-google-prueba';
const llaveDe = (prueba) => (prueba ? LLAVE_PRUEBA : LLAVE);
const IDA = '__Host-caudal-ida';

export default {
  async fetch(pedido, env) {
    const url = new URL(pedido.url);
    if (!url.pathname.startsWith('/api/')) return texto('', 404);
    const google = !!(env.GOOGLE_CLIENT_ID && env.GOOGLE_CLIENT_SECRET);
    const ruta = url.pathname.slice(4);
    if (ruta === '/config') return json({ google });
    // a Google se va y se vuelve navegando, así que estas dos no pueden pedir la cabecera
    if (ruta === '/google/entrar') return google ? entrar(url, env) : texto('', 404);
    if (ruta === '/google/vuelta') return google ? vuelta(pedido, url, env) : texto('', 404);
    // lo demás, solo para la propia web: otra no puede poner esta cabecera sin un permiso que no se da
    const origen = pedido.headers.get('Origin');
    if (pedido.headers.get('X-Caudal') !== '1' || (origen && origen !== url.origin)) return texto('', 403);
    if (ruta === '/precio' && pedido.method === 'GET') return precio(pedido, url, env);
    if (ruta === '/google/permiso' && pedido.method === 'POST') return google ? permiso(pedido, url, env) : texto('', 404);
    if (ruta === '/google/salir' && pedido.method === 'POST') return salir(url);
    return texto('', 404);
  },
};

const sinGuardar = { 'Cache-Control': 'no-store', 'X-Content-Type-Options': 'nosniff', 'Referrer-Policy': 'no-referrer' };
const texto = (cuerpo, status, cabeceras = {}) => new Response(cuerpo || null, { status, headers: { ...sinGuardar, ...cabeceras } });
const json = (x, status = 200) => texto(JSON.stringify(x), status, { 'Content-Type': 'application/json' });

/** Los mismos precios para todos durante este rato: ni se gasta de más ni la fuente nos toma por un abuso. */
const SEGUNDOS_GUARDADO = 120;

async function precio(pedido, url, env) {
  // cuántas consultas por minuto admite cada visitante, si el sitio donde corre sabe contarlas (Pages, hoy, no)
  if (env.LIMITE && !(await env.LIMITE.limit({ key: pedido.headers.get('CF-Connecting-IP') || 'sin-ip' })).success) return texto('', 429, { 'Retry-After': '60' });
  let u;
  try { u = new URL(url.searchParams.get('url')); } catch { return texto('', 403); }
  const rutas = Object.hasOwn(FUENTES, u.hostname) ? Object.entries(FUENTES[u.hostname]) : null;
  const caben = rutas?.find(([r]) => u.pathname.startsWith(r))?.[1];
  // ni se envía ni hace otra ficha en lo guardado
  u.hash = '';
  if (!rutas || u.protocol !== 'https:' || u.port || u.username || u.password || !caben || [...u.searchParams.keys()].some((k) => !caben.includes(k))) return texto('', 403);
  const json200 = { 'Content-Type': 'application/json' };
  const almacen = globalThis.caches?.default;
  const ficha = new Request(`${url.origin}/api/precio?url=${encodeURIComponent(u.href)}`);
  const guardada = await almacen?.match(ficha);
  if (guardada) return texto(await guardada.text(), 200, json200);
  try {
    // una redirección podría llevar fuera de la lista: no se sigue
    const r = await fetch(u.href, { redirect: 'manual', headers: { 'User-Agent': 'Caudal/4.0', Accept: 'application/json' } });
    if (r.status !== 200) return texto('', r.status >= 200 && r.status < 600 && !(r.status >= 300 && r.status < 400) ? r.status : 502, json200);
    const cuerpo = await r.text();
    await almacen?.put(ficha, new Response(cuerpo, { headers: { ...json200, 'Cache-Control': `public, max-age=${SEGUNDOS_GUARDADO}` } }));
    return texto(cuerpo, 200, json200);
  } catch { return texto('', 502); }
}

/* ── las galletas ── */

function galleta(pedido, nombre) {
  for (const trozo of (pedido.headers.get('Cookie') || '').split(';')) {
    const [k, ...v] = trozo.trim().split('=');
    if (k === nombre) return v.join('=');
  }
  return null;
}
const poner = (nombre, valor, segundos) => `${nombre}=${valor}; Path=/; Max-Age=${segundos}; Secure; HttpOnly; SameSite=Lax`;
const quitar = (nombre) => poner(nombre, '', 0);

const b64 = (bytes) => btoa(String.fromCharCode(...new Uint8Array(bytes))).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
const deB64 = (t) => Uint8Array.from(atob(t.replace(/-/g, '+').replace(/_/g, '/')), (c) => c.charCodeAt(0));

// la clave sale del secreto de Google: si se cambia, hay que volver a conectar
async function clave(env) {
  const h = await crypto.subtle.digest('SHA-256', new TextEncoder().encode('caudal-galleta:' + env.GOOGLE_CLIENT_SECRET));
  return crypto.subtle.importKey('raw', h, 'AES-GCM', false, ['encrypt', 'decrypt']);
}
async function cifrar(env, claro) {
  const iv = crypto.getRandomValues(new Uint8Array(12));
  const c = await crypto.subtle.encrypt({ name: 'AES-GCM', iv }, await clave(env), new TextEncoder().encode(claro));
  return b64(iv) + '.' + b64(c);
}
async function descifrar(env, cifrado) {
  try {
    const [iv, c] = cifrado.split('.');
    return new TextDecoder().decode(await crypto.subtle.decrypt({ name: 'AES-GCM', iv: deB64(iv) }, await clave(env), deB64(c)));
  } catch { return null; }
}

/* ── Google ── */

const redireccion = (url) => `${url.origin}/api/google/vuelta`;

function entrar(url, env) {
  const estado = b64(crypto.getRandomValues(new Uint8Array(24)));
  const a = new URL(AUTORIZAR);
  a.search = new URLSearchParams({
    client_id: env.GOOGLE_CLIENT_ID, redirect_uri: redireccion(url), response_type: 'code', scope: PERMISO, state: estado,
    // para que dé una llave que dure, también si ya se había conectado antes
    access_type: 'offline', prompt: 'consent select_account',
  });
  const cuenta = url.searchParams.get('cuenta');
  if (cuenta) a.searchParams.set('login_hint', cuenta);
  const cabeceras = new Headers({ ...sinGuardar, Location: a.href });
  cabeceras.append('Set-Cookie', poner(IDA, estado + (url.searchParams.has('prueba') ? '~prueba' : ''), 600));
  return new Response(null, { status: 302, headers: cabeceras });
}

async function canjear(env, datos) {
  const r = await fetch(CANJEAR, {
    method: 'POST', headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    body: new URLSearchParams({ client_id: env.GOOGLE_CLIENT_ID, client_secret: env.GOOGLE_CLIENT_SECRET, ...datos }).toString(),
  });
  return { codigo: r.status, cuerpo: await r.json().catch(() => ({})) };
}

async function vuelta(pedido, url, env) {
  const [estado, prueba] = (galleta(pedido, IDA) || '').split('~');
  const volver = (como, llave) => {
    const cabeceras = new Headers({ ...sinGuardar, Location: `${url.origin}${APP}?${prueba ? 'prueba&' : ''}google=${como}` });
    cabeceras.append('Set-Cookie', quitar(IDA));
    if (llave) cabeceras.append('Set-Cookie', poner(llaveDe(prueba), llave, 400 * 24 * 3600));
    return new Response(null, { status: 302, headers: cabeceras });
  };
  // sin el mismo estado que salió de este navegador, podría ser la cuenta de otro colada por un enlace
  if (!estado || url.searchParams.get('state') !== estado) return volver('fallo');
  const codigo = url.searchParams.get('code');
  if (!codigo) return volver('no');
  try {
    const { cuerpo } = await canjear(env, { code: codigo, grant_type: 'authorization_code', redirect_uri: redireccion(url) });
    // se puede aceptar entrar y desmarcar el acceso a Drive
    if (!(cuerpo.scope || '').split(' ').includes(PERMISO)) return volver('no');
    if (!cuerpo.refresh_token) return volver('fallo');
    return volver('si', await cifrar(env, cuerpo.refresh_token));
  } catch { return volver('fallo'); }
}

async function permiso(pedido, url, env) {
  const cual = llaveDe(url.searchParams.has('prueba')), llave = galleta(pedido, cual);
  const refresco = llave && await descifrar(env, llave);
  if (!refresco) return json({ motivo: 'SIN_PERMISO' }, 401);
  let r;
  try { r = await canjear(env, { refresh_token: refresco, grant_type: 'refresh_token' }); } catch { return texto('', 502); }
  if (r.codigo === 200 && r.cuerpo.access_token) return json({ permiso: r.cuerpo.access_token, segundos: Number(r.cuerpo.expires_in) || 3600 });
  // solo se olvida si Google dice que ya no vale; otro fallo puede ser pasajero
  if (r.cuerpo.error === 'invalid_grant') return texto(JSON.stringify({ motivo: 'SIN_PERMISO' }), 401, { 'Content-Type': 'application/json', 'Set-Cookie': quitar(cual) });
  return texto('', 502);
}

// no se revoca en Google: desconectar un navegador no debe desconectar el móvil
function salir(url) {
  return texto('', 204, { 'Set-Cookie': quitar(llaveDe(url.searchParams.has('prueba'))) });
}
