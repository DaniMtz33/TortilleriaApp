# Especificación: app para tortillerías

Fecha: 13 de diciembre de 2026. Nombre de la app: Tlaxcalli.

## 0. Instrucciones para Claude Code

- Lee este archivo completo antes de escribir código.
- Trabaja por fases (sección 14), en orden. Al empezar cada fase, propón un plan corto y espera aprobación.
- No agregues funciones fuera del alcance. Si algo no está definido, pregunta (sección 17).
- Los valores marcados "(propuesta)" no están confirmados: déjalos configurables.
- Cada requisito lleva un ID (RF / RNF). Úsalo en commits y pruebas.
- Escribe pruebas para todas las reglas de cálculo (sección 7) y para las reglas de acceso.
- Verifica en el emulador de Android al cerrar cada fase. Lista aparte lo que requiere un teléfono real (cámara, ubicación, alarmas en segundo plano).
- Son cuatro roles (dueño, encargado, repartidor y tienda, es decir, el dueño de la tienda). Los cuatro aparecen en el prototipo, el piloto y las pruebas.
- No integres WhatsApp ni SMS: todos los avisos son notificaciones dentro de la app.
- No guardes llaves ni contraseñas en el repositorio.
- La interfaz va en español de México, con palabras sencillas.

## 1. Objetivo

Controlar producción, caja, reparto y pedidos de una tortillería sin depender de la libreta. El dueño debe saber cuánto se produjo, cuánto se vendió, cuánto se entregó y si el dinero cuadra.

## 2. Alcance

Incluye: cuatro roles, jornada con QR, producción y corte, reparto con QR por tienda, cobros y adeudos, pedidos, avisos, reportes y administración del servicio.

No incluye en la versión 1: iPhone, básculas, impresoras de tickets, facturación electrónica de las ventas, nómina, carnicerías ni abarrotes.

Piloto: la tortillería de Mauricio, un repartidor y de 5 a 10 tiendas, usando la libreta en paralelo.

## 3. Stack propuesto

- Android nativo, Kotlin, Jetpack Compose. Mínimo Android 8 (API 26).
- Arquitectura MVVM, corrutinas y Flow, inyección con Hilt.
- Firebase: Authentication, Cloud Firestore (con persistencia sin conexión), Cloud Functions (TypeScript), Cloud Messaging, Crashlytics, Cloud Storage (comprobantes de pago).
- QR: ML Kit (lectura) con CameraX.
- Ubicación: Fused Location Provider, solo al escanear.
- Alarmas: AlarmManager; pedir permisos de notificaciones y alarmas exactas, y tener un plan si se niegan.
- Una sola app; el rol del usuario decide qué pantallas ve.
- Ambientes separados de desarrollo y producción. Emulator Suite de Firebase para pruebas.

Estructura sugerida:

```
app/            navegación, inicio, inyección
core/           modelos, datos, ui común, qr, ubicación, avisos
feature/auth
feature/owner
feature/branch      (encargado)
feature/delivery    (repartidor)
feature/store       (tienda)
functions/      Cloud Functions
firestore.rules
docs/           esta especificación y decisiones
```

## 4. Roles y permisos

| Acción | Dueño | Encargado | Repartidor | Tienda |
|---|---|---|---|---|
| Alta de sucursales y personal | Sí | No | No | No |
| Cambiar precios y rendimientos | Sí | No | No | No |
| Entrada y salida propias | No | Sí | Sí | No |
| Producción, insumos y corte | Ver y corregir | Sí | No | No |
| Carga de reparto | Ver | Sí | Confirma | No |
| Alta de tiendas | Sí | No | No | No |
| Entregas y cobros | Ver y corregir | Ver | Sí | Confirma |
| Pedidos | Sí | Sí | Sí | Solo los suyos |
| Reportes de dinero | Todos | Su corte | Su ruta | Su saldo |

Además, administrador del servicio: activa negocios, genera y vende calcomanías, cobra la mensualidad y da soporte.

## 5. Acceso

- Dueño: correo o cuenta de Google.
- Personal y tiendas: código de invitación de un solo uso y PIN. Una Cloud Function lo valida y entrega un token propio de Firebase. El PIN se guarda cifrado con hash; limitar intentos.
- Sin SMS, para evitar el costo por mensaje.
- Dar de baja a alguien o cambiar su teléfono invalida el acceso anterior.

## 6. Requisitos funcionales

Fase 1 entra al piloto. Fase 2 va después.

### 6.1 Cuentas, jornada, producción y corte

| ID | Requisito | Criterio de aceptación | Fase |
|---|---|---|---|
| RF-01 | Alta del negocio y sucursales | El dueño queda con sucursal y QR de jornada | 1 |
| RF-02 | Acceso por rol | Cada quien ve solo lo suyo | 1 |
| RF-03 | Baja de personal y cambio de teléfono | El acceso anterior deja de funcionar | 1 |
| RF-04 | Entrada y salida con el QR del local | Guarda persona, hora y ubicación; avisa al dueño. Sin entrada no se puede capturar; después de la salida se bloquea, y si fue un error se puede continuar, con aviso al dueño | 1 |
| RF-05 | Jornada exportable | Por persona y periodo, con historial de correcciones | 1 |
| RF-06 | Catálogo de productos, precios, insumos y rendimiento | Un cambio aplica desde su fecha | 1 |
| RF-07 | Entradas de harina, maíz y masa | La existencia se actualiza | 1 |
| RF-08 | Producción calculada | La app la calcula con lo que había, las entradas y lo que quedó de cada insumo; nadie captura kilos producidos | 1 |
| RF-09 | Carga al repartidor | Varias cargas al día, cada una con su hora; el repartidor confirma los mismos kilos. Para cambiar una se pide autorización al dueño con motivo, y se vuelve a confirmar | 1 |
| RF-10 | Fondo de caja y gastos | Entran en el dinero esperado | 1 |
| RF-11 | Merma, sobrante y conteo de insumos | No se puede cerrar sin capturarlos | 1 |
| RF-12 | Corte automático | Kilos, dinero y diferencia; llega al dueño | 1 |
| RF-13 | Corrección con motivo | El dato anterior se conserva | 1 |
| RF-14 | Varias sucursales | Reporte por sucursal y total | 2 |
| RF-16 | Gastos por categoría y gráfica del mes | Encargado, repartidor y dueño eligen un dibujo y el importe; el dueño ve el total del mes por categoría. Los retiros se muestran aparte. Opcional: quién pagó, a quién, por qué y foto de la nota | 1 |
| RF-15 | Sobrante de insumos una vez al día | Después de guardarlo, solo cambia si el dueño autoriza una solicitud con motivo; el valor anterior se conserva y el corte se recalcula | 1 |

### 6.2 Reparto, tiendas, cobros y adeudos

| ID | Requisito | Criterio de aceptación | Fase |
|---|---|---|---|
| RF-20 | Alta de tienda con calcomanía nueva | Código ligado a una sola tienda, con nombre, teléfono, precio y ubicación | 1 |
| RF-21 | Reponer calcomanía dañada | La anterior se anula; el historial se conserva | 1 |
| RF-22 | Entrega solo al escanear | Sin escaneo no hay captura | 1 |
| RF-23 | Verificación de ubicación | Fuera del radio se guarda marcada y avisa al dueño | 1 |
| RF-24 | Entregas sin señal | Se guardan y suben solas, sin duplicarse | 1 |
| RF-25 | Pagado, a deber o parcial | El saldo se actualiza | 1 |
| RF-26 | Devolución de tortilla | Resta del saldo y entra en la cuenta de kilos | 1 |
| RF-27 | Cierre de ruta | Kilos y dinero cuadran o muestran la diferencia | 1 |
| RF-28 | Aviso a la tienda | Notificación en la app con kilos y hora; sin app no hay aviso y el dueño ve la tienda marcada "sin app" | 1 |
| RF-29 | Tienda confirma o reporta diferencia | El dueño ve la respuesta | 1 |
| RF-30 | Recordatorio amable de adeudo | Al día siguiente y a los 3 días (propuesta); se detiene al pagar | 2 |
| RF-31 | Forma de pago: efectivo, transferencia o depósito | El repartidor la registra en cada cobro | 1 |
| RF-32 | Comprobante de transferencia o depósito (foto o captura) | Se puede adjuntar, también sin señal; queda ligado al pago. Repartidor y tienda entran al piloto | 1 |
| RF-33 | Cuadre de pagos al fin del día | El efectivo cobrado coincide con el entregado en caja; las transferencias y depósitos se listan aparte para que el dueño los confirme; se muestran las diferencias | 1 |

Un pago por transferencia o depósito queda "por verificar" hasta que el dueño lo confirme; hasta entonces no baja el saldo (propuesta). Si la tienda y el repartidor reportan el mismo pago, no se cuenta dos veces.

Mensaje de adeudo:

> Hola, [tienda]. Para darle un mejor servicio, queremos confirmar un dato: tenemos registrado un saldo pendiente de $[monto] del día [fecha]. ¿Es correcto?

Respuestas: "Sí, es correcto", "Ya lo pagué", "No coincide". "Ya lo pagué" no cambia el saldo: lo revisa el dueño.

### 6.3 Pedidos, avisos, reportes y administración

| ID | Requisito | Criterio de aceptación | Fase |
|---|---|---|---|
| RF-40 | Pedido con tienda, kilos, día y hora | Mínimo un día antes (la fecha de entrega es mañana o después) | 2 |
| RF-41 | Cambiar o cancelar pedido | Todos los involucrados reciben el cambio | 2 |
| RF-42 | Aviso al crear a dueño, encargado y repartidor | La tienda ve quién lo vio | 2 |
| RF-43 | Confirmación del encargado | Sin confirmar en 2 horas (propuesta), avisa al dueño | 2 |
| RF-44 | Avisos un día antes (18:00, propuesta), en la mañana (6:00, propuesta) y alarma 1 hora antes | Suenan con la app cerrada | 2 |
| RF-45 | Estados: nuevo, confirmado, entregado, cancelado | Al registrar la entrega se cumple | 2 |
| RF-50 | Panel del dueño | Producción, ventas, entregas, personal y diferencias por día, semana y mes | 1 |
| RF-51 | Historial y exportación a Excel o PDF | Por rango de fechas | 2 |
| RF-52 | Elegir avisos inmediatos | Entrada, salida, corte y diferencias al momento; entregas acumuladas | 2 |
| RF-60 | Negocios, suscripciones y pagos | Sin pago, pasa a solo lectura tras el plazo acordado | 2 |
| RF-61 | Lotes de calcomanías | Cada código es único y de un solo negocio | 1 |
| RF-62 | Ayuda | Botón que abre chat de soporte | 2 |

Un pedido creado sin señal se muestra como "enviando" y no como recibido hasta que el servidor lo confirme. La alarma de 1 hora antes aplica a encargado y repartidor.

## 7. Reglas de cálculo

Guardar kilos en gramos (entero) y dinero en centavos (entero), para evitar errores de redondeo. Zona horaria: America/Mexico_City.

| Cálculo | Fórmula |
|---|---|
| Venta de mostrador (kg) | sobrante inicial vendible + producido − cargado a reparto + devuelto − sobrante final − merma |
| Venta de mostrador ($) | kg de mostrador × precio vigente |
| Dinero esperado | fondo inicial + venta de mostrador + cobros de reparto entregados en caja − gastos |
| Diferencia de caja | contado − esperado |
| Consumo de insumo | existencia inicial + entradas − existencia final |
| Producción (kg) | suma de consumo × rendimiento de cada insumo |
| Cuadre de efectivo de ruta | efectivo cobrado − gastos de ruta − efectivo entregado en caja = 0 |
| Cuadre de ruta (kg) | cargado − entregado − devuelto a la tortillería − merma de ruta = 0 |
| Saldo de tienda | saldo anterior + entregas − devoluciones de tienda − pagos |

Hay dos devoluciones distintas: lo que la tienda regresa (baja su saldo) y lo que el repartidor regresa a la tortillería (cuadra la ruta). Modelarlas por separado.

Ejemplo de prueba (cifras inventadas): sobrante inicial 0, producido 300 kg, cargado 100, devuelto 5, sobrante 10, merma 2. Mostrador = 193 kg. A $22 el kilo son $4,246. Con fondo $500, cobros $1,800 y gastos $200, se esperan $6,346. Si se cuentan $6,300, la diferencia es −$46.

El rendimiento se mide en cada tortillería. No hay margen de tolerancia: cada tortillería fija su rendimiento y cualquier faltante de dinero avisa al dueño. Un bulto se convierte con su peso capturado en el catálogo.

## 8. Modelo de datos

Todo cuelga de `businesses/{businessId}`.

| Colección | Campos principales |
|---|---|
| business | ownerUid, nombre, plan, estadoPago |
| branches | nombre, dirección, geo, radioMetros, tokenQrJornada |
| users | nombre, teléfono, rol, branchId, activo, dispositivos |
| products / supplies | unidad, pesoBulto, rendimiento |
| prices | productId, storeId opcional, centavos, vigenteDesde |
| shifts | userId, branchId, entrada, salida, geo, horaDispositivo, horaServidor |
| supplyMovements | supplyId, tipo, gramos, userId, fecha |
| productions | branchId, gramos, userId, fecha |
| loads | routeId, gramos, confirmadaPor |
| routes | driverId, fecha, devueltoGramos, mermaGramos, dineroEntregado |
| stores | nombre, contacto, teléfono, geo, stickerId, tieneApp |
| stickers | codigo aleatorio, businessId, storeId, estado |
| deliveries | storeId, routeId, gramos, precio, geo, fueraDeRadio, estadoConfirmacion |
| storeReturns | storeId, gramos, motivo |
| payments | storeId, deliveryId, centavos, fecha, metodo, comprobante, registradoPor, estado (por verificar, confirmado, rechazado) |
| orders | storeId, gramos, fechaEntrega, estado, vistoPor, confirmadoPor |
| expenses | branchId, centavos, concepto |
| cashCuts | branchId, fecha, entradas del cálculo, esperado, contado, diferencia |
| notifications | destinatarios, tipo, estado |
| auditLog | quién, cuándo, qué, valor anterior, motivo |

Los IDs de entregas, pagos y pedidos se generan en el teléfono, para que reintentar no duplique.

## 9. Cloud Functions

- Validar invitación y PIN.
- Calcular y congelar el corte en el servidor.
- Actualizar saldos con transacciones.
- Enviar avisos al registrar jornada, entrega, pedido y corte.
- Tareas programadas: avisos de pedidos, pedido sin confirmar, recordatorios de adeudo.
- Respaldo diario.

## 10. Pantallas

Comunes: ingreso, PIN, avisos, ayuda.

- Dueño: resumen del día, detalle de corte, entregas por tienda, alta de tienda, adeudos, pedidos, personal y jornadas, catálogo y precios, sucursales, suscripción.
- Encargado: escanear entrada, producción, insumos, carga a reparto, gastos, pedidos, corte, escanear salida.
- Repartidor: escanear entrada, mi carga, escanear tienda, entrega y cobro, pedidos, cierre de ruta.
- Tienda: entregas por confirmar, historial, saldo, nuevo pedido.

Botones grandes, pocos campos, teclado numérico para kilos y dinero.

Flujo de entrega: escanear, ver nombre de la tienda, capturar kilos, elegir pago, confirmar. Menos de 15 segundos.

Flujo de corte: revisar producción y carga, capturar sobrante, merma, insumos y gastos, contar dinero, confirmar, escanear salida.

## 11. Requisitos de calidad

| ID | Tema | Meta (propuesta) |
|---|---|---|
| RNF-01 | Sin señal | Jornada, producción, entregas y corte funcionan y sincronizan después |
| RNF-02 | Rapidez | Entrega en menos de 15 segundos |
| RNF-03 | Teléfonos | Android 8+, cámara y ubicación |
| RNF-04 | Seguridad | Cifrado en tránsito; reglas que impiden ver otro negocio; App Check |
| RNF-05 | Antifraude | QR aleatorio, ubicación, hora de servidor y de teléfono, marcar ubicación simulada |
| RNF-06 | Trazabilidad | Nada se borra |
| RNF-07 | Respaldo | Diario, con prueba de restauración mensual |
| RNF-08 | Disponibilidad | 99.5% mensual |
| RNF-09 | Batería y datos | Sin seguimiento continuo de ubicación |
| RNF-10 | Fallas | Reporte automático de errores |

## 12. Privacidad y legal

- Aviso de privacidad conforme a la LFPDPPP: nombre, teléfono, ubicación y horarios, y para qué se usan.
- Aceptación del personal sobre la ubicación al escanear, dentro de la app.
- Términos del servicio y contrato con el negocio.
- Figura fiscal en el SAT y búsqueda del nombre en el IMPI.
- Registro electrónico de jornada: ADAMIA (vende sistemas de checado) reporta que es obligatorio desde el 1 de enero de 2027 (LFT art. 132, fr. XXXIV) y que al 6 de diciembre de 2026 la STPS no había publicado las reglas. Confirmar en dof.gob.mx. No anunciar cumplimiento mientras tanto. https://adamia.com.mx/recursos/ley-2027
- Revisión con un abogado antes de vender.

## 13. Recursos y costos

| Concepto | Costo |
|---|---|
| Cuenta de Google Play | US$25 una sola vez |
| Firebase | Hay cuota gratuita; Cloud Functions requiere plan de pago por uso: https://firebase.google.com/pricing |
| Calcomanías resistentes a grasa y agua | Por cotizar |
| Teléfonos y datos móviles | Por cotizar |
| Dominio, correo, abogado, contador | Por cotizar |

## 14. Cronograma y entregas

Ritmo acordado: 12 horas diarias, 6 días por semana. Es pesado; revisarlo al cerrar cada fase. Las fechas son una estimación hecha antes de escribir código.

| Fase | Fechas 2027 | Tareas | Entregable y criterio |
|---|---|---|---|
| 0 | 4–10 ene | Medir rendimiento en el piloto, observar un corte y una ruta, acordar precio | Requisitos confirmados |
| 1 | 11–17 ene | Flujos y pantallas de los cuatro roles; probar con encargado, repartidor y dueño de tienda | Prototipo aprobado |
| 2 | 18–24 ene | Proyecto, datos, reglas, acceso, catálogo | Entrar con cada rol (RF-01 a 03, 06) |
| 3 | 25 ene–2 feb | QR de jornada, insumos, producción, caja, corte | Un día completo cuadra (RF-04, 05, 07 a 13) |
| 4 | 3–10 feb | Calcomanías, tiendas, entregas, cobros, sin señal | Una ruta cuadra (RF-20 a 27, 61) |
| 5 | 11–16 feb | Panel, avisos, correcciones | Versión de piloto (RF-50) |
| 6 | 17–25 feb | App de tienda y confirmación | Tiendas confirmando (RF-28, 29, 32) |
| 7 | 26 feb–25 mar | Uso real con los cuatro roles, prueba cerrada, correcciones | Decisión de seguir |
| 8 | 26 mar–3 abr | Pedidos, alarmas, recordatorios | Pedidos completos (RF-30, 40 a 45) |
| 9 | 5–15 abr | Sucursales, exportación, suscripción, ayuda, seguridad, publicación | Venta desde el 16 abr (RF-14, 51, 52, 60, 62) |

Entregas clave: prototipo 17 ene, versión de piloto 25 feb, fin del piloto 25 mar, venta 16 abr.

En paralelo: trámites legales antes del piloto, calcomanías cotizadas e impresas antes de la fase 4, y 12 probadores listos antes de la fase 7.

Google Play pide a las cuentas personales nuevas una prueba cerrada con 12 personas durante 14 días seguidos, y después revisa la solicitud: https://support.google.com/googleplay/android-developer/answer/14151465

## 15. Pruebas

- Unitarias: todas las fórmulas, con el ejemplo de la sección 7 como primera prueba.
- Reglas de acceso: con el emulador de Firebase, un negocio no puede leer otro.
- Emulador de Android: flujos por rol, modo avión, hora cambiada, permisos negados.
- Teléfono real: cámara, ubicación, alarmas con la app cerrada, batería baja, foto de un QR.

El piloto se aprueba si en las últimas 2 semanas (metas propuestas):

- El corte coincide con el conteo manual en al menos 9 de cada 10 días.
- No se pierde ninguna entrega.
- Encargado, repartidor y tiendas la usan sin ayuda.
- El dueño acepta pagar la mensualidad.

## 16. Riesgos

| Riesgo | Qué hacer |
|---|---|
| El personal rechaza el control | Explicar y capturar lo mínimo |
| Capturar quita tiempo | Medir segundos por tarea |
| Tiendas sin la app | Instalarla al dar de alta la tienda |
| Ubicación imprecisa | Radio ajustable; marcar, no bloquear |
| Cansancio por el ritmo | Respetar el descanso y ajustar fechas |
| Una sola persona programa | Recortar fase 2 antes que mover el piloto |

## 17. Decisiones pendientes (preguntar antes de asumir)

- ¿Las tiendas pagan al recibir, después o solo lo que venden? Afecta saldos y devoluciones.
- ¿Cuánto se cobra al mes, por sucursal o por negocio? Ejemplo en evaluación: $200 por tortillería y $100 por repartidor.
- ¿Costo del paquete de calcomanías?
- ¿Nombre de la app? Resuelto: Tlaxcalli.
- ¿Los teléfonos son del personal o del negocio?
- ¿Se aceptan pedidos del mismo día? Hoy: no.

## Anexo: molino de masa (pedido el 13 dic 2026, en prototipo)

Antes de elegir rol se elige el negocio: Tortillería o Molino de masa.

| ID | Requisito |
| --- | --- |
| RF-34 | Roles del molino: encargado, repartidor de masa y dueño, con entrada y salida por QR |
| RF-35 | La masa producida sale del maíz consumido y del rendimiento que fija el dueño |
| RF-36 | En cada salida el repartidor escanea y registra cuántos bultos lleva; el encargado lo confirma antes de que pueda entregar |
| RF-37 | En cada tortillería escanea su QR y registra cuántos bultos deja y cómo le pagan |
| RF-38 | Al cerrar la ruta deben cuadrar los bultos y el efectivo; todo llega al resumen del dueño |
| RF-39 | El precio de la masa se fija por tortillería, al darla de alta |
| RF-40 | El dueño fija el precio de compra del maíz y el rendimiento del molino |
| RF-41 | Reventa de harina por bultos, sin merma: compra, venta, bodega y reparto. Lo que llega se anota como compra de insumos |
| RF-42 | Cada tipo de harina tiene su símbolo de color, su bodega y su cuadre; cada tortillería puede tener su propio precio por tipo. El dueño puede agregar tipos |
| RF-43 | La tortillería cliente del molino confirma cada entrega (completa y a tiempo, tarde o con problema) y cada pago que manda con el repartidor; ella y el dueño del molino ven lo mismo |
| RF-44 | El encargado del molino registra cuánto llegó y, una vez al día, cuánto sobró de cada tipo de harina; lo que falta se le cobra como venta de mostrador |

Por definir: venta de masa en mostrador en el molino y conexión con sus insumos.
