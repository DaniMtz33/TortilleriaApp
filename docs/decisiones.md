# Decisiones

## Tomadas

| Fecha | Decisión | Quién |
|---|---|---|
| 2026-12-13 | Sin WhatsApp ni SMS: todos los avisos son notificaciones dentro de la app | Responsable del proyecto |
| 2026-12-13 | Aprobado el plan de la fase 0 | Responsable del proyecto |
| 2026-12-13 | Bultos: harina 20 kg, masa 50 kg, maíz 50 kg | Responsable del proyecto |
| 2026-12-13 | Rendimientos iniciales (configurables, por confirmar midiendo): 20 kg de harina dan 38 a 42 kg de tortilla; 50 kg de masa dan 39 a 42 kg de tortilla; 1 tonelada de maíz da 1,700 a 1,950 kg de masa | Responsable del proyecto |

| 2026-12-13 | Cada tortillería fija su propio rendimiento por insumo y su margen antes de avisar. Los rangos declarados son solo una referencia. Valor confirmado para la masa: 800 g de tortilla por kg | Responsable del proyecto |
| 2026-12-13 | Pagos en efectivo, transferencia o depósito, con comprobante del repartidor o la tienda, y cuadre al fin del día (RF-31 a 33) | Responsable del proyecto |
| 2026-12-13 | La app de tienda entra antes del piloto; el prototipo, el piloto y las pruebas llevan los cuatro roles | Responsable del proyecto |
| 2026-12-13 | La producción no se captura: la app la calcula con lo que quedó de cada insumo, y de ahí los kilos vendidos. El margen se aplica a la diferencia de caja | Responsable del proyecto |
| 2026-12-13 | Solo el dueño da de alta tiendas; el repartidor no | Responsable del proyecto |
| 2026-12-13 | Lo que sobra de cada insumo pasa solo a ser la existencia inicial del día siguiente; solo se capturan entradas y sobrante. Nombres: Harina, Masa, Bulto de maíz | Responsable del proyecto |
| 2026-12-13 | El sobrante de insumos se guarda una vez al día; cambiarlo requiere solicitud con motivo y autorización del dueño (RF-15) | Responsable del proyecto |
| 2026-12-13 | La carga de reparto se anota por salida, con hora; cambiarla requiere autorización del dueño (RF-09) | Responsable del proyecto |
| 2026-12-13 | El dueño fija al entrar la primera vez los kilos de tortilla por bulto de cada insumo; el corte muestra lo ocupado de cada uno | Responsable del proyecto |
| 2026-12-13 | Sin margen por bulto: cada dueño fija su rendimiento y cualquier faltante de dinero avisa | Responsable del proyecto |
| 2026-12-13 | Gastos por categoría para encargado, repartidor y dueño, con gráfica mensual (RF-16). Supuesto por confirmar: los gastos de ruta salen de lo cobrado | Responsable del proyecto |
| 2026-12-13 | El dueño indica si nixtamaliza. Si no, la masa la trae un tercero y el bulto de maíz no se muestra ni se cuenta. | No todas las tortillerías muelen su maíz. | Responsable del proyecto |
| 2026-12-13 | Segundo tipo de negocio: molino de masa, con encargado, repartidor de masa y dueño. En prototipo. | Hay molinos que solo producen masa y también son clientes posibles. | Responsable del proyecto |
| 2026-12-13 | Supuestos del molino: se vende por bulto de 50 kg ($500 de ejemplo), 90 kg de masa por bulto de maíz, sin venta de mostrador; cobro en efectivo, transferencia o a deber. | Falta confirmarlos con un molino. | Sin confirmar |
| 2026-12-13 | Molino: precio de masa por tortillería; precio del maíz junto al rendimiento; reventa de harina sin merma. Supuestos: precio de venta de harina igual para todas y compras de insumos que no salen de la caja del día. | Pedido del responsable; supuestos sin confirmar. | Responsable del proyecto |
| 2026-12-14 | Acceso en el prototipo con PIN de 6 números guardado en el teléfono, también para el dueño, mientras no haya Firebase. El dueño genera los QR del local, tiendas y tortillerías. Detalle en `docs/seguridad.md`. | Pedido del responsable; la sección 5 pide correo o Google para el dueño y validación en servidor. | Responsable del proyecto |
| 2026-12-14 | Un mismo dueño puede tener tortillería y molino, con una sola cuenta (mismo PIN o mismo correo). | Aclarado por el responsable. | Responsable del proyecto |
| 2026-12-14 | La sesión no se cierra sola. El repartidor también puede pedir cambiar su carga; la solicitud avisa al dueño y la respuesta a quien preguntó. | Pedido del responsable. | Responsable del proyecto |
| 2026-12-14 | Piloto con Mauricio: tortillería, molino y pedidos sobre el proyecto real en plan Blaze. | Pedido del responsable. | Responsable del proyecto |
| 2026-12-14 | Huella opcional para abrir la app sobre la sesión iniciada; se vuelve a pedir tras un minuto fuera. No sustituye al PIN ni identifica al empleado en un teléfono compartido. | Responsable del proyecto |
| 2026-12-14 | Pedidos (propuesta): se cambian hasta un día antes y se cancelan hasta el día de la entrega; pueden hacerlo la tienda (los suyos), el dueño, el encargado y el repartidor. | Responsable del proyecto, por confirmar |
| 2026-12-20 | El repartidor puede registrar una entrega sin escanear, eligiendo la tienda de la lista. Cambia RF-22 ("sin escaneo no hay captura"). | Pedido del responsable del proyecto. | Responsable del proyecto |

## Pendientes de la sección 17

| # | Pregunta | Respuesta | Quién | Fecha |
|---|---|---|---|---|
| 1 | ¿Las tiendas pagan al recibir, después o solo lo que venden? | | | |
| 2 | ¿Cuánto se cobra al mes, por sucursal o por negocio? | | | |
| 3 | ¿Costo del paquete de calcomanías? | | | |
| 4 | ¿Nombre de la app? | Tlaxcalli (identificador `mx.tlaxcalli.app`) | 2026-12-14 | Responsable del proyecto |
| 5 | ¿Los teléfonos son del personal o del negocio? | | | |
| 6 | ¿Se aceptan pedidos del mismo día? (Hoy: no) | | | |

## Huecos encontrados en la especificación

Las propuestas no están aprobadas.

| # | Duda | Propuesta | Respuesta |
|---|---|---|---|
| 7 | RNF-01 pide corte sin señal, pero la sección 9 lo calcula en el servidor | Corte provisional en el teléfono; el servidor lo congela al sincronizar | |
| 8 | RF-26 dice que la devolución de tienda entra en la cuenta de kilos, pero ninguna fórmula la incluye | Definirla al observar la ruta | |
| 9 | ¿El repartidor regresa antes del corte? ¿Hay más de una ruta o corte al día? | Definirlo al observar | |
| 10 | La fórmula de mostrador solo cubre tortilla a un precio: ¿masa, otros productos, fiado, cambios de precio? | Definirlo al observar el corte | |
| 11 | Con insumos mezclados, la producción total no permite medir el rendimiento de cada uno | Medir tandas separadas o usar un rendimiento de la mezcla | |
| 12 | RF-61 entra al piloto, pero no hay pantalla de administrador | Generar las calcomanías con un script durante el piloto | |
| 13 | La app de tienda llegaba después del piloto | Resuelto en la especificación: se construye en la fase 6, antes del uso real | Entra antes del piloto, con los cuatro roles (2026-12-13) |
| 14 | RF-30: una tienda sin app no recibe recordatorio | Mostrarla al dueño como "sin app" en la lista de adeudos | |
| 15 | RF-62: ¿qué es el "chat de soporte"? | Chat dentro de la app, o correo; decidir antes de la fase 9 | |
| 16 | ¿En qué región va Firebase? No se puede cambiar después. La estimación usa us-central1 | Comparar con la región de México antes de la fase 2 | |
| 17 | ¿Cuántos días se guardan los respaldos? Afecta el costo | 7 días | |
| 18 | ¿La masa se hace en el local con el maíz, se compra, o las dos? Si es propia, no debe contarse otra vez como insumo | Contar como entrada solo la masa comprada | |

## Por verificar

- [ ] Reglas de la STPS sobre registro electrónico de jornada en dof.gob.mx (sección 12).

## Cierre de la fase 0

- [ ] Hoja de rendimiento llena (al menos 5 días).
- [ ] Un corte observado.
- [ ] Una ruta observada.
- [ ] Precio acordado.
- [ ] Preguntas 1 a 11 contestadas.
- [ ] Especificación actualizada y aprobada.
