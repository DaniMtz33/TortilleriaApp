// Reglas de acceso (sección 15), contra el emulador de Firestore. No usa dependencias.
// Correr desde la raíz del proyecto:
//   firebase emulators:exec --only firestore --project demo-tortilleria "node --test firestore-tests/reglas.test.mjs"
import { test, before } from 'node:test';
import assert from 'node:assert/strict';

const PROYECTO = 'demo-tortilleria';
const HOST = `http://${process.env.FIRESTORE_EMULATOR_HOST ?? '127.0.0.1:8080'}`;
const BASE = `projects/${PROYECTO}/databases/(default)/documents`;

const b64 = (o) => Buffer.from(JSON.stringify(o)).toString('base64url');

/** Ficha sin firma: el emulador la acepta. `negocio` es lo que pondrá la Cloud Function. */
function ficha(uid, negocio) {
  const ahora = Math.floor(Date.now() / 1000);
  const carga = {
    sub: uid, user_id: uid, aud: PROYECTO, iss: `https://securetoken.google.com/${PROYECTO}`,
    iat: ahora, exp: ahora + 3600, firebase: { sign_in_provider: 'custom' },
    ...(negocio ? { negocio } : {}),
  };
  return `${b64({ alg: 'none', typ: 'JWT' })}.${b64(carga)}.`;
}

function valor(v) {
  if (typeof v === 'string') return { stringValue: v };
  if (typeof v === 'boolean') return { booleanValue: v };
  if (Number.isInteger(v)) return { integerValue: String(v) };
  if (Array.isArray(v)) return { arrayValue: { values: v.map(valor) } };
  return { mapValue: { fields: campos(v) } };
}
const campos = (o) => Object.fromEntries(Object.entries(o).map(([k, v]) => [k, valor(v)]));

async function pedir(quien, metodo, ruta, cuerpo) {
  const cabeceras = { 'Content-Type': 'application/json' };
  if (quien === 'admin') cabeceras.Authorization = 'Bearer owner';
  else if (quien) cabeceras.Authorization = `Bearer ${ficha(quien.uid, quien.negocio)}`;
  const r = await fetch(`${HOST}/v1/${ruta}`, {
    method: metodo, headers: cabeceras, body: cuerpo ? JSON.stringify(cuerpo) : undefined,
  });
  return r.status;
}

const leer = (quien, doc) => pedir(quien, 'GET', `${BASE}/${doc}`);
const borrar = (quien, doc) => pedir(quien, 'DELETE', `${BASE}/${doc}`);
const crear = (quien, coleccion, id, datos) =>
  pedir(quien, 'POST', `${BASE}/${coleccion}?documentId=${id}`, { fields: campos(datos) });
const cambiar = (quien, doc, datos) => {
  const mascara = Object.keys(datos).map((k) => `updateMask.fieldPaths=${k}`).join('&');
  return pedir(quien, 'PATCH', `${BASE}/${doc}?${mascara}&currentDocument.exists=true`, { fields: campos(datos) });
};
/** Crea con la hora del servidor en el campo indicado. */
const crearConHora = (quien, doc, datos, campo) =>
  pedir(quien, 'POST', `${BASE}:commit`, {
    writes: [{
      update: { name: `${BASE}/${doc}`, fields: campos(datos) },
      updateTransforms: [{ fieldPath: campo, setToServerValue: 'REQUEST_TIME' }],
      currentDocument: { exists: false },
    }],
  });

const SI = 200;
const NO = 403;
const N = 'businesses/uno';
const dueno = { uid: 'duenoUno' };
const otroDueno = { uid: 'duenoDos' };
const encargado = { uid: 'enc', negocio: 'uno' };
const repartidor = { uid: 'rep', negocio: 'uno' };
const tienda = { uid: 'tie', negocio: 'uno' };
const baja = { uid: 'baja', negocio: 'uno' };
const ajeno = { uid: 'ajeno', negocio: 'dos' };

before(async () => {
  await fetch(`${HOST}/emulator/v1/${BASE}`, { method: 'DELETE' });
  const siembra = [
    ['businesses', 'uno', { ownerUid: 'duenoUno', nombre: 'Uno' }],
    ['businesses', 'dos', { ownerUid: 'duenoDos', nombre: 'Dos' }],
    [`${N}/users`, 'enc', { rol: 'encargado', activo: true }],
    [`${N}/users`, 'rep', { rol: 'repartidor', activo: true }],
    [`${N}/users`, 'tie', { rol: 'tienda', activo: true, tienda: 't1' }],
    [`${N}/users`, 'baja', { rol: 'repartidor', activo: false }],
    ['businesses/dos/users', 'ajeno', { rol: 'repartidor', activo: true }],
    [`${N}/stores`, 't1', { nombre: 'La Esquina' }],
    [`${N}/stores`, 't2', { nombre: 'Doña Mari' }],
    [`${N}/deliveries`, 'e1', { storeId: 't1', gramos: 15000, estadoConfirmacion: 'pendiente' }],
    [`${N}/deliveries`, 'e2', { storeId: 't2', gramos: 9000, estadoConfirmacion: 'pendiente' }],
    [`${N}/cashCuts`, 'c1', { diferencia: -4600 }],
    [`${N}/credentials`, 'enc', { huella: 'x' }],
  ];
  for (const [col, id, datos] of siembra) assert.equal(await crear('admin', col, id, datos), SI);
});

test('un negocio no puede leer ni escribir en otro', async () => {
  for (const quien of [otroDueno, ajeno, null]) {
    assert.equal(await leer(quien, N), NO);
    assert.equal(await leer(quien, `${N}/stores/t1`), NO);
    assert.equal(await leer(quien, `${N}/deliveries/e1`), NO);
  }
  assert.equal(await crear(ajeno, `${N}/expenses`, 'x', { userId: 'ajeno', centavos: 100 }), NO);
});

test('nadie lee el PIN, ni el dueño', async () => {
  assert.equal(await leer(dueno, `${N}/credentials/enc`), NO);
  assert.equal(await leer(encargado, `${N}/credentials/enc`), NO);
});

test('una baja deja de entrar al momento (RF-03)', async () => {
  assert.equal(await leer(repartidor, `${N}/stores/t1`), SI);
  assert.equal(await leer(baja, `${N}/stores/t1`), NO);
});

test('solo el dueño da de alta personal y tiendas, y nadie se sube de rol', async () => {
  for (const quien of [encargado, repartidor, tienda]) {
    assert.equal(await crear(quien, `${N}/stores`, `s-${quien.uid}`, { nombre: 'Falsa' }), NO);
  }
  assert.equal(await cambiar(repartidor, `${N}/users/rep`, { rol: 'encargado' }), NO);
  assert.equal(await crear(dueno, `${N}/users`, 'nuevo', { rol: 'encargado', activo: true }), SI);
  assert.equal(await crear(dueno, `${N}/users`, 'malo', { rol: 'dueno', activo: true }), NO);
});

test('la tienda solo ve lo suyo y contesta una vez', async () => {
  assert.equal(await leer(tienda, `${N}/stores/t1`), SI);
  assert.equal(await leer(tienda, `${N}/stores/t2`), NO);
  assert.equal(await leer(tienda, `${N}/deliveries/e2`), NO);
  assert.equal(await leer(tienda, `${N}/cashCuts/c1`), NO);
  assert.equal(await cambiar(tienda, `${N}/deliveries/e1`, { gramos: 1 }), NO);
  assert.equal(await cambiar(tienda, `${N}/deliveries/e1`, { estadoConfirmacion: 'confirmada' }), SI);
  assert.equal(await cambiar(tienda, `${N}/deliveries/e1`, { estadoConfirmacion: 'con_diferencia' }), NO);
});

test('entregas: solo el repartidor, y nada se borra', async () => {
  const entrega = { storeId: 't1', driverId: 'rep', gramos: 10000, precioCentavos: 2000, estadoConfirmacion: 'pendiente' };
  assert.equal(await crear(encargado, `${N}/deliveries`, 'e3', entrega), NO);
  assert.equal(await crear(repartidor, `${N}/deliveries`, 'e3', { ...entrega, gramos: -5 }), NO);
  assert.equal(await crear(repartidor, `${N}/deliveries`, 'e3', entrega), SI);
  // Una visita en la que solo regresa tortilla también se anota.
  assert.equal(await crear(repartidor, `${N}/deliveries`, 'e4', { ...entrega, gramos: 0, devueltoG: 2000 }), SI);
  assert.equal(await crear(repartidor, `${N}/deliveries`, 'e5', { ...entrega, gramos: 0, devueltoG: 0 }), NO);
  assert.equal(await borrar(dueno, `${N}/deliveries/e3`), NO);
  assert.equal(await borrar(repartidor, `${N}/deliveries/e3`), NO);
});

test('una transferencia no se confirma sola', async () => {
  const pago = { storeId: 't1', centavos: 5000, metodo: 'transferencia', registradoPor: 'rep' };
  assert.equal(await crear(repartidor, `${N}/payments`, 'p1', { ...pago, estado: 'confirmado' }), NO);
  assert.equal(await crear(repartidor, `${N}/payments`, 'p1', { ...pago, estado: 'por_verificar' }), SI);
  assert.equal(await cambiar(repartidor, `${N}/payments/p1`, { estado: 'confirmado' }), NO);
  assert.equal(await cambiar(tienda, `${N}/payments/p1`, { estado: 'confirmado' }), NO);
  assert.equal(await cambiar(dueno, `${N}/payments/p1`, { estado: 'confirmado' }), SI);
});

test('la carga la pone el encargado y la confirma el repartidor', async () => {
  assert.equal(await crear(repartidor, `${N}/loads`, 'l1', { gramos: 40000 }), NO);
  assert.equal(await crear(encargado, `${N}/loads`, 'l1', { gramos: 40000 }), SI);
  assert.equal(await cambiar(repartidor, `${N}/loads/l1`, { gramos: 50000 }), NO);
  assert.equal(await cambiar(repartidor, `${N}/loads/l1`, { confirmadaPor: 'rep' }), SI);
});

test('una carga solo se corrige con una solicitud aprobada', async () => {
  assert.equal(await crear(encargado, `${N}/loads`, 'l2', { gramos: 40000 }), SI);
  const pedido = { loadId: 'l2', anteriorG: 40000, nuevoG: 35000, motivo: 'conté mal', estado: 'pendiente', userId: 'enc' };
  assert.equal(await crear(repartidor, `${N}/changeRequests`, 's1', { ...pedido, userId: 'rep' }), NO);
  assert.equal(await crear(encargado, `${N}/changeRequests`, 's1', pedido), SI);
  assert.equal(await cambiar(encargado, `${N}/changeRequests/s1`, { estado: 'aprobada' }), NO);
  assert.equal(await cambiar(dueno, `${N}/loads/l2`, { gramos: 35000, correccionId: 's1' }), NO); // sin contestar

  const corregir = (gramos) => pedir(dueno, 'POST', `${BASE}:commit`, {
    writes: [
      {
        update: { name: `${BASE}/${N}/changeRequests/s1`, fields: campos({ estado: 'aprobada' }) },
        updateMask: { fieldPaths: ['estado'] },
      },
      {
        update: { name: `${BASE}/${N}/loads/l2`, fields: campos({ gramos, correccionId: 's1' }) },
        updateMask: { fieldPaths: ['gramos', 'correccionId', 'confirmadaPor'] },
      },
    ],
  });
  assert.equal(await corregir(1000), NO); // otra cantidad que la pedida
  assert.equal(await corregir(35000), SI);
  assert.equal(await cambiar(dueno, `${N}/changeRequests/s1`, { estado: 'rechazada' }), NO);
});

test('la ruta se cierra una vez y solo la propia', async () => {
  const cierre = { driverId: 'rep', devueltoG: 2000, mermaG: 0, efectivoCentavos: 30000 };
  assert.equal(await crear(encargado, `${N}/routes`, 'r1', cierre), NO);
  assert.equal(await crear(repartidor, `${N}/routes`, 'r1', { ...cierre, devueltoG: -1 }), NO);
  assert.equal(await crear(repartidor, `${N}/routes`, 'r1', cierre), SI);
  assert.equal(await cambiar(repartidor, `${N}/routes/r1`, { efectivoCentavos: 0 }), NO);
  assert.equal(await leer(encargado, `${N}/routes/r1`), SI);
});

test('insumos: se cuenta una vez y solo el dueño corrige', async () => {
  const mov = { insumoId: 'masa', tipo: 'conteo', gramos: 100000, fecha: '2026-12-14', userId: 'enc' };
  const id = 'conteo_2026-12-14_masa';
  assert.equal(await crear(repartidor, `${N}/supplyMovements`, id, { ...mov, userId: 'rep' }), NO);
  assert.equal(await crear(encargado, `${N}/supplyMovements`, 'otro', mov), NO);
  assert.equal(await crear(encargado, `${N}/supplyMovements`, id, mov), SI);
  assert.equal(await cambiar(encargado, `${N}/supplyMovements/${id}`, { gramos: 1 }), NO);
  assert.equal(await crear(encargado, `${N}/supplyMovements`, 'c1', { ...mov, tipo: 'correccion' }), NO);
  assert.equal(await crear(dueno, `${N}/supplyMovements`, 'c1', { ...mov, tipo: 'correccion', userId: 'duenoUno' }), SI);
});

test('rendimientos y precio son del dueño; el fondo, del encargado', async () => {
  assert.equal(await crear(encargado, `${N}/config`, 'tortilleria', { precioMostrador: 100 }), NO);
  assert.equal(await crear(dueno, `${N}/config`, 'tortilleria', { precioMostrador: 2200 }), SI);
  assert.equal(await leer(encargado, `${N}/config/tortilleria`), SI);
  assert.equal(await crear(repartidor, `${N}/days`, '2026-12-14', { fondo: 1 }), NO);
  assert.equal(await crear(encargado, `${N}/days`, '2026-12-14', { fondo: 50000 }), SI);
  await crear('admin', `${N}/cashCuts`, '2026-12-14', { diferencia: 0 });
  assert.equal(await cambiar(encargado, `${N}/days/2026-12-14`, { fondo: 1 }), NO);
});

test('el encargado ve lo que salió de la caja, no los demás gastos', async () => {
  const gasto = (id, deCaja) => crear(dueno, `${N}/expenses`, id, { userId: 'duenoUno', centavos: 100, deCaja });
  assert.equal(await gasto('g1', true), SI);
  assert.equal(await gasto('g2', false), SI);
  assert.equal(await leer(encargado, `${N}/expenses/g1`), SI);
  assert.equal(await leer(encargado, `${N}/expenses/g2`), NO);
  assert.equal(await leer(repartidor, `${N}/expenses/g1`), NO);
});

test('el repartidor pide cambios de su carga y solo ve los suyos', async () => {
  const pedido = { loadId: 'l1', anteriorG: 40000, nuevoG: 38000, motivo: 'faltó', estado: 'pendiente', userId: 'rep' };
  assert.equal(await crear(repartidor, `${N}/changeRequests`, 'p-rep', pedido), NO); // sin decir quién es
  assert.equal(await crear(repartidor, `${N}/changeRequests`, 'p-rep', { ...pedido, porRepartidor: true }), SI);
  assert.equal(await crear(repartidor, `${N}/changeRequests`, 'p-ins', { ...pedido, porRepartidor: true, insumoId: 'masa' }), NO);
  assert.equal(await cambiar(repartidor, `${N}/changeRequests/p-rep`, { estado: 'aprobada' }), NO);
  assert.equal(await leer(repartidor, `${N}/changeRequests/p-rep`), SI);
  assert.equal(await leer(repartidor, `${N}/changeRequests/s1`), NO);
});

test('en el molino cada rol anota solo lo suyo', async () => {
  const ev = (tipo, userId, clienteId = '') => ({ tipo, userId, clienteId, datos: {} });
  assert.equal(await crear(repartidor, `${N}/molinoEvents`, 'm1', ev('dejar', 'rep', 't1')), SI);
  assert.equal(await crear(repartidor, `${N}/molinoEvents`, 'm2', ev('precioCliente', 'rep', 't1')), NO);
  assert.equal(await crear(tienda, `${N}/molinoEvents`, 'm3', ev('confirmarEntrega', 'tie', 't1')), SI);
  assert.equal(await crear(tienda, `${N}/molinoEvents`, 'm4', ev('confirmarEntrega', 'tie', 't2')), NO);
  assert.equal(await crear(tienda, `${N}/molinoEvents`, 'm5', ev('dejar', 'tie', 't1')), NO);
  assert.equal(await leer(tienda, `${N}/molinoEvents/m1`), SI);
  assert.equal(await cambiar(repartidor, `${N}/molinoEvents/m1`, { tipo: 'corte' }), NO);
});

test('la jornada lleva la hora del servidor y es de cada quien', async () => {
  assert.equal(await crear(encargado, `${N}/shifts`, 'j0', { userId: 'enc', horaServidor: 'ayer' }), NO);
  assert.equal(await crearConHora(encargado, `${N}/shifts/j1`, { userId: 'rep' }, 'horaServidor'), NO);
  assert.equal(await crearConHora(encargado, `${N}/shifts/j1`, { userId: 'enc' }, 'horaServidor'), SI);
  assert.equal(await leer(repartidor, `${N}/shifts/j1`), NO);
  assert.equal(await leer(dueno, `${N}/shifts/j1`), SI);
});

test('la tienda cambia o cancela solo sus pedidos (RF-41)', async () => {
  const pedido = (storeId) => ({ storeId, gramos: 10000, fecha: '2030-01-02', hora: '9:00', userId: 'x' });
  assert.equal(await crear('admin', `${N}/orders`, 'p1', pedido('t1')), SI);
  assert.equal(await crear('admin', `${N}/orders`, 'p2', pedido('t2')), SI);
  assert.equal(await cambiar(tienda, `${N}/orders/p1`, { gramos: 15000 }), SI);
  assert.equal(await cambiar(tienda, `${N}/orders/p2`, { gramos: 15000 }), NO);
  assert.equal(await cambiar(tienda, `${N}/orders/p1`, { storeId: 't2' }), NO);
  assert.equal(await cambiar(tienda, `${N}/orders/p1`, { gramos: 0 }), NO);
  assert.equal(await cambiar(tienda, `${N}/orders/p1`, { cancelado: true }), SI);
  assert.equal(await cambiar(tienda, `${N}/orders/p1`, { cancelado: false }), NO);
});

test('cada quien registra solo su teléfono y nadie los lee', async () => {
  assert.equal(await crear(tienda, `${N}/devices`, 'tel1', { userId: 'tie' }), SI);
  assert.equal(await crear(tienda, `${N}/devices`, 'tel2', { userId: 'rep' }), NO);
  assert.equal(await crear(ajeno, `${N}/devices`, 'tel3', { userId: 'ajeno' }), NO);
  assert.equal(await leer(dueno, `${N}/devices/tel1`), NO);
  assert.equal(await borrar(repartidor, `${N}/devices/tel1`), NO);
  assert.equal(await borrar(tienda, `${N}/devices/tel1`), SI);
});

test('el corte y la bitácora no se escriben desde el teléfono', async () => {
  for (const quien of [dueno, encargado]) {
    assert.equal(await crear(quien, `${N}/cashCuts`, `c-${quien.uid}`, { diferencia: 0 }), NO);
    assert.equal(await crear(quien, `${N}/auditLog`, `a-${quien.uid}`, { que: 'x' }), NO);
  }
  assert.equal(await cambiar(dueno, `${N}/cashCuts/c1`, { diferencia: 0 }), NO);
});

test('solo el dueño corrige los datos de una tortillería cliente y el nombre del negocio (RF-41)', async () => {
  const evento = (uid) => ({ userId: uid, tipo: 'editarCliente', datos: { nombre: 'Otro nombre' } });
  assert.equal(await crear(repartidor, `${N}/molinoEvents`, 'ed1', evento('rep')), NO);
  assert.equal(await crear(dueno, `${N}/molinoEvents`, 'ed2', evento(dueno.uid)), SI);
  assert.equal(await cambiar(repartidor, N, { nombre: 'Falsa' }), NO);
  assert.equal(await cambiar(dueno, N, { nombre: 'La Esperanza' }), SI);
});

test('solo el dueño corrige el nombre de su personal', async () => {
  assert.equal(await cambiar(repartidor, `${N}/users/enc`, { nombre: 'Otro' }), NO);
  assert.equal(await cambiar(dueno, `${N}/users/enc`, { nombre: 'Nombre corregido' }), SI);
});

test('solo el dueño elimina a alguien de su lista', async () => {
  assert.equal(await cambiar(repartidor, `${N}/users/enc`, { eliminado: true }), NO);
  assert.equal(await cambiar(dueno, `${N}/users/enc`, { eliminado: true }), SI);
});

test('cada repartidor confirma solo sus cargas y el encargado ve quiénes reparten', async () => {
  assert.equal(await crear(encargado, `${N}/loads`, 'suya', { gramos: 1000, driverId: 'rep' }), SI);
  assert.equal(await crear(encargado, `${N}/loads`, 'ajena', { gramos: 1000, driverId: 'otro' }), SI);
  assert.equal(await cambiar(repartidor, `${N}/loads/ajena`, { confirmadaPor: 'rep' }), NO);
  assert.equal(await cambiar(repartidor, `${N}/loads/suya`, { confirmadaPor: 'rep' }), SI);
});
