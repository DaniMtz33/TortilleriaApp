# Revisión de seguridad (14 dic 2026, prototipo sin servidor)

## Ya protegido

- Cada quien entra con su cuenta y solo llega a las pantallas de su rol (RF-02).
- El dueño crea su PIN; personal y clientes usan un código de un solo uso y ponen su PIN.
- PIN de 6 números (propuesta). No se guarda: solo su huella PBKDF2 con sal.
- 5 intentos fallidos bloquean 5 minutos, para PIN y para códigos.
- Baja o código nuevo dejan sin efecto el acceso anterior (RF-03).
- La sesión queda abierta hasta que la persona la cierra (pedido del responsable): quien tome el teléfono desbloqueado entra con su cuenta. Conviene que cada teléfono tenga bloqueo de pantalla.
- QR con 128 bits al azar y sin datos personales; el dueño puede anularlos.
- Sin permiso de internet, sin copia de respaldo del sistema, fotos en carpeta privada.
- No hay llaves ni contraseñas en el repositorio; `.gitignore` excluye `google-services.json` y las llaves de firma.

## Todavía NO protege (no usar con datos reales)

| Riesgo | Se resuelve con |
|---|---|
| El PIN se valida en el teléfono: con acceso técnico se pueden cambiar cuentas y datos | Cloud Function y reglas de Firestore |
| El bloqueo por intentos se evita cambiando la hora del teléfono | Hora del servidor |
| Entrada, salida y entregas no leen el QR: se toca un botón | Lectura con cámara (ML Kit) y validación en servidor (fase 3) |
| No hay ubicación ni detección de ubicación simulada (RNF-05) | Fase 3 |
| Ventas, entregas, pagos y salidas del día se pierden si se cierra la app; en el molino la harina cargada sí queda descontada | Firestore sin conexión |
| El dueño entra con PIN y no con correo o Google (sección 5) | Firebase Authentication |
| La versión instalada es de depuración | Versión firmada antes del piloto |

## Para conectar Firebase (lo hace el responsable del proyecto)

1. El nombre es Tlaxcalli; el identificador `mx.tlaxcalli.app` es el que se registra en el proyecto.
2. Crear en console.firebase.google.com dos proyectos, desarrollo y producción.
3. Agregar la app Android y descargar `google-services.json` a `app/` (no se sube al repositorio).
4. Cloud Functions necesita el plan de pago por uso (Blaze, con tarjeta); poner una alerta de presupuesto.

Para avanzar antes de eso se puede usar el Emulator Suite de Firebase en esta computadora, sin cuenta ni cobro.

## Reglas de acceso de Firestore (14 dic 2026)

`firestore.rules` cubre la tortillería según las secciones 4 y 8. La app todavía no usa Firebase. Para probarlas:

```
firebase emulators:exec --only firestore --project demo-tortilleria "node --test firestore-tests/reglas.test.mjs"
```

Pendiente para las Cloud Functions: calcular el corte y los saldos, revisar que el precio de cada entrega sea el vigente, reabrir un turno marcado por error y mandar avisos. El molino no está en el modelo de datos (sección 8): faltan sus colecciones y reglas.

## Funciones de acceso (14 dic 2026)

`functions/` tiene `crearInvitacion`, `renovarInvitacion`, `darDeBaja`, `canjearInvitacion` y `entrarConPin`. El PIN se guarda con scrypt y sal, y el bloqueo usa la hora del servidor. Pruebas:

```
firebase emulators:exec --only auth,firestore,functions --project demo-tortilleria "node --test firestore-tests/funciones.test.mjs"
```

Falta antes de publicar: activar App Check (RNF-04), decidir si los códigos caducan, y revisar que quien conozca el identificador de una persona puede bloquearla 5 minutos fallando a propósito.

## Versión con servidor (14 dic 2026)

La variante `emulador` ("Tlaxcalli (servidor)", paquete aparte) entra contra los emuladores de Firebase: el dueño con correo y contraseña, personal y clientes con código y PIN. Solo corre en el emulador de Android (usa `10.0.2.2`). Los datos del día siguen en el teléfono.

```
firebase emulators:start --only auth,firestore,functions --project demo-tortilleria
./gradlew installEmulador
```

En la tortillería, **cargas, sus solicitudes de cambio, entregas, pagos, cierre de ruta y corte ya se guardan en Firestore**. Sin conexión, Firestore los guarda en el teléfono y los sube después.

Todavía solo viven en el teléfono: turnos, pedidos, tiendas nuevas, fotos de las notas y todo el molino. El corte lo calcula la función `hacerCorte` (necesita conexión): carga y ruta salen del servidor, pero producción, fondo y gastos todavía los manda el teléfono del encargado.

Falta: proyecto real y `google-services.json`, Google como opción para el dueño y recuperar contraseña.

## Avisos (14 dic 2026)

En la versión con servidor llegan como notificación: solicitudes de cambio (al dueño) y su respuesta (a quien preguntó), cargas y su confirmación, entregas, diferencias, pagos y su respuesta, cierre de ruta y corte. También se guardan ya en Firestore los insumos, el fondo, los gastos y los rendimientos y precio del dueño.

**Con la app cerrada:** la función `avisar` (us-central1) manda por Firebase Cloud Messaging solo qué documento cambió, a quien le toca (`functions/src/destinatarios.ts`); el teléfono lo lee con sus permisos y arma el texto. Cada teléfono con sesión se apunta en `businesses/{b}/devices/{ficha}`, que solo lee el servidor; al cerrar sesión se borra. No llega si el usuario fuerza la detención de la app o el teléfono la restringe por batería. **Faltan** las alarmas programadas de pedidos (RF-44).

## Proyecto real (14 dic 2026)

Proyecto `tlaxcalli-f2d8d`, plan Blaze con alerta de 100 MXN, base en `us-central1`.

- **Se comparten entre teléfonos:** además de lo anterior, turnos (`shifts`), calcomanías de clientes (`stickers`), el QR del local (`config/local`), tiendas, pedidos y todo el molino (incluidos sus turnos). En el molino cada acción es un registro que no se cambia ni se borra (`molinoEvents`).
- **No se comparten todavía:** fotos de las notas, y cambiar o cancelar pedidos.
- **El corte del molino lo calcula el teléfono del encargado**, no el servidor.
- El escaneo de QR sigue simulado.
- App Check no está activado; hacerlo antes de vender.
- Versión para instalar: `./gradlew assemblePiloto`. Los datos del proyecto van en `firebase.properties`, fuera del repositorio. Está firmada con la llave de pruebas de esta computadora.
