# Fase 0: costo de Firebase y acuerdo de precio

## 1. Costo estimado de Firebase

Precios consultados el 13 de diciembre de 2026, en dólares, región us-central1 (Iowa). Solo Firebase y los servicios de Google Cloud que usa.

**Es una estimación:** la app no existe todavía y el uso es supuesto. Revisarla con datos reales al terminar el piloto.

### Supuestos por tortillería

- Cerca de 13 usuarios (dueño, encargado, repartidor y hasta 10 tiendas).
- 500 escrituras, 5,000 lecturas y 1,000 ejecuciones de funciones al día.
- Cerca de 0.4 GiB de datos nuevos al año.
- Funciones de 256 MiB, 0.17 vCPU y 0.5 segundos.
- Todas las tortillerías comparten un proyecto de Firebase, así que comparten la cuota gratuita.
- Respaldo diario (RNF-07).

### Costo al mes, con un año de datos acumulados

| Concepto | 1 (piloto) | 10 | 100 |
|---|---|---|---|
| Lecturas y escrituras de Firestore | $0 | $0 | $4.90 |
| Datos guardados | $0 | $0.45 | $5.90 |
| Cloud Functions | $0 | $0 | $1.70 |
| Tareas programadas (3 gratis) | $0 | $0 | $0 |
| Avisos, Crashlytics, acceso, App Check | $0 | $0 | $0 |
| Respaldos, guardando 7 días | $0.10 | $0.85 | $8.40 |
| **Total con 7 días de respaldo** | **$0.10** | **$1.30** | **$21** |
| Total guardando 30 días | $0.40 | $4 | $49 |

- Durante el piloto casi no hay datos: se esperan centavos al mes.
- Con 100 tortillerías, lo que más pesa son los respaldos. Por eso hay que decidir cuántos días guardarlos.
- Probar la restauración cada mes cuesta $0.20 por GiB restaurado.
- Guardar las versiones de las funciones puede sumar centavos (tarifa no consultada).
- Aunque el costo sea casi cero, Cloud Functions exige el plan de pago (Blaze) con tarjeta. Conviene poner una alerta de presupuesto.
- No hay costo por avisos: todo es notificación dentro de la app.

### Tarifas usadas

| Concepto | Gratis | Después |
|---|---|---|
| Lecturas | 50,000 al día | $0.03 por 100,000 |
| Escrituras | 20,000 al día | $0.09 por 100,000 |
| Datos guardados | 1 GiB | cerca de $0.15 por GiB al mes |
| Respaldos | nada | cerca de $0.03 por GiB al mes |
| Funciones: ejecuciones | 2 millones al mes | $0.40 por millón |
| Funciones: CPU | 200,000 vCPU-s al mes | $0.000024 por vCPU-s |
| Funciones: memoria | 400,000 GiB-s al mes | $0.0000025 por GiB-s |
| Tareas programadas | 3 al mes | $0.10 por tarea al mes |

Fuentes: https://firebase.google.com/pricing, https://cloud.google.com/firestore/pricing, https://cloud.google.com/run/pricing, https://cloud.google.com/scheduler/pricing

## 2. Guion para acordar el precio

Ejemplo en evaluación (no confirmado): $200 MXN por tortillería y $100 MXN por repartidor al mes. El costo de Firebase es una parte muy pequeña de eso; el precio depende sobre todo de tu tiempo de soporte, las calcomanías y lo que la app le ahorre al dueño.

**Antes de decir un precio**

1. ¿Cuánto tiempo al día le toma hacer cuentas? ______
2. ¿Cuánto calcula que se le pierde al mes en faltantes o adeudos sin cobrar? $______
3. ¿Qué es lo que más le preocupa: producción, caja, reparto o pedidos? ______

**Al hablar de precio**

4. ¿Cuánto pagaría al mes si las cuentas cuadran solas? $______
5. Presenta el ejemplo. ¿Le parece caro, justo o barato? ______
6. ¿Prefiere pagar por sucursal o por negocio? ______
7. ¿Cómo pagaría (efectivo, transferencia) y cada cuándo? ______
8. ¿Quién pone los teléfonos y los datos? ______
9. ¿Las calcomanías van incluidas o se cobran aparte? ______

**Acuerdo del piloto**

| Punto | Acuerdo |
|---|---|
| Precio durante el piloto | |
| Precio después del piloto | |
| Qué incluye | |
| Plazo de gracia si no paga (RF-60) | |
| Fecha y quién acepta | |
