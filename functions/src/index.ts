/**
 * Acceso de personal y tiendas (especificación, sección 5): código de invitación de un solo uso y PIN.
 * El PIN se revisa aquí, con la hora del servidor; el teléfono solo recibe una ficha de Firebase.
 */
import { initializeApp } from 'firebase-admin/app';
import { getAuth } from 'firebase-admin/auth';
import { DocumentSnapshot, FieldValue, getFirestore } from 'firebase-admin/firestore';
import { setGlobalOptions } from 'firebase-functions/v2';
import { CallableRequest, HttpsError, onCall } from 'firebase-functions/v2/https';
import { CASTIGO_MS, INTENTOS, codigoNuevo, guardarPin, huellaDe, pinCorrecto, pinValido } from './pin.js';

initializeApp();
// Tope de instancias para que un abuso no dispare el cobro.
setGlobalOptions({ maxInstances: 5 });

const db = () => getFirestore();
const ROLES = ['encargado', 'repartidor', 'tienda'];
/** Lo que dura sin usarse un código de invitación. */
const VIGENCIA_MS = 7 * 24 * 60 * 60_000;

/** Texto corto y sin diagonales, para que sirva como parte de una ruta. */
function texto(valor: unknown, campo: string, maximo = 80): string {
  if (typeof valor !== 'string' || !valor.trim() || valor.length > maximo || valor.includes('/')) {
    throw new HttpsError('invalid-argument', `Falta o no sirve: ${campo}.`);
  }
  return valor.trim();
}

async function exigirDueno(pedido: CallableRequest, negocio: string) {
  const doc = await db().doc(`businesses/${negocio}`).get();
  if (!pedido.auth || doc.get('ownerUid') !== pedido.auth.uid) {
    throw new HttpsError('permission-denied', 'Solo el dueño puede hacer esto.');
  }
}

const usuario = (negocio: string, uid: string) => db().doc(`businesses/${negocio}/users/${uid}`);
const credencial = (negocio: string, uid: string) => db().doc(`businesses/${negocio}/credentials/${uid}`);

async function invitacionPara(negocio: string, uid: string) {
  const codigo = codigoNuevo();
  await db().doc(`invitations/${huellaDe(codigo)}`).set({ negocio, uid, vence: Date.now() + VIGENCIA_MS });
  return codigo;
}

/** Deja sin efecto códigos pendientes, PIN y sesiones abiertas (RF-03). */
async function quitarAcceso(negocio: string, uid: string) {
  const pendientes = await db().collection('invitations').where('uid', '==', uid).get();
  await Promise.all([
    ...pendientes.docs.filter((d) => d.get('negocio') === negocio).map((d) => d.ref.delete()),
    credencial(negocio, uid).delete(),
  ]);
  await getAuth().revokeRefreshTokens(uid).catch((error) => {
    if (error.code !== 'auth/user-not-found') throw error; // todavía no había entrado nunca
  });
}

async function usuarioDe(negocio: string, uid: string) {
  const doc = await usuario(negocio, uid).get();
  if (!doc.exists) throw new HttpsError('not-found', 'No existe esa persona.');
  return doc;
}

export const crearInvitacion = onCall(async (pedido) => {
  const negocio = texto(pedido.data?.negocio, 'negocio');
  await exigirDueno(pedido, negocio);
  const nombre = texto(pedido.data?.nombre, 'nombre');
  const rol = texto(pedido.data?.rol, 'rol');
  if (!ROLES.includes(rol)) throw new HttpsError('invalid-argument', 'Ese rol no existe.');
  const extra = rol === 'tienda' ? { tienda: texto(pedido.data?.tienda, 'tienda') } : {};
  const ref = db().collection(`businesses/${negocio}/users`).doc();
  await ref.set({ nombre, rol, activo: true, ...extra });
  return { uid: ref.id, codigo: await invitacionPara(negocio, ref.id) };
});

export const renovarInvitacion = onCall(async (pedido) => {
  const negocio = texto(pedido.data?.negocio, 'negocio');
  await exigirDueno(pedido, negocio);
  const uid = texto(pedido.data?.uid, 'uid', 128);
  await usuarioDe(negocio, uid);
  await quitarAcceso(negocio, uid);
  await usuario(negocio, uid).update({ activo: true });
  return { codigo: await invitacionPara(negocio, uid) };
});

export const darDeBaja = onCall(async (pedido) => {
  const negocio = texto(pedido.data?.negocio, 'negocio');
  await exigirDueno(pedido, negocio);
  const uid = texto(pedido.data?.uid, 'uid', 128);
  await usuarioDe(negocio, uid);
  await usuario(negocio, uid).update({ activo: false });
  await quitarAcceso(negocio, uid);
  return { listo: true };
});

type Resultado = { entro: true } | { entro: false; quedan: number } | { entro: false; minutos: number };

const minutos = (hasta: number, ahora: number) => Math.ceil((hasta - ahora) / 60_000);

/** Cuenta un intento fallido; al quinto bloquea y vuelve a empezar la cuenta. */
function castigo(fallos: number) {
  const bloquea = fallos + 1 >= INTENTOS;
  return {
    cambios: { fallos: bloquea ? 0 : fallos + 1, bloqueadoHasta: bloquea ? Date.now() + CASTIGO_MS : 0 },
    resultado: (bloquea
      ? { entro: false, minutos: CASTIGO_MS / 60_000 }
      : { entro: false, quedan: INTENTOS - fallos - 1 }) as Resultado,
  };
}

async function responder(resultado: Resultado, negocio: string, uid: string) {
  if (!resultado.entro) return resultado;
  return { ...resultado, negocio, uid, token: await getAuth().createCustomToken(uid, { negocio }) };
}

/** Las invitaciones de antes no traen fecha y siguen sirviendo. */
const vigente = (inv: DocumentSnapshot, ahora: number) => inv.exists && !(ahora > (inv.get('vence') ?? Infinity));

/** Dice de quién es un código, para preguntar "¿Eres Ana?" antes de gastarlo. */
export const verInvitacion = onCall(async (pedido) => {
  const codigo = texto(pedido.data?.codigo, 'código').toUpperCase();
  const invitacion = db().doc(`invitations/${huellaDe(codigo)}`);
  const intentos = db().doc(`attempts/${huellaDe(pedido.rawRequest.ip ?? 'sin-ip')}`);
  return db().runTransaction(async (tx) => {
    const [previos, inv] = await Promise.all([tx.get(intentos), tx.get(invitacion)]);
    const ahora = Date.now();
    const hasta = previos.get('bloqueadoHasta') ?? 0;
    if (ahora < hasta) return { entro: false, minutos: minutos(hasta, ahora) };
    if (!vigente(inv, ahora)) {
      const falla = castigo(previos.get('fallos') ?? 0);
      tx.set(intentos, falla.cambios);
      return falla.resultado;
    }
    const persona = await tx.get(usuario(inv.get('negocio'), inv.get('uid')));
    return { entro: true, nombre: (persona.get('nombre') ?? '') as string };
  });
});

/**
 * Autoriza a una cuenta de dueño a abrir negocios. El código lo crea a mano quien administra el
 * servicio (colección activaciones, el código es el nombre del documento) y sirve una sola vez.
 * Quien ya tenía un negocio queda autorizado sin código.
 */
export const activarDueno = onCall(async (pedido) => {
  if (!pedido.auth || pedido.auth.token.negocio) {
    throw new HttpsError('permission-denied', 'Entra con tu correo y contraseña.');
  }
  const uid = pedido.auth.uid;
  const codigo = String(pedido.data?.codigo ?? '').toUpperCase().replace(/[^A-Z0-9]/g, '').slice(0, 40);
  const autorizado = db().doc(`owners/${uid}`);
  const intentos = db().doc(`attempts/${huellaDe(`dueno-${uid}`)}`);
  return db().runTransaction(async (tx) => {
    const [ya, tortilleria, molino, previos] = await Promise.all([
      tx.get(autorizado),
      tx.get(db().doc(`businesses/tort-${uid}`)),
      tx.get(db().doc(`businesses/molino-${uid}`)),
      tx.get(intentos),
    ]);
    if (ya.exists) return { entro: true };
    if (tortilleria.exists || molino.exists) {
      tx.set(autorizado, { desde: FieldValue.serverTimestamp() });
      return { entro: true };
    }
    if (!codigo) return { entro: false, falta: true };
    const ahora = Date.now();
    const hasta = previos.get('bloqueadoHasta') ?? 0;
    if (ahora < hasta) return { entro: false, minutos: minutos(hasta, ahora) };
    const activacion = db().doc(`activaciones/${codigo}`);
    const guardada = await tx.get(activacion);
    if (!guardada.exists || guardada.get('usadoPor')) {
      const falla = castigo(previos.get('fallos') ?? 0);
      tx.set(intentos, falla.cambios);
      return falla.resultado;
    }
    tx.update(activacion, { usadoPor: pedido.auth!.token.email ?? uid, usadoEl: FieldValue.serverTimestamp() });
    tx.set(autorizado, { codigo, desde: FieldValue.serverTimestamp() });
    tx.delete(intentos);
    return { entro: true };
  });
});

export const canjearInvitacion = onCall(async (pedido) => {
  const codigo = texto(pedido.data?.codigo, 'código').toUpperCase();
  const pin = pedido.data?.pin;
  if (!pinValido(pin)) throw new HttpsError('invalid-argument', 'Ese PIN no sirve.');
  const invitacion = db().doc(`invitations/${huellaDe(codigo)}`);
  // Quien adivina códigos no tiene cuenta todavía: se le cuenta por dirección.
  const intentos = db().doc(`attempts/${huellaDe(pedido.rawRequest.ip ?? 'sin-ip')}`);

  const { resultado, negocio, uid } = await db().runTransaction(async (tx) => {
    const [previos, inv] = await Promise.all([tx.get(intentos), tx.get(invitacion)]);
    const ahora = Date.now();
    const hasta = previos.get('bloqueadoHasta') ?? 0;
    if (ahora < hasta) {
      return { resultado: { entro: false, minutos: minutos(hasta, ahora) } as Resultado, negocio: '', uid: '' };
    }
    if (!vigente(inv, ahora)) {
      const falla = castigo(previos.get('fallos') ?? 0);
      tx.set(intentos, falla.cambios);
      return { resultado: falla.resultado, negocio: '', uid: '' };
    }
    const de = { negocio: inv.get('negocio') as string, uid: inv.get('uid') as string };
    tx.set(credencial(de.negocio, de.uid), { ...guardarPin(pin), fallos: 0, bloqueadoHasta: 0 });
    tx.delete(invitacion);
    tx.delete(intentos);
    return { resultado: { entro: true } as Resultado, ...de };
  });
  return responder(resultado, negocio, uid);
});

export const entrarConPin = onCall(async (pedido) => {
  const negocio = texto(pedido.data?.negocio, 'negocio');
  const uid = texto(pedido.data?.uid, 'uid', 128);
  const pin = texto(pedido.data?.pin, 'PIN', 12);

  const resultado = await db().runTransaction(async (tx): Promise<Resultado> => {
    const [persona, guardada] = await Promise.all([
      tx.get(usuario(negocio, uid)),
      tx.get(credencial(negocio, uid)),
    ]);
    // La misma respuesta si no existe, está de baja o no tiene PIN.
    if (persona.get('activo') !== true || !guardada.exists) return { entro: false, quedan: 0 };
    const ahora = Date.now();
    const hasta = guardada.get('bloqueadoHasta') ?? 0;
    if (ahora < hasta) return { entro: false, minutos: minutos(hasta, ahora) };
    if (pinCorrecto(pin, guardada.get('sal'), guardada.get('huella'))) {
      tx.update(guardada.ref, { fallos: 0, bloqueadoHasta: 0 });
      return { entro: true };
    }
    const falla = castigo(guardada.get('fallos') ?? 0);
    tx.update(guardada.ref, falla.cambios);
    return falla.resultado;
  });
  return responder(resultado, negocio, uid);
});

/** Entero de gramos o centavos, sin negativos. */
function entero(valor: unknown, campo: string): number {
  if (typeof valor !== 'number' || !Number.isSafeInteger(valor) || valor < 0 || valor > 1e11) {
    throw new HttpsError('invalid-argument', `Falta o no sirve: ${campo}.`);
  }
  return valor;
}

const enMexico = (opciones: Intl.DateTimeFormatOptions) =>
  new Intl.DateTimeFormat('en-CA', { timeZone: 'America/Mexico_City', ...opciones }).format(new Date());

/**
 * Corte del día (RF-11 y RF-12). La carga y el cierre de ruta se leen del servidor, con su fecha y hora,
 * y se guarda una sola vez. Insumos, fondo y gastos todavía los manda el teléfono.
 */
export const hacerCorte = onCall(async (pedido) => {
  const negocio = texto(pedido.data?.negocio, 'negocio');
  const persona = pedido.auth ? await usuario(negocio, pedido.auth.uid).get() : null;
  if (pedido.auth?.token.negocio !== negocio || persona?.get('activo') !== true || persona.get('rol') !== 'encargado') {
    throw new HttpsError('permission-denied', 'Solo el encargado hace el corte.');
  }
  const d = pedido.data;
  const de = (campo: string) => entero(d?.[campo], campo);
  const producidoG = de('producidoG');
  const sobranteInicialG = de('sobranteInicialG');
  const sobranteFinalG = de('sobranteFinalG');
  const mermaG = de('mermaG');
  const precioCentavos = de('precioCentavos');
  const fondo = de('fondo');
  const gastos = de('gastos');
  const contado = de('contado');
  if (!Array.isArray(d?.usos) || d.usos.length > 10) throw new HttpsError('invalid-argument', 'Faltan los insumos.');
  const usos = d.usos.map((u: Record<string, unknown>) => ({
    nombre: texto(u?.nombre, 'insumo'),
    consumoG: entero(u?.consumoG, 'consumo'),
    tortillaG: entero(u?.tortillaG, 'tortilla'),
  }));

  const fecha = enMexico({ year: 'numeric', month: '2-digit', day: '2-digit' });
  const hora = enMexico({ hour: '2-digit', minute: '2-digit', hourCycle: 'h23' });
  const base = db().doc(`businesses/${negocio}`);
  const corte = base.collection('cashCuts').doc(fecha);

  await db().runTransaction(async (tx) => {
    const [previo, cargas, rutas] = await Promise.all([
      tx.get(corte),
      tx.get(base.collection('loads').where('fecha', '==', fecha)),
      tx.get(base.collection('routes').where('fecha', '==', fecha)),
    ]);
    if (previo.exists) throw new HttpsError('already-exists', 'El corte de hoy ya está hecho.');
    // Cada repartidor que sacó carga cierra su ruta. Una carga sin nombre se cubre con cualquiera.
    const sinCerrar = cargas.docs.some((c) => {
      const quien = c.get('driverId') ?? c.get('confirmadaPor');
      return quien ? !rutas.docs.some((r) => r.get('driverId') === quien) : rutas.empty;
    });
    if (sinCerrar) {
      throw new HttpsError('failed-precondition', 'Falta el cierre de ruta de un repartidor.');
    }
    const suma = (docs: typeof cargas.docs, campo: string) => docs.reduce((total, x) => total + (x.get(campo) ?? 0), 0);
    const cargadoG = suma(cargas.docs, 'gramos');
    const devueltoG = suma(rutas.docs, 'devueltoG');
    const cobros = suma(rutas.docs, 'efectivoCentavos');
    const mostradorG = sobranteInicialG + producidoG - cargadoG + devueltoG - sobranteFinalG - mermaG;
    // Mismo redondeo que en la app.
    const venta = Math.floor((mostradorG * precioCentavos + 500) / 1000);
    tx.create(corte, {
      fecha, hora, producidoG, cargadoG, devueltoG, sobranteInicialG, sobranteFinalG, mermaG, mostradorG,
      precioCentavos, venta, fondo, cobros, gastos, esperado: fondo + venta + cobros - gastos, contado, usos,
      userId: pedido.auth!.uid, creado: FieldValue.serverTimestamp(),
    });
  });
  return { listo: true };
});

export { avisar } from './avisos.js';
