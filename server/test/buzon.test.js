import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';
import test from 'node:test';
import { Servidor } from '../src/buzon.js';

const KEY = 'clave-de-prueba-larga';
const CALLBACK = 'https://claude.ai/api/mcp/auth_callback';
const ORIGIN = 'https://buzon.example';

function storage() {
  const map = new Map();
  return {
    map,
    get: async (k) => map.get(k),
    put: async (k, v) => void map.set(k, v),
    delete: async (k) => void map.delete(k),
    list: async ({ prefix }) => new Map([...map].filter(([k]) => k.startsWith(prefix))),
  };
}

const server = (options) => new Servidor(KEY, storage(), { pollMs: 200, callMs: 400, ...options });
const call = (s, path, init) => s.fetch(new Request(ORIGIN + path, init));
const form = (data) => ({
  method: 'POST',
  headers: { 'content-type': 'application/x-www-form-urlencoded' },
  body: new URLSearchParams(data).toString(),
});
const app = (key = KEY, init = {}) => ({ ...init, headers: { authorization: `Bearer ${key}` } });
const verifier = 'v'.repeat(50);
const challenge = createHash('sha256').update(verifier).digest('base64url');
const request = {
  response_type: 'code', client_id: 'claude', redirect_uri: CALLBACK, state: 'abc',
  code_challenge: challenge, code_challenge_method: 'S256',
};

async function login(s) {
  const answer = await call(s, '/authorize', form({ ...request, clave: KEY }));
  assert.equal(answer.status, 302);
  const back = new URL(answer.headers.get('location'));
  assert.equal(back.searchParams.get('state'), 'abc');
  const token = await call(s, '/token', form({
    grant_type: 'authorization_code', code: back.searchParams.get('code'),
    redirect_uri: CALLBACK, code_verifier: verifier,
  }));
  assert.equal(token.status, 200);
  return { code: back.searchParams.get('code'), ...(await token.json()) };
}

const rpc = (s, token, method, params) => call(s, '/mcp', {
  method: 'POST',
  headers: { authorization: `Bearer ${token}`, 'content-type': 'application/json' },
  body: JSON.stringify({ jsonrpc: '2.0', id: 1, method, params }),
});

test('sin una clave larga el servidor no atiende', async () => {
  const s = new Servidor('corta', storage());
  assert.equal((await call(s, '/mcp', { method: 'POST' })).status, 503);
});

test('sin permiso, Claude recibe 401 con la dirección para entrar', async () => {
  const s = server();
  const answer = await rpc(s, 'inventado', 'tools/list');
  assert.equal(answer.status, 401);
  assert.match(answer.headers.get('www-authenticate'), /oauth-protected-resource/);
  const meta = await (await call(s, '/.well-known/oauth-protected-resource')).json();
  assert.equal(meta.resource, `${ORIGIN}/mcp`);
});

test('solo claude.ai puede recibir el código', async () => {
  const s = server();
  const other = await call(s, '/register', { method: 'POST', body: JSON.stringify({ redirect_uris: ['https://otro.example/cb'] }) });
  assert.equal(other.status, 400);
  const ok = await call(s, '/register', { method: 'POST', body: JSON.stringify({ redirect_uris: [CALLBACK] }) });
  assert.equal(ok.status, 201);
  const stolen = await call(s, '/authorize', form({ ...request, redirect_uri: 'https://otro.example/cb', clave: KEY }));
  assert.equal(stolen.status, 400);
});

test('el código es de un solo uso, exige el verificador y el permiso se renueva', async () => {
  const s = server();
  const first = await login(s);
  const again = await call(s, '/token', form({
    grant_type: 'authorization_code', code: first.code, redirect_uri: CALLBACK, code_verifier: verifier,
  }));
  assert.equal(again.status, 400);
  const renew = () => call(s, '/token', form({ grant_type: 'refresh_token', refresh_token: first.refresh_token }));
  assert.equal((await renew()).status, 200);
  assert.equal((await renew()).status, 400);
  const page = await call(s, '/authorize', form({ ...request, clave: KEY }));
  const code = new URL(page.headers.get('location')).searchParams.get('code');
  const wrong = await call(s, '/token', form({
    grant_type: 'authorization_code', code, redirect_uri: CALLBACK, code_verifier: 'otro',
  }));
  assert.equal(wrong.status, 400);
});

test('los permisos caducan y dejan de valer si cambia la clave', async () => {
  let time = 1_000_000;
  const s = server({ now: () => time });
  const { access_token } = await login(s);
  assert.equal((await rpc(s, access_token, 'ping')).status, 200);
  time += 2 * 60 * 60_000;
  assert.equal((await rpc(s, access_token, 'ping')).status, 401);
  const next = await login(s);
  s.key = 'otra-clave-distinta-larga';
  assert.equal((await rpc(s, next.access_token, 'ping')).status, 401);
});

test('tras muchos intentos fallidos se bloquea un rato', async () => {
  let time = 1_000_000;
  const s = server({ now: () => time });
  for (let i = 0; i < 10; i++) assert.equal((await call(s, '/app/ping', app('mala'))).status, 401);
  assert.equal((await call(s, '/app/ping', app())).status, 429);
  time += 16 * 60_000;
  assert.equal((await call(s, '/app/ping', app())).status, 200);
});

test('una consulta de Claude llega a la app y vuelve su respuesta', async () => {
  const s = server();
  const { access_token } = await login(s);
  const list = await (await rpc(s, access_token, 'tools/list')).json();
  assert.deepEqual(list.result.tools.map((t) => t.name), ['estado', 'listar', 'tipos', 'revisar', 'modelar', 'ver']);
  const waiting = call(s, '/app/wait', app());
  await new Promise((r) => setTimeout(r, 20));
  const asked = rpc(s, access_token, 'tools/call', { name: 'listar', arguments: { nivel: 'Planta baja' } });
  const job = await (await waiting).json();
  assert.equal(job.tool, 'listar');
  assert.equal(job.args.nivel, 'Planta baja');
  const sent = await call(s, '/app/result', app(KEY, {
    method: 'POST', body: JSON.stringify({ id: job.id, content: [{ type: 'text', text: 'hecho' }] }),
  }));
  assert.equal(sent.status, 200);
  const result = (await (await asked).json()).result;
  assert.equal(result.isError, false);
  assert.equal(result.content[0].text, 'hecho');
});

test('sin app conectada, o si no responde, Claude recibe el motivo', async () => {
  const s = server();
  const { access_token } = await login(s);
  const none = (await (await rpc(s, access_token, 'tools/call', { name: 'estado' })).json()).result;
  assert.equal(none.isError, true);
  assert.match(none.content[0].text, /no está conectada/);
  await call(s, '/app/ping', app());
  const silent = (await (await rpc(s, access_token, 'tools/call', { name: 'estado' })).json()).result;
  assert.match(silent.content[0].text, /no ha respondido/);
  assert.equal((await call(s, '/app/wait', app())).status, 204);
});
