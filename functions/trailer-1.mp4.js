// El tráiler, a trozos. Cloudflare Pages siempre manda el archivo entero, y así Safari no reproduce un vídeo
// y ningún navegador puede saltar a otro minuto. Si cambia el nombre del vídeo, cambia también el de este archivo.
export async function onRequestGet({ request, env }) {
  const entero = await env.ASSETS.fetch(new URL(request.url));
  if (entero.status !== 200) return entero;
  const cabeceras = new Headers(entero.headers);
  cabeceras.set('Accept-Ranges', 'bytes');
  cabeceras.set('Cache-Control', 'public, max-age=604800');
  const trozo = /^bytes=(\d*)-(\d*)$/.exec(request.headers.get('Range') || '');
  const siSigueIgual = request.headers.get('If-Range');
  if (!trozo || (!trozo[1] && !trozo[2]) || (siSigueIgual && siSigueIgual !== entero.headers.get('ETag'))) return new Response(entero.body, { headers: cabeceras });

  const video = await entero.arrayBuffer(), total = video.byteLength;
  // «bytes=-500» son los últimos 500
  const desde = trozo[1] ? Number(trozo[1]) : Math.max(0, total - Number(trozo[2]));
  const hasta = trozo[1] && trozo[2] ? Math.min(Number(trozo[2]), total - 1) : total - 1;
  cabeceras.delete('Content-Length');
  if (desde > hasta) {
    cabeceras.set('Content-Range', `bytes */${total}`);
    return new Response(null, { status: 416, headers: cabeceras });
  }
  cabeceras.set('Content-Range', `bytes ${desde}-${hasta}/${total}`);
  return new Response(video.slice(desde, hasta + 1), { status: 206, headers: cabeceras });
}
