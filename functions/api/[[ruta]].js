// Lo que hay detrás de /api en Cloudflare Pages. El código y sus pruebas están en compose/intermediario/.
import intermediario from '../../compose/intermediario/worker.js';

export const onRequest = ({ request, env }) => intermediario.fetch(request, env);
