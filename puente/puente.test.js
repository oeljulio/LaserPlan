import { test } from 'node:test';
import assert from 'node:assert/strict';
import { crearPuente } from './puente.js';

async function con(pedir, probar) {
  const servidor = crearPuente('https://buzon.invalid', pedir);
  await new Promise((listo) => servidor.listen(0, '127.0.0.1', listo));
  try {
    await probar(`http://127.0.0.1:${servidor.address().port}`);
  } finally {
    servidor.closeAllConnections();
    servidor.close();
  }
}

test('reenvía las rutas de la app con su clave y cuerpo', async () => {
  const pedidos = [];
  const pedir = async (url, opciones) => {
    pedidos.push([url, opciones.method, opciones.headers.Authorization, opciones.body?.toString()]);
    return url.endsWith('/wait') ? new Response(null, { status: 204 }) : new Response('{"ok":true}');
  };
  await con(pedir, async (base) => {
    const clave = { Authorization: 'Bearer x' };
    const ping = await fetch(`${base}/app/ping`, { headers: clave });
    assert.deepEqual(await ping.json(), { ok: true });
    assert.equal((await fetch(`${base}/app/wait`, { headers: clave })).status, 204);
    await fetch(`${base}/app/result`, { method: 'POST', headers: clave, body: '{"id":"1"}' });
  });
  assert.deepEqual(pedidos.map((p) => p[0].replace('https://buzon.invalid', '')), ['/app/ping', '/app/wait', '/app/result']);
  assert.deepEqual(pedidos[2].slice(1), ['POST', 'Bearer x', '{"id":"1"}']);
});

test('no reenvía otras rutas ni peticiones sin clave, y avisa si el buzón no responde', async () => {
  let veces = 0;
  await con(async () => { veces++; throw new Error('sin red'); }, async (base) => {
    assert.equal((await fetch(`${base}/mcp`, { headers: { Authorization: 'Bearer x' } })).status, 404);
    assert.equal((await fetch(`${base}/app/ping`)).status, 401);
    assert.equal(veces, 0);
    assert.equal((await fetch(`${base}/app/ping`, { headers: { Authorization: 'Bearer x' } })).status, 502);
  });
});
