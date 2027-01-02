// Entrada en Cloudflare: todo va a un único objeto duradero, que guarda los permisos y
// junta las consultas de Claude con la app que espera.
import { Servidor } from './buzon.js';

export class Buzon {
  constructor(state, env) {
    this.server = new Servidor(env.LASERPLAN_CLAVE, state.storage);
  }

  fetch(request) {
    return this.server.fetch(request);
  }
}

export default {
  fetch(request, env) {
    return env.BUZON.get(env.BUZON.idFromName('laserplan')).fetch(request);
  },
};
