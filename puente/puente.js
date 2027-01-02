// Puente: reenvía al buzón lo que la app no puede mandar directamente porque su operador
// bloquea la dirección. No guarda ni registra nada; la clave la sigue comprobando el buzón.
import { createServer } from 'node:http';
import { pathToFileURL } from 'node:url';

export const BUZON = 'https://laserplan-buzon.oeljulio.workers.dev';
const MAX_BYTES = 8 * 1024 * 1024;

export function crearPuente(destino = BUZON, pedir = fetch) {
  return createServer(async (req, res) => {
    const responder = (estado, texto = '') => {
      res.writeHead(estado, texto ? { 'Content-Type': 'application/json' } : {});
      res.end(texto);
    };
    // Solo las rutas de la app; Claude sigue hablando con el buzón.
    if (!/^\/app\/(ping|wait|result)$/.test(req.url) || !['GET', 'POST'].includes(req.method)) {
      return responder(404);
    }
    if (!req.headers.authorization) return responder(401);
    try {
      const partes = [];
      let total = 0;
      for await (const parte of req) {
        total += parte.length;
        if (total > MAX_BYTES) return responder(413);
        partes.push(parte);
      }
      const cabeceras = { Authorization: req.headers.authorization };
      if (req.headers['content-type']) cabeceras['Content-Type'] = req.headers['content-type'];
      const respuesta = await pedir(destino + req.url, {
        method: req.method,
        headers: cabeceras,
        body: req.method === 'POST' ? Buffer.concat(partes) : undefined,
        redirect: 'manual',
        signal: AbortSignal.timeout(35_000),
      });
      const texto = await respuesta.text();
      responder(respuesta.status, respuesta.status === 204 ? '' : texto);
    } catch {
      responder(502);
    }
  });
}

if (import.meta.url === pathToFileURL(process.argv[1] || '').href) {
  crearPuente().listen(Number(process.env.PORT) || 8080);
}
