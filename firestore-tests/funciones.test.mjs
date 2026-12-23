// Funciones de acceso contra los emuladores (Auth, Firestore y Functions). Correr desde la raíz:
//   firebase emulators:exec --only auth,firestore,functions --project demo-tortilleria "node --test firestore-tests/funciones.test.mjs"
import { test, before } from 'node:test';
import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';

const PROYECTO = 'demo-tortilleria';
const FIRESTORE = `http://${process.env.FIRESTORE_EMULATOR_HOST ?? '127.0.0.1:8080'}`;
const AUTH = `http://${process.env.FIREBASE_AUTH_EMULATOR_HOST ?? '127.0.0.1:9099'}`;
const FUNCIONES = `http://127.0.0.1:5001/${PROYECTO}/us-central1`;
const BASE = `projects/${PROYECTO}/databases/(default)/documents`;

async function json(url, cuerpo, ficha, metodo = 'POST') {
  const r = await fetch(url, {
    method: metodo,
    headers: { 'Content-Type': 'application/json', ...(ficha ? { Authorization: `Bearer ${ficha}` } : {}) },
    body: cuerpo ? JSON.stringify(cuerpo) : undefined,
  });
  return { estado: r.status, datos: await r.json().catch(() => ({})) };
}

/** Llama una función como lo hace el SDK del teléfono. */
async function llamar(nombre, data, ficha) {
  const { estado, datos } = await json(`${FUNCIONES}/${nombre}`, { data }, ficha);
  return { estado, ...datos.result, error: datos.error?.status };
}

const cuentaAuth = (accion, cuerpo) =>
  json(`${AUTH}/identitytoolkit.googleapis.com/v1/accounts:${accion}?key=prueba`, { ...cuerpo, returnSecureToken: true });
const canjear = async (token) => (await cuentaAuth('signInWithCustomToken', { token })).datos.idToken;
const leer = async (ficha, doc) => (await json(`${FIRESTORE}/v1/${BASE}/${doc}`, null, ficha, 'GET')).estado;

let dueno;
let extrano;

before(async () => {
  await fetch(`${FIRESTORE}/emulator/v1/${BASE}`, { method: 'DELETE' });
  const nuevo = async (correo) => (await cuentaAuth('signUp', { email: correo, password: 'solo-para-pruebas' })).datos;
  const d = await nuevo(`dueno-${Date.now()}@prueba.test`);
  dueno = d.idToken;
  extrano = (await nuevo(`otro-${Date.now()}@prueba.test`)).idToken;
  // Autorizado como lo haría la función, sin pasar por las reglas.
  await json(`${FIRESTORE}/v1/${BASE}/owners?documentId=${d.localId}`, { fields: {} }, 'owner');
  const alta = await json(`${FIRESTORE}/v1/${BASE}/businesses?documentId=uno`,
    { fields: { ownerUid: { stringValue: d.localId }, nombre: { stringValue: 'Uno' } } }, dueno);
  assert.equal(alta.estado, 200);
});

const invitar = (ficha = dueno) =>
  llamar('crearInvitacion', { negocio: 'uno', nombre: 'Beto', rol: 'repartidor' }, ficha);

test('solo el dueño invita', async () => {
  assert.equal((await invitar(extrano)).error, 'PERMISSION_DENIED');
  assert.equal((await invitar(null)).error, 'PERMISSION_DENIED');
});

test('canjear, entrar, fallar, bloquear y dar de baja', async () => {
  const { codigo, uid } = await invitar();
  assert.equal(codigo.length, 8);
  assert.equal((await llamar('canjearInvitacion', { codigo, pin: '123456' })).error, 'INVALID_ARGUMENT');

  const primera = await llamar('canjearInvitacion', { codigo, pin: '739104' });
  assert.equal(primera.entro, true);
  const ficha = await canjear(primera.token);
  assert.equal(await leer(ficha, `businesses/uno/users/${uid}`), 200);
  assert.equal(await leer(ficha, `businesses/uno/credentials/${uid}`), 403);
  assert.equal((await llamar('canjearInvitacion', { codigo, pin: '739104' })).entro, false); // un solo uso

  const entrar = (pin) => llamar('entrarConPin', { negocio: 'uno', uid, pin });
  assert.equal((await entrar('739104')).entro, true);
  assert.equal((await entrar('000111')).quedan, 4);
  for (let i = 0; i < 3; i++) await entrar('000111');
  assert.equal((await entrar('000111')).minutos, 5);
  assert.equal((await entrar('739104')).entro, false); // bloqueado aun con el PIN bueno

  // Cambió de teléfono: el PIN anterior ya no sirve y el código nuevo sí.
  const renovado = await llamar('renovarInvitacion', { negocio: 'uno', uid }, dueno);
  assert.equal((await entrar('739104')).entro, false);
  assert.equal((await llamar('canjearInvitacion', { codigo: renovado.codigo, pin: '905172' })).entro, true);

  assert.equal((await llamar('darDeBaja', { negocio: 'uno', uid }, ficha)).error, 'PERMISSION_DENIED');
  assert.equal((await llamar('darDeBaja', { negocio: 'uno', uid }, dueno)).listo, true);
  assert.equal((await entrar('905172')).entro, false);
  assert.equal(await leer(ficha, 'businesses/uno'), 403); // la sesión abierta ya no lee nada del negocio
});

test('el corte lo calcula el servidor con la carga y la ruta, y una sola vez', async () => {
  const persona = async (nombre, rol) => {
    const { codigo } = await llamar('crearInvitacion', { negocio: 'uno', nombre, rol }, dueno);
    const entrada = await llamar('canjearInvitacion', { codigo, pin: '739104' });
    return { uid: entrada.uid, ficha: await canjear(entrada.token) };
  };
  const encargado = await persona('Ana', 'encargado');
  const repartidor = await persona('Beto', 'repartidor');
  const hoy = new Intl.DateTimeFormat('en-CA', { timeZone: 'America/Mexico_City' }).format(new Date());
  const escribir = async (ficha, coleccion, id, fields) =>
    assert.equal((await json(`${FIRESTORE}/v1/${BASE}/businesses/uno/${coleccion}?documentId=${id}`, { fields }, ficha)).estado, 200);
  const n = (valor) => ({ integerValue: String(valor) });
  const s = (valor) => ({ stringValue: valor });
  const corte = {
    negocio: 'uno', producidoG: 100000, sobranteInicialG: 0, sobranteFinalG: 5000, mermaG: 0, precioCentavos: 2200,
    fondo: 50000, gastos: 1000, contado: 200000, usos: [{ nombre: 'Masa', consumoG: 50000, tortillaG: 40000 }],
  };

  await escribir(encargado.ficha, 'loads', '1', { gramos: n(40000), fecha: s(hoy) });
  assert.equal((await llamar('hacerCorte', corte, repartidor.ficha)).error, 'PERMISSION_DENIED');
  assert.equal((await llamar('hacerCorte', corte, encargado.ficha)).error, 'FAILED_PRECONDITION');
  await escribir(repartidor.ficha, 'routes', 'r1', {
    driverId: s(repartidor.uid), fecha: s(hoy), devueltoG: n(3000), mermaG: n(0), efectivoCentavos: n(30000),
  });
  // Otro repartidor sacó carga: sin su cierre no hay corte.
  const otro = await persona('Caro', 'repartidor');
  await escribir(encargado.ficha, 'loads', '2', { gramos: n(1000), fecha: s(hoy), driverId: s(otro.uid) });
  assert.equal((await llamar('hacerCorte', corte, encargado.ficha)).error, 'FAILED_PRECONDITION');
  await escribir(otro.ficha, 'routes', 'r2', {
    driverId: s(otro.uid), fecha: s(hoy), devueltoG: n(1000), mermaG: n(0), efectivoCentavos: n(0),
  });
  assert.equal((await llamar('hacerCorte', corte, encargado.ficha)).listo, true);
  assert.equal((await llamar('hacerCorte', corte, encargado.ficha)).error, 'ALREADY_EXISTS');

  const { datos } = await json(`${FIRESTORE}/v1/${BASE}/businesses/uno/cashCuts/${hoy}`, null, encargado.ficha, 'GET');
  // 100 - 40 + 3 - 5 = 58 kg a $22 = $1,276; más $500 de fondo y $300 de ruta, menos $10 de gastos.
  assert.equal(datos.fields.mostradorG.integerValue, '58000');
  assert.equal(datos.fields.esperado.integerValue, String(127600 + 50000 + 30000 - 1000));
});

test('abrir un negocio pide un código de activación que sirve una vez (RF-01)', async () => {
  const nuevo = async () => (await cuentaAuth('signUp', { email: `n${Math.random()}@prueba.test`, password: 'solo-para-pruebas' })).datos;
  const [ana, beto] = [await nuevo(), await nuevo()];
  const abrir = async (p) => (await json(`${FIRESTORE}/v1/${BASE}/businesses?documentId=tort-${p.localId}`,
    { fields: { ownerUid: { stringValue: p.localId }, nombre: { stringValue: 'T' } } }, p.idToken)).estado;

  assert.equal(await abrir(ana), 403);
  assert.equal((await llamar('activarDueno', { codigo: '' }, ana.idToken)).falta, true);
  await json(`${FIRESTORE}/v1/${BASE}/activaciones?documentId=ABC123`, { fields: {} }, 'owner');
  assert.equal((await llamar('activarDueno', { codigo: 'abc-123' }, ana.idToken)).entro, true);
  assert.equal(await abrir(ana), 200);
  assert.equal((await llamar('activarDueno', { codigo: 'ABC123' }, beto.idToken)).entro, false);
  assert.equal(await abrir(beto), 403);
});

test('el código dice de quién es y vence (RF-02)', async () => {
  const { codigo } = await invitar();
  assert.equal((await llamar('verInvitacion', { codigo })).nombre, 'Beto');
  const huella = createHash('sha256').update(codigo).digest('hex');
  await json(`${FIRESTORE}/v1/${BASE}/invitations/${huella}?updateMask.fieldPaths=vence`,
    { fields: { vence: { integerValue: '1' } } }, 'owner', 'PATCH');
  assert.equal((await llamar('verInvitacion', { codigo })).entro, false);
  assert.equal((await llamar('canjearInvitacion', { codigo, pin: '739104' })).entro, false);
});

// Va al final: deja bloqueada esta dirección.
test('adivinar códigos se bloquea', async () => {
  const { codigo } = await invitar();
  for (let i = 0; i < 5; i++) await llamar('canjearInvitacion', { codigo: 'NOEXISTE', pin: '739104' });
  assert.equal((await llamar('canjearInvitacion', { codigo, pin: '739104' })).minutos, 5);
});
