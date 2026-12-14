// Correr desde la raíz:  npm --prefix functions run build && node --test firestore-tests/destinatarios.test.mjs
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { leToca } from '../functions/lib/destinatarios.js';

const dueno = { uid: 'd', rol: 'dueno' };
const encargado = { uid: 'e', rol: 'encargado' };
const repartidor = { uid: 'r', rol: 'repartidor' };
const tienda = { uid: 't', rol: 'tienda', tienda: '7' };
const otra = { uid: 'o', rol: 'tienda', tienda: '8' };

test('la entrega despierta solo a su tienda; la diferencia, al dueño y al repartidor (RF-28)', () => {
  assert.equal(leToca('deliveries', { storeId: '7' }, true, tienda), true);
  assert.equal(leToca('deliveries', { storeId: '7' }, true, otra), false);
  assert.equal(leToca('deliveries', { storeId: '7' }, true, dueno), false);
  const dif = { storeId: '7', estadoConfirmacion: 'con_diferencia' };
  assert.equal(leToca('deliveries', dif, false, dueno), true);
  assert.equal(leToca('deliveries', dif, false, encargado), false);
});

test('los pedidos llegan a todos los involucrados, no a otras tiendas (RF-41)', () => {
  for (const q of [dueno, encargado, repartidor, tienda]) assert.equal(leToca('orders', { storeId: '7' }, false, q), true);
  assert.equal(leToca('orders', { storeId: '7' }, false, otra), false);
});

test('el dinero no sale de quien le toca', () => {
  assert.equal(leToca('cashCuts', {}, true, repartidor), false);
  assert.equal(leToca('payments', { storeId: '7', registradoPor: 'x' }, false, repartidor), false);
  assert.equal(leToca('config', {}, true, dueno), false);
});
