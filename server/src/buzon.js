// Buzón entre Claude y LaserPlan. No calcula geometría ni guarda el modelo: cada consulta
// de Claude se entrega a la app conectada y su respuesta se devuelve tal cual.
// Sin dependencias: solo la API web estándar (la misma en Cloudflare Workers y en Node).

const CALLBACK = 'https://claude.ai/api/mcp/auth_callback';
const PROTOCOLS = ['2025-11-25', '2025-06-18', '2025-03-26'];
const CODE_MS = 5 * 60_000;
const ACCESS_MS = 60 * 60_000;
const REFRESH_MS = 60 * 24 * 60 * 60_000;
const LOCK_MS = 15 * 60_000;
const MAX_FAILURES = 10;
const MIN_KEY = 12;
const MAX_RESULT = 2_000_000;

export const TOOLS = [
  {
    name: 'estado',
    description: 'Resumen del proyecto abierto en LaserPlan: revisión, niveles y cuántos elementos tiene cada uno. Llamar primero.',
    inputSchema: { type: 'object', properties: {}, additionalProperties: false },
    annotations: { readOnlyHint: true },
  },
  {
    name: 'listar',
    description: 'Elementos de un nivel con sus medidas en milímetros.',
    inputSchema: {
      type: 'object',
      properties: {
        nivel: { type: 'string', description: 'Nombre o id del nivel, como lo devuelve estado.' },
        que: { type: 'string', enum: ['muros', 'huecos', 'recintos', 'forjados', 'elementos', 'todo'] },
      },
      required: ['nivel'],
      additionalProperties: false,
    },
    annotations: { readOnlyHint: true },
  },
  {
    name: 'tipos',
    description: 'Tipos de muro, puerta, ventana, pilar, viga, forjado y cubierta, y objetos disponibles.',
    inputSchema: { type: 'object', properties: {}, additionalProperties: false },
    annotations: { readOnlyHint: true },
  },
  {
    name: 'revisar',
    description: 'Avisos de obra del proyecto: peto y barandilla, umbral de azotea, apoyo de pilares y vigas, capas, pendientes y recintos sin cerrar. Usar después de modelar.',
    inputSchema: { type: 'object', properties: {}, additionalProperties: false },
    annotations: { readOnlyHint: true },
  },
  {
    name: 'modelar',
    description: `Modifica el modelo. El lote entra entero o no entra, y el usuario lo deshace con un solo «Deshacer».
Antes: «estado» (da revision) y «listar». Medidas en mm; puntos [x, y]; los muros se dibujan por su eje.
Dos extremos se unen solo si coinciden exactamente (con un nodo o sobre el eje de otro muro).
Órdenes (campo op):
crear_nivel {nombre?, cotaMm?, copiarMurosDe?, ref?}; cambiar_nivel {nivel, nombre?, cotaMm?}
muro {nivel, inicio, fin, tipo?, grosorMm?, alturaMm?, ref?}  (altura 2500 si no se dice)
cambiar_muro {muro, longitudMm?, grosorMm?, alturaMm?, voltear?}; mover_muro {muro, dxMm, dyMm}; borrar_muro {muro}
hueco {clase: puerta|ventana|paso, nivel + centro [x,y]  o  muro + desdeInicioMm, tipo?, anchoMm?, altoMm?, alfeizarMm?, abreHacia [x,y]?, bisagraAlFinal?, ref?}  (anchoMm y altoMm son del hueco de obra)
cambiar_hueco {hueco, desdeInicioMm?, anchoMm?, altoMm?, alfeizarMm?, abreHacia?, bisagraAlFinal?}; borrar_hueco {hueco}
recinto {nivel, punto, nombre?, ref?}; cambiar_recinto {recinto, nombre}; borrar_recinto {recinto}
Estructura y cubiertas:
pilar {nivel, punto, tipo? o anchoMm?, fondoMm?, circular?, giroGrados?, alturaMm?}
viga {nivel, inicio, fin, tipo? o anchoMm?, cantoMm?}
forjado {nivel, punto dentro de los muros o contorno [[x,y],...], tipo? o grosorMm?, caraSuperiorMm?}; cambiar_forjado {forjado, tipo?, grosorMm?, caraSuperiorMm?}; borrar_forjado {forjado}
cubierta {nivel, punto o contorno, forma plana|un_agua|dos_aguas|cuatro_aguas, pendientePorCiento?, direccionGrados?, aleroMm?, petoMm?, albardilla?, tipo?}  (con peto lleva albardilla salvo albardilla:false)
hueco_forjado {nivel, centro, anchoMm, fondoMm, giroGrados?}
escalera {nivel, punto (arranque), trazado recta|L|U, direccionGrados?, giraIzquierda?, anchoMm?, huellaMm?, usoRestringido?}; con encajar:true, punto es cualquiera dentro del recuadro de muros y se elige sola la posición
cimentacion {zapataLadoMm?, zapataCantoMm?, riostraAnchoMm?, riostraAltoMm?, soleraMm?, encachadoMm?, limpiezaMm?, caraSuperiorZapataMm?}  (bajo la planta más baja; zapatas bajo los pilares); quitar_cimentacion {}
objeto {nivel, objeto (nombre de «tipos»), punto (centro), giroGrados?, anchoMm?, fondoMm?, altoMm?, elevacionMm?}
mover_elemento {elemento, dxMm, dyMm}; girar_elemento {elemento, giroGrados}; borrar_elemento {elemento}
cambiar_elemento {elemento, y solo las medidas propias de su clase: anchoMm, fondoMm, cantoMm, alturaMm, altoMm, elevacionMm, huellaMm, forma, pendientePorCiento, direccionGrados, aleroMm, petoMm, albardilla}
Desagües, cerrajería y acabados:
desague {parte: sumidero|canalon|canaleta|bajante|rebosadero, nivel, punto, fin? (canalon y canaleta: donde desagua)}  (sumidero y canalon sobre cubierta; rebosadero junto al peto; bajante mejor sobre su sumidero)
barandilla {nivel, inicio, fin, alturaMm?}  o pasamanos {escalera, lado: derecha|izquierda (mirando al subir), alturaMm?}
cancela {nivel, inicio, fin, alturaMm?, hojas?}
falso_techo {nivel, punto dentro de la estancia o contorno (exterior), alturaMm?}; alicatado {nivel, punto dentro de la estancia, alturaMm?}
Ejes y plantas:
ejes {separacionesNumeros:[mm,...], separacionesLetras:[mm,...], origen?, giroGrados?}  (sustituye los que haya); mover_eje {eje, distanciaMm, conElementos?}; borrar_eje {eje}; quitar_ejes {}
borrar_nivel {nivel}  (borra la planta con todo: solo si el usuario lo pide)
cambiar_elemento admite además: alturaMm en barandilla, cancela, falso techo y alicatado; hojas en cancela; diametroMm, anchoMm y profundidadMm en desagües.
Una «ref» da nombre a lo creado para usarlo en órdenes posteriores del mismo lote.`,
    inputSchema: {
      type: 'object',
      properties: {
        revision: { type: 'integer', description: 'Revisión leída con estado o listar.' },
        lote: { type: 'string', description: 'Identificador nuevo para este lote; repetirlo no lo aplica dos veces.' },
        ordenes: { type: 'array', items: { type: 'object', properties: { op: { type: 'string' } }, required: ['op'] } },
      },
      required: ['revision', 'lote', 'ordenes'],
      additionalProperties: false,
    },
    annotations: { readOnlyHint: false, destructiveHint: true },
  },
  {
    name: 'ver',
    description: `Imagen dibujada por la app. vista: planta (por defecto) y estructura piden «nivel»; cimentacion; cubiertas;
alzado con «lado»; seccion con «desde» y «hasta» [x, y] (mira a la izquierda de desde→hasta; voltear:true al otro lado);
3d, con desde3d u azimutGrados, elevacionGrados (90 desde arriba, negativo desde abajo), ocultar y, para ver de cerca un nudo, centro [x,y,z] y radioMm.`,
    inputSchema: {
      type: 'object',
      properties: {
        vista: { type: 'string', enum: ['planta', 'estructura', 'cimentacion', 'cubiertas', 'alzado', 'seccion', '3d'] },
        nivel: { type: 'string', description: 'Nombre o id del nivel.' },
        lado: { type: 'string', enum: ['frontal', 'derecho', 'posterior', 'izquierdo'] },
        desde: { type: 'array', items: { type: 'number' } },
        hasta: { type: 'array', items: { type: 'number' } },
        voltear: { type: 'boolean' },
        profundidadMm: { type: 'number' },
        desde3d: { type: 'string', enum: ['frente', 'derecha', 'detras', 'izquierda'] },
        azimutGrados: { type: 'number' },
        elevacionGrados: { type: 'number' },
        ocultar: {
          type: 'array',
          items: { type: 'string', enum: ['cubierta', 'forjados', 'muros', 'pilares', 'vigas', 'puertas_ventanas', 'cimentacion', 'objetos', 'escaleras'] },
        },
        centro: { type: 'array', items: { type: 'number' } },
        radioMm: { type: 'number' },
      },
      additionalProperties: false,
    },
    annotations: { readOnlyHint: true },
  },
];

const base64url = (bytes) =>
  btoa(String.fromCharCode(...new Uint8Array(bytes))).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
const random = () => base64url(crypto.getRandomValues(new Uint8Array(32)));
const sha256 = async (text) => base64url(await crypto.subtle.digest('SHA-256', new TextEncoder().encode(text)));

/** Compara por huella para no revelar cuánto coincide una clave. */
async function same(a, b) {
  const [x, y] = await Promise.all([sha256(a), sha256(b)]);
  let difference = 0;
  for (let i = 0; i < x.length; i++) difference |= x.charCodeAt(i) ^ y.charCodeAt(i);
  return difference === 0;
}

const json = (body, status = 200, headers = {}) =>
  new Response(JSON.stringify(body), {
    status,
    headers: { 'content-type': 'application/json', 'cache-control': 'no-store', ...headers },
  });
const bearer = (request) => /^Bearer (.+)$/i.exec(request.headers.get('authorization') || '')?.[1] || '';
const escape = (text) => text.replace(/[&<>"']/g, (c) => `&#${c.charCodeAt(0)};`);

export class Servidor {
  constructor(key, storage, options = {}) {
    this.key = key || '';
    this.storage = storage;
    this.now = options.now || (() => Date.now());
    this.pollMs = options.pollMs ?? 25_000;
    this.callMs = options.callMs ?? 60_000;
    this.queue = []; // consultas aún no recogidas por la app
    this.pending = new Map(); // id -> resolver de la consulta en curso
    this.waiter = null; // la app esperando trabajo
    this.seen = 0;
  }

  async fetch(request) {
    const url = new URL(request.url);
    const path = url.pathname;
    if (this.key.length < MIN_KEY) {
      return json({ error: `Falta la clave del servidor o tiene menos de ${MIN_KEY} caracteres.` }, 503);
    }
    if (path === '/.well-known/oauth-protected-resource' || path === '/.well-known/oauth-protected-resource/mcp') {
      return json({ resource: `${url.origin}/mcp`, authorization_servers: [url.origin], bearer_methods_supported: ['header'] });
    }
    if (path === '/.well-known/oauth-authorization-server') {
      return json({
        issuer: url.origin,
        authorization_endpoint: `${url.origin}/authorize`,
        token_endpoint: `${url.origin}/token`,
        registration_endpoint: `${url.origin}/register`,
        response_types_supported: ['code'],
        grant_types_supported: ['authorization_code', 'refresh_token'],
        code_challenge_methods_supported: ['S256'],
        token_endpoint_auth_methods_supported: ['none'],
      });
    }
    if (path === '/register' && request.method === 'POST') return this.register(request);
    if (path === '/authorize') return this.authorize(request, url);
    if (path === '/token' && request.method === 'POST') return this.token(request);
    if (path === '/mcp') return this.mcp(request, url);
    if (path.startsWith('/app/')) return this.app(request, path);
    return json({ error: 'not_found' }, 404);
  }

  // --- Acceso ---

  async locked() {
    const record = await this.storage.get('failures');
    return !!record && record.count >= MAX_FAILURES && this.now() - record.since < LOCK_MS;
  }

  async failed() {
    const old = await this.storage.get('failures');
    const fresh = !old || this.now() - old.since >= LOCK_MS;
    await this.storage.put('failures', fresh ? { count: 1, since: this.now() } : { count: old.count + 1, since: old.since });
  }

  /** Solo se acepta que vuelva a Claude: ningún otro sitio puede recibir el código. */
  async register(request) {
    const body = await request.json().catch(() => null);
    const uris = body?.redirect_uris;
    if (!Array.isArray(uris) || uris.length === 0 || uris.some((uri) => uri !== CALLBACK)) {
      return json({ error: 'invalid_redirect_uri' }, 400);
    }
    return json(
      {
        client_id: 'claude',
        redirect_uris: uris,
        token_endpoint_auth_method: 'none',
        grant_types: ['authorization_code', 'refresh_token'],
        response_types: ['code'],
      },
      201,
    );
  }

  page(fields, message, status) {
    const hidden = Object.entries(fields)
      .map(([name, value]) => `<input type="hidden" name="${name}" value="${escape(value)}">`)
      .join('');
    return new Response(
      `<!doctype html><html lang="es"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>LaserPlan</title><body style="font-family:system-ui;max-width:24rem;margin:2rem auto;padding:0 1rem">
<h1>LaserPlan</h1><p>Vas a dejar que <strong>claude.ai</strong> consulte el proyecto abierto en tu móvil.</p>
${message ? `<p style="color:#b00020">${escape(message)}</p>` : ''}
<form method="post" action="/authorize">${hidden}
<label>Clave<br><input type="password" name="clave" autocomplete="current-password" required style="width:100%;font-size:1.2rem"></label>
<p><button style="font-size:1.1rem">Permitir</button></p></form></body></html>`,
      {
        status,
        headers: {
          'content-type': 'text/html; charset=utf-8',
          'cache-control': 'no-store',
          'content-security-policy': "default-src 'none'; style-src 'unsafe-inline'; frame-ancestors 'none'",
        },
      },
    );
  }

  async authorize(request, url) {
    const posted = request.method === 'POST';
    const input = posted ? new URLSearchParams(await request.text()) : url.searchParams;
    const fields = {};
    for (const name of ['response_type', 'client_id', 'redirect_uri', 'state', 'code_challenge', 'code_challenge_method']) {
      fields[name] = input.get(name) || '';
    }
    if (fields.redirect_uri !== CALLBACK || fields.response_type !== 'code' ||
        fields.code_challenge_method !== 'S256' || !fields.code_challenge) {
      return json({ error: 'invalid_request' }, 400);
    }
    if (!posted) return this.page(fields, '', 200);
    if (await this.locked()) return this.page(fields, 'Demasiados intentos. Espera 15 minutos.', 429);
    if (!(await same(input.get('clave') || '', this.key))) {
      await this.failed();
      return this.page(fields, 'La clave no es correcta.', 401);
    }
    const code = random();
    await this.storage.put(`code:${await sha256(code)}`, {
      challenge: fields.code_challenge,
      expires: this.now() + CODE_MS,
      key: await sha256(this.key),
    });
    const back = new URL(CALLBACK);
    back.searchParams.set('code', code);
    if (fields.state) back.searchParams.set('state', fields.state);
    return new Response(null, { status: 302, headers: { location: back.href, 'cache-control': 'no-store' } });
  }

  /** Un permiso vale si no ha caducado y la clave del servidor sigue siendo la misma. */
  async valid(name) {
    const record = await this.storage.get(name);
    if (!record) return null;
    if (record.expires < this.now() || record.key !== (await sha256(this.key))) {
      await this.storage.delete(name);
      return null;
    }
    return record;
  }

  async token(request) {
    const input = new URLSearchParams(await request.text());
    const grant = input.get('grant_type');
    const refused = () => json({ error: 'invalid_grant' }, 400);
    if (grant === 'authorization_code') {
      const name = `code:${await sha256(input.get('code') || '')}`;
      const record = await this.valid(name);
      if (!record) return refused();
      await this.storage.delete(name); // de un solo uso
      if (input.get('redirect_uri') !== CALLBACK) return refused();
      if ((await sha256(input.get('code_verifier') || '')) !== record.challenge) return refused();
    } else if (grant === 'refresh_token') {
      const name = `refresh:${await sha256(input.get('refresh_token') || '')}`;
      if (!(await this.valid(name))) return refused();
      await this.storage.delete(name); // se renueva en cada uso
    } else {
      return json({ error: 'unsupported_grant_type' }, 400);
    }
    await this.sweep();
    const access = random();
    const refresh = random();
    const key = await sha256(this.key);
    await this.storage.put(`access:${await sha256(access)}`, { expires: this.now() + ACCESS_MS, key });
    await this.storage.put(`refresh:${await sha256(refresh)}`, { expires: this.now() + REFRESH_MS, key });
    return json({ access_token: access, token_type: 'Bearer', expires_in: ACCESS_MS / 1000, refresh_token: refresh });
  }

  async sweep() {
    for (const prefix of ['code:', 'access:', 'refresh:']) {
      for (const [name, record] of await this.storage.list({ prefix })) {
        if (record.expires < this.now()) await this.storage.delete(name);
      }
    }
  }

  // --- Claude ---

  async mcp(request, url) {
    const origin = request.headers.get('origin');
    if (origin && origin !== 'https://claude.ai') return json({ error: 'forbidden' }, 403);
    const token = bearer(request);
    if (!token || !(await this.valid(`access:${await sha256(token)}`))) {
      return json({ error: 'invalid_token' }, 401, {
        'www-authenticate': `Bearer resource_metadata="${url.origin}/.well-known/oauth-protected-resource"`,
      });
    }
    if (request.method !== 'POST') return json({ error: 'method_not_allowed' }, 405, { allow: 'POST' });
    const message = await request.json().catch(() => null);
    if (!message || Array.isArray(message) || message.jsonrpc !== '2.0') {
      return json({ jsonrpc: '2.0', id: null, error: { code: -32600, message: 'Petición no válida' } }, 400);
    }
    if (message.id === undefined || message.method === undefined) return new Response(null, { status: 202 });
    const reply = (result) => json({ jsonrpc: '2.0', id: message.id, result });
    const fail = (code, text) => json({ jsonrpc: '2.0', id: message.id, error: { code, message: text } });
    switch (message.method) {
      case 'initialize': {
        const asked = message.params?.protocolVersion;
        return reply({
          protocolVersion: PROTOCOLS.includes(asked) ? asked : PROTOCOLS[0],
          capabilities: { tools: {} },
          serverInfo: { name: 'LaserPlan', version: '0.5.0' },
          instructions: 'Consulta y modela el proyecto BIM abierto en LaserPlan. Medidas en milímetros. Modifica solo lo que el usuario pida y comprueba el resultado con listar o ver.',
        });
      }
      case 'ping':
        return reply({});
      case 'tools/list':
        return reply({ tools: TOOLS });
      case 'tools/call': {
        const name = message.params?.name;
        if (!TOOLS.some((tool) => tool.name === name)) return fail(-32602, 'Herramienta desconocida');
        return reply(await this.call(name, message.params?.arguments || {}));
      }
      default:
        return fail(-32601, 'Método desconocido');
    }
  }

  /** Entrega la consulta a la app y espera su respuesta. */
  async call(tool, args) {
    const error = (text) => ({ content: [{ type: 'text', text }], isError: true });
    // Sin noticias recientes de la app no tiene sentido hacer esperar.
    if (!this.waiter && this.now() - this.seen > this.pollMs + 15_000) {
      return error('LaserPlan no está conectada. Ábrela, toca «Conectar con Claude» y vuelve a intentarlo.');
    }
    const id = random();
    const answer = new Promise((resolve) => {
      const timer = setTimeout(() => {
        this.pending.delete(id);
        this.queue = this.queue.filter((item) => item.id !== id);
        resolve(error('LaserPlan no ha respondido a tiempo. Comprueba que siga conectada.'));
      }, this.callMs);
      this.pending.set(id, (result) => {
        clearTimeout(timer);
        resolve(result);
      });
    });
    this.queue.push({ id, tool, args });
    this.deliver();
    return answer;
  }

  deliver() {
    if (!this.waiter || this.queue.length === 0) return;
    const waiter = this.waiter;
    this.waiter = null;
    waiter(this.queue.shift());
  }

  // --- La app ---

  async app(request, path) {
    if (await this.locked()) return json({ error: 'locked' }, 429);
    if (!(await same(bearer(request), this.key))) {
      await this.failed();
      return json({ error: 'unauthorized' }, 401);
    }
    this.seen = this.now();
    if (path === '/app/ping' && request.method === 'GET') return json({ ok: true });
    if (path === '/app/wait' && request.method === 'GET') {
      this.waiter?.(null); // solo escucha una app: la última
      const item = await new Promise((resolve) => {
        const finish = (value) => {
          clearTimeout(timer);
          if (this.waiter === finish) this.waiter = null;
          this.seen = this.now();
          resolve(value);
        };
        const timer = setTimeout(() => finish(null), this.pollMs);
        this.waiter = finish;
        this.deliver();
      });
      return item ? json(item) : new Response(null, { status: 204 });
    }
    if (path === '/app/result' && request.method === 'POST') {
      const text = await request.text();
      if (text.length > MAX_RESULT) return json({ error: 'too_large' }, 413);
      let body;
      try {
        body = JSON.parse(text);
      } catch {
        return json({ error: 'invalid' }, 400);
      }
      const resolve = this.pending.get(body?.id);
      if (!resolve || !Array.isArray(body.content)) return json({ error: 'unknown' }, 404);
      this.pending.delete(body.id);
      resolve({ content: body.content, isError: body.isError === true });
      return json({ ok: true });
    }
    return json({ error: 'not_found' }, 404);
  }
}
