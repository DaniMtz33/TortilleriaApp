import { createHash, randomBytes, randomInt, scryptSync, timingSafeEqual } from 'node:crypto';

export const DIGITOS_PIN = 6;
export const INTENTOS = 5;
export const CASTIGO_MS = 5 * 60_000;

/** Sin letras ni números que se confundan al dictarlos. */
const LETRAS = 'ABCDEFGHJKMNPQRSTUVWXYZ23456789';

export const codigoNuevo = () => Array.from({ length: 8 }, () => LETRAS[randomInt(LETRAS.length)]).join('');

/** El código y la dirección de internet tampoco se guardan tal cual. */
export const huellaDe = (texto: string) => createHash('sha256').update(texto).digest('hex');

/** Las mismas reglas que en la app. */
export const pinValido = (pin: unknown): pin is string =>
  typeof pin === 'string' && new RegExp(`^[0-9]{${DIGITOS_PIN}}$`).test(pin) &&
  new Set(pin).size > 1 && pin !== '123456' && pin !== '654321';

export function guardarPin(pin: string) {
  const sal = randomBytes(16).toString('base64');
  return { sal, huella: scryptSync(pin, sal, 32).toString('base64') };
}

export const pinCorrecto = (pin: string, sal: string, huella: string) =>
  timingSafeEqual(scryptSync(pin, sal, 32), Buffer.from(huella, 'base64'));
