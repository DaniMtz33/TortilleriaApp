import { getFirestore } from 'firebase-admin/firestore';
import { getMessaging } from 'firebase-admin/messaging';
import { onDocumentWrittenWithAuthContext } from 'firebase-functions/v2/firestore';
import { Quien, leToca } from './destinatarios.js';

const AVISAN = new Set([
  'deliveries', 'loads', 'changeRequests', 'routes', 'cashCuts', 'payments', 'orders', 'shifts', 'molinoEvents',
]);

/** Con la app cerrada: a cada teléfono que le toca se le dice qué documento cambió. */
export const avisar = onDocumentWrittenWithAuthContext('businesses/{negocio}/{coleccion}/{id}', async (evento) => {
  const { negocio, coleccion, id } = evento.params;
  const despues = evento.data?.after;
  if (!AVISAN.has(coleccion) || !despues?.exists) return;
  const datos = despues.data()!;
  const nuevo = !evento.data!.before.exists;

  const base = getFirestore().doc(`businesses/${negocio}`);
  const [duenoUid, telefonos] = await Promise.all([
    base.get().then((d) => d.get('ownerUid') as string | undefined),
    base.collection('devices').get(),
  ]);

  const destinos: string[] = [];
  for (const telefono of telefonos.docs) {
    const uid = telefono.get('userId') as string;
    // Quien hizo el cambio ya lo sabe.
    if (uid === evento.authId) continue;
    let quien: Quien;
    if (uid === duenoUid) {
      quien = { uid, rol: 'dueno' };
    } else {
      const persona = await base.collection('users').doc(uid).get();
      if (persona.get('activo') !== true) continue;
      quien = { uid, rol: persona.get('rol'), tienda: persona.get('tienda') };
    }
    if (leToca(coleccion, datos, nuevo, quien)) destinos.push(telefono.id);
  }
  if (destinos.length === 0) return;

  const res = await getMessaging().sendEachForMulticast({
    tokens: destinos,
    data: { negocio, coleccion, id, nuevo: nuevo ? '1' : '0' },
    android: { priority: 'high' },
  });
  // Los teléfonos que ya no existen se olvidan.
  await Promise.all(
    res.responses.map((r, i) =>
      r.error?.code === 'messaging/registration-token-not-registered'
        ? base.collection('devices').doc(destinos[i]).delete()
        : undefined,
    ),
  );
});
