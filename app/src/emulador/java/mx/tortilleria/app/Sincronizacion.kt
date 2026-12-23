package mx.tortilleria.app

import mx.tortilleria.app.core.modelo.Repartidor
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.random.Random
import mx.tortilleria.app.core.calculo.Ajustes
import mx.tortilleria.app.core.calculo.Avisos
import mx.tortilleria.app.core.calculo.EntregaFechada
import mx.tortilleria.app.core.calculo.MovimientoInsumo
import mx.tortilleria.app.core.calculo.TipoMovimiento
import mx.tortilleria.app.core.calculo.PagoJunto
import mx.tortilleria.app.core.calculo.Reporte
import mx.tortilleria.app.core.calculo.Sincronia
import mx.tortilleria.app.core.calculo.Turno
import mx.tortilleria.app.core.datos.Nube
import mx.tortilleria.app.core.modelo.CategoriaGasto
import mx.tortilleria.app.core.modelo.CierreRuta
import mx.tortilleria.app.core.modelo.Corte
import mx.tortilleria.app.core.modelo.Uso
import mx.tortilleria.app.core.datos.PrototipoViewModel
import mx.tortilleria.app.core.modelo.Confirmacion
import mx.tortilleria.app.core.modelo.Entrega
import mx.tortilleria.app.core.modelo.EstadoPago
import mx.tortilleria.app.core.modelo.EstadoSolicitud
import mx.tortilleria.app.core.modelo.FormaPago
import mx.tortilleria.app.core.modelo.Pedido
import mx.tortilleria.app.core.modelo.Tienda
import mx.tortilleria.app.core.modelo.Gasto
import mx.tortilleria.app.core.modelo.QuienGasta
import mx.tortilleria.app.core.modelo.Solicitud
import mx.tortilleria.app.core.modelo.Viaje
import mx.tortilleria.app.core.seguridad.Rol

private const val NO_SE_PUDO = "El servidor no aceptó el cambio."

/** Los datos del día en Firestore. Sin conexión, lo escrito se guarda en el teléfono y sube después. */
class Sincronizacion(
    private val negocio: DocumentReference,
    private val funciones: FirebaseFunctions,
    private val uid: String,
    private val rol: Rol,
    cliente: Int?,
    private val datos: PrototipoViewModel,
    private val alFallar: (String) -> Unit,
    private val alAvisar: (String) -> Unit,
) : Nube, Escuchas {
    private var entregas = emptyList<EntregaFechada>()
    private var pagos = emptyList<PagoJunto>()
    private var viajes = emptyList<Viaje>()
    private var cambios = emptyList<Solicitud>()
    private var turnos = emptyList<Turno>()
    private val escuchas = mutableListOf<ListenerRegistration>()

    init {
        datos.conectar(this)
        escucharTiendas(rol, cliente)
        if (rol != Rol.CLIENTE) {
            escucharCargas(rol)
            escucharGastos(rol)
            escucharTurnos(rol)
            escuchas += escucharQrLocal(negocio, datos.calcomaniaLocal, alFallar)
        }
        if (rol == Rol.DUENO) escucharAccesosDeTiendas()
        if (rol == Rol.DUENO || rol == Rol.REPARTIDOR) {
            escuchas += escucharCalcomanias(negocio, datos.calcomanias, alFallar)
        }
        if (rol == Rol.DUENO || rol == Rol.ENCARGADO) escucharProduccion()
        escucharVentas(rol, cliente)
    }

    /** Tiendas y pedidos; la tienda solo pide lo suyo. */
    private fun escucharTiendas(rol: Rol, cliente: Int?) {
        var pedidos: Query = negocio.collection("orders")
        if (rol == Rol.CLIENTE) {
            pedidos = pedidos.whereEqualTo("storeId", cliente.toString())
            escuchas += negocio.collection("stores").document(cliente.toString()).addSnapshotListener { d, error ->
                if (error != null) alFallar(NO_SE_PUDO)
                datos.recibirTiendas(listOfNotNull(d?.takeIf { it.exists() }?.let { tiendaDe(it) }))
            }
        } else {
            escuchas += escuchar(negocio.collection("stores")) { docs ->
                datos.recibirTiendas(docs.mapNotNull { tiendaDe(it) }.sortedBy { it.nombre })
            }
        }
        escuchas += escuchar(pedidos) { docs ->
            datos.recibirPedidos(
                docs.mapNotNull { pedidoDe(it) }.filter { it.fecha >= hoy() }.sortedBy { "${it.fecha} ${it.hora}" },
            )
        }
    }

    private fun tiendaDe(d: DocumentSnapshot): Tienda? = runCatching {
        Tienda(
            d.id.toInt(), d.getString("nombre")!!, d.getString("telefono")!!, d.getLong("precioCentavos")!!,
            conQr = d.getBoolean("sinQr") != true,
        )
    }.getOrNull()

    private fun pedidoDe(d: DocumentSnapshot): Pedido? = runCatching {
        Pedido(
            d.getString("storeId")!!.toInt(), d.getLong("gramos")!!, d.getString("fecha")!!, d.getString("hora")!!,
            id = d.id, cancelado = d.getBoolean("cancelado") == true,
        )
    }.getOrNull()

    override fun altaTienda(id: Int, nombre: String, telefono: String, precio: Long, conQr: Boolean) {
        val tienda = mutableMapOf<String, Any>("nombre" to nombre, "telefono" to telefono, "precioCentavos" to precio)
        if (!conQr) tienda["sinQr"] = true
        vigilar(negocio.collection("stores").document(id.toString()).set(tienda))
    }

    override fun pedir(pedido: Pedido) =
        vigilar(
            nuevo("orders").set(
                mapOf(
                    "storeId" to pedido.tiendaId.toString(), "gramos" to pedido.gramos,
                    "fecha" to pedido.fecha, "hora" to pedido.hora, "userId" to uid,
                ),
            ),
        )

    override fun cambiarPedido(pedido: Pedido) =
        vigilar(
            negocio.collection("orders").document(pedido.id).update(
                mapOf(
                    "gramos" to pedido.gramos, "fecha" to pedido.fecha,
                    "hora" to pedido.hora, "cancelado" to pedido.cancelado,
                ),
            ),
        )

    private fun escucharAccesosDeTiendas() {
        escuchas += escuchar(negocio.collection("users").whereEqualTo("rol", "tienda")) { docs ->
            datos.recibirTiendasConApp(
                docs.filter { it.getBoolean("activo") == true }.mapNotNull { it.getString("tienda")?.toIntOrNull() }.toSet(),
            )
        }
    }

    /** El dueño ve los turnos de todos; cada quien, solo el suyo. */
    private fun escucharTurnos(rol: Rol) {
        var deHoy: Query = negocio.collection("shifts").whereEqualTo("fecha", hoy())
        if (rol != Rol.DUENO) deHoy = deHoy.whereEqualTo("userId", uid)
        escuchas += escuchar(deHoy) { docs ->
            turnos = docs.mapNotNull { turnoDe(it) }.sortedBy { it.entrada }
            datos.recibirTurnos(turnos)
        }
    }

    private fun turnoDe(d: DocumentSnapshot): Turno? = runCatching {
        Turno(
            d.id, d.getString("userId")!!, QuienGasta.valueOf(d.getString("rol")!!),
            d.getString("entrada")!!, d.getString("salida"),
        )
    }.getOrNull()

    override fun marcarEntrada(hora: String) {
        val mios = turnos.count { it.userId == uid }
        vigilar(
            negocio.collection("shifts").document("${hoy()}_${uid}_$mios").set(
                mapOf(
                    "userId" to uid, "rol" to rol.name, "fecha" to hoy(), "entrada" to hora,
                    "horaServidor" to FieldValue.serverTimestamp(),
                ),
            ),
        )
    }

    override fun marcarSalida(hora: String) {
        val abierto = turnos.lastOrNull { it.userId == uid && it.salida == null } ?: return
        vigilar(
            negocio.collection("shifts").document(abierto.id)
                .update("salida", hora, "salidaServidor", FieldValue.serverTimestamp()),
        )
    }

    private fun escucharCargas(rol: Rol) {
        escuchas += escuchar(negocio.collection("loads").whereEqualTo("fecha", hoy())) { docs ->
            viajes = docs.mapNotNull { viajeDe(it) }.sortedBy { it.hora }
                // Cada repartidor ve solo lo suyo (y las cargas viejas, que no dicen de quién son).
                .filter { rol != Rol.REPARTIDOR || it.repartidorId.isEmpty() || it.repartidorId == uid }
            datos.recibirCargas(viajes, cambios)
        }
        var cierres: Query = negocio.collection("routes").whereEqualTo("fecha", hoy())
        if (rol == Rol.REPARTIDOR) {
            cierres = cierres.whereEqualTo("driverId", uid)
            datos.soyRepartidor(uid)
        } else {
            escuchas += escuchar(negocio.collection("users").whereEqualTo("rol", "repartidor")) { docs ->
                datos.recibirRepartidores(
                    docs.map {
                        Repartidor(
                            it.id, it.getString("nombre").orEmpty(),
                            it.getBoolean("activo") == true && it.getBoolean("eliminado") != true,
                        )
                    }.sortedBy { it.nombre },
                )
            }
        }
        escuchas += escuchar(cierres) { docs -> datos.recibirCierres(docs.mapNotNull { cierreDe(it) }) }
        var solicitudes: Query = negocio.collection("changeRequests")
        if (rol == Rol.REPARTIDOR) solicitudes = solicitudes.whereEqualTo("userId", uid)
        // Las solicitudes se ven las de hoy y las que siguen sin contestar.
        escuchas += escuchar(solicitudes) { docs ->
            cambios = docs.mapNotNull { cambioDe(it) }
                .filter { it.fecha == hoy() || (it.viajeId == null && it.estado == EstadoSolicitud.PENDIENTE) }
            datos.recibirCargas(viajes, cambios)
        }
        if (rol == Rol.REPARTIDOR) return
        escuchas += escuchar(negocio.collection("cashCuts").whereEqualTo("fecha", hoy())) { docs ->
            datos.recibirCorte(docs.firstOrNull()?.let { corteDe(it) })
        }
    }

    private fun escucharProduccion() {
        escuchas += escuchar(negocio.collection("supplyMovements")) { docs ->
            datos.recibirInsumos(docs.sortedBy { it.getString("hora") }.mapNotNull { movimientoDe(it) })
        }
        escuchas += escuchar(negocio.collection("days")) { docs ->
            datos.recibirFondo(docs.firstOrNull { it.id == hoy() }?.getLong("fondo"))
        }
    }

    /** Ajustes del dueño y gastos; cada rol pide solo los que puede ver. */
    private fun escucharGastos(rol: Rol) {
        escuchas += escuchar(negocio.collection("config")) { docs ->
            docs.firstOrNull { it.id == "tortilleria" }?.let { ajustesDe(it) }?.let { datos.recibirAjustes(it) }
        }
        val todos = negocio.collection("expenses")
        val consultas: List<Query> = when (rol) {
            Rol.DUENO -> listOf(todos)
            // El encargado además ve lo que salió de la caja, aunque lo anote el dueño.
            Rol.ENCARGADO -> listOf(todos.whereEqualTo("userId", uid), todos.whereEqualTo("deCaja", true))
            else -> listOf(todos.whereEqualTo("userId", uid))
        }
        val porConsulta = MutableList(consultas.size) { emptyList<DocumentSnapshot>() }
        consultas.forEachIndexed { i, consulta ->
            escuchas += escuchar(consulta) { docs ->
                porConsulta[i] = docs
                datos.recibirGastos(
                    porConsulta.flatten().distinctBy { it.id }.sortedBy { it.getString("hora") }
                        .mapNotNull { gastoDe(it) },
                )
            }
        }
    }

    private fun escucharVentas(rol: Rol, cliente: Int?) {
        // Las reglas no filtran: cada rol debe pedir solo lo que puede ver.
        var deEntregas: Query = negocio.collection("deliveries")
        var dePagos: Query = negocio.collection("payments")
        if (rol == Rol.CLIENTE) {
            deEntregas = deEntregas.whereEqualTo("storeId", cliente.toString())
            dePagos = dePagos.whereEqualTo("storeId", cliente.toString())
        }
        if (rol == Rol.REPARTIDOR) dePagos = dePagos.whereEqualTo("registradoPor", uid)
        escuchas += escuchar(deEntregas) { docs ->
            entregas = docs.mapNotNull { entregaDe(it) }
            datos.recibir(entregas, pagos)
        }
        // El encargado necesita las entregas para el cuadre de cada ruta; los pagos no los puede ver.
        if (rol == Rol.ENCARGADO) return
        escuchas += escuchar(dePagos) { docs ->
            pagos = Sincronia.juntar(docs.mapNotNull { reporteDe(it) })
            datos.recibir(entregas, pagos)
        }
    }

    private fun escuchar(consulta: Query, guardar: (List<DocumentSnapshot>) -> Unit): ListenerRegistration {
        // Lo que ya estaba al abrir no se avisa: se empieza después de la primera respuesta del servidor.
        var alDia = false
        return consulta.addSnapshotListener(MetadataChanges.INCLUDE) { resultado, error ->
            if (error != null) alFallar(NO_SE_PUDO)
            if (resultado != null) {
                guardar(resultado.documents)
                if (alDia) resultado.documentChanges.forEach { avisarDe(it) }
                if (!resultado.metadata.isFromCache) alDia = true
            }
        }
    }

    private fun avisarDe(cambio: DocumentChange) {
        val d = cambio.document
        // Lo que escribe este mismo teléfono no necesita aviso.
        if (cambio.type == DocumentChange.Type.REMOVED || d.metadata.hasPendingWrites()) return
        Avisos.de(rol, d.reference.parent.id, d.data, cambio.type == DocumentChange.Type.ADDED, uid)?.let(alAvisar)
    }

    override fun cerrar() = escuchas.forEach { it.remove() }

    private fun entregaDe(d: DocumentSnapshot): EntregaFechada? = runCatching {
        EntregaFechada(
            d.getString("fecha")!!,
            Entrega(
                id = d.id.toInt(),
                tiendaId = d.getString("storeId")!!.toInt(),
                gramos = d.getLong("gramos")!!,
                devueltoG = d.getLong("devueltoG")!!,
                precioCentavos = d.getLong("precioCentavos")!!,
                hora = d.getString("hora")!!,
                confirmacion = Confirmacion.valueOf(d.getString("estadoConfirmacion")!!.uppercase()),
                recibidoG = d.getLong("gramosRecibidos"),
                nota = d.getString("nota").orEmpty(),
                repartidorId = d.getString("driverId").orEmpty(),
            ),
        )
    }.getOrNull()

    private fun reporteDe(d: DocumentSnapshot): Reporte? = runCatching {
        Reporte(
            id = d.id.toInt(),
            fecha = d.getString("fecha")!!,
            hora = d.getString("hora")!!,
            tiendaId = d.getString("storeId")!!.toInt(),
            centavos = d.getLong("centavos")!!,
            forma = FormaPago.valueOf(d.getString("metodo")!!.uppercase()),
            conComprobante = d.getBoolean("conComprobante") == true,
            porTienda = d.getBoolean("porTienda") == true,
            estado = EstadoPago.valueOf(d.getString("estado")!!.uppercase()),
        )
    }.getOrNull()

    private fun viajeDe(d: DocumentSnapshot): Viaje? = runCatching {
        val confirmada = d.getString("confirmadaPor")
        Viaje(
            d.id.toInt(), d.getLong("gramos")!!, d.getString("hora")!!, confirmada != null,
            d.getString("driverId") ?: confirmada.orEmpty(),
        )
    }.getOrNull()

    private fun movimientoDe(d: DocumentSnapshot): MovimientoInsumo? = runCatching {
        MovimientoInsumo(
            d.getString("insumoId")!!, TipoMovimiento.valueOf(d.getString("tipo")!!.uppercase()),
            d.getLong("gramos")!!, d.getString("fecha")!!,
        )
    }.getOrNull()

    private fun ajustesDe(d: DocumentSnapshot): Ajustes? = runCatching {
        Ajustes(
            (d.get("rendimientos") as Map<*, *>).entries.associate { it.key as String to (it.value as Number).toLong() },
            d.getBoolean("nixtamaliza")!!, d.getLong("precioMostrador")!!,
        )
    }.getOrNull()

    /** La foto de la nota se queda en el teléfono que la tomó: falta configurar Storage. */
    private fun gastoDe(d: DocumentSnapshot): Gasto? = runCatching {
        Gasto(
            CategoriaGasto.valueOf(d.getString("categoria")!!), d.getLong("centavos")!!, d.getString("nota").orEmpty(),
            d.getString("fecha")!!, QuienGasta.valueOf(d.getString("quien")!!), d.getBoolean("deCaja") == true,
            quienPago = d.getString("quienPago").orEmpty(), aQuien = d.getString("aQuien").orEmpty(),
            foto = if (d.getString("userId") == uid) d.getString("foto").orEmpty() else "",
        )
    }.getOrNull()

    private fun cambioDe(d: DocumentSnapshot): Solicitud? = runCatching {
        Solicitud(
            id = d.id.toInt(),
            insumoId = d.getString("insumoId").orEmpty(),
            anteriorG = d.getLong("anteriorG")!!,
            nuevoG = d.getLong("nuevoG")!!,
            motivo = d.getString("motivo")!!,
            fecha = d.getString("fecha")!!,
            estado = EstadoSolicitud.valueOf(d.getString("estado")!!.uppercase()),
            viajeId = d.getString("loadId")?.toInt(),
            deDiaAnterior = d.getString("fecha")!! < hoy(),
            porRepartidor = d.getBoolean("porRepartidor") == true,
        )
    }.getOrNull()

    private fun cierreDe(d: DocumentSnapshot): CierreRuta? = runCatching {
        CierreRuta(
            d.getLong("devueltoG")!!, d.getLong("mermaG")!!, d.getLong("efectivoCentavos")!!,
            d.getString("driverId")!!, d.getLong("cobradoCentavos") ?: 0, d.getLong("gastosCentavos") ?: 0,
        )
    }.getOrNull()

    private fun corteDe(d: DocumentSnapshot): Corte? = runCatching {
        fun n(campo: String) = d.getLong(campo)!!
        Corte(
            hora = d.getString("hora")!!,
            producidoG = n("producidoG"),
            cargadoG = n("cargadoG"),
            devueltoG = n("devueltoG"),
            sobranteInicialG = n("sobranteInicialG"),
            sobranteFinalG = n("sobranteFinalG"),
            mermaG = n("mermaG"),
            mostradorG = n("mostradorG"),
            precioCentavos = n("precioCentavos"),
            venta = n("venta"),
            fondo = n("fondo"),
            cobros = n("cobros"),
            gastos = n("gastos"),
            esperado = n("esperado"),
            contado = n("contado"),
            usos = (d.get("usos") as List<*>).map { it as Map<*, *> }.map {
                Uso(it["nombre"] as String, (it["consumoG"] as Number).toLong(), (it["tortillaG"] as Number).toLong())
            },
        )
    }.getOrNull()

    private fun hoy() = LocalDate.now(ZoneId.of("America/Mexico_City")).toString()

    private fun hora() = LocalTime.now(ZoneId.of("America/Mexico_City")).toString().take(8)

    /** Cada teléfono pone su número al azar para no chocar con los de otros. */
    private fun nuevo(coleccion: String) =
        negocio.collection(coleccion).document(Random.nextInt(1, Int.MAX_VALUE).toString())

    private fun vigilar(tarea: Task<Void>) {
        tarea.addOnFailureListener { alFallar(NO_SE_PUDO) }
    }

    override fun entregar(tiendaId: Int, gramos: Long, devueltoG: Long, precioCentavos: Long, hora: String) =
        vigilar(
            nuevo("deliveries").set(
                mapOf(
                    "storeId" to tiendaId.toString(), "driverId" to uid, "gramos" to gramos,
                    "devueltoG" to devueltoG, "precioCentavos" to precioCentavos,
                    "fecha" to hoy(), "hora" to hora, "estadoConfirmacion" to "pendiente",
                ),
            ),
        )

    override fun responder(entregaId: Int, recibidoG: Long?, nota: String) {
        val cambios = mutableMapOf<String, Any>(
            "estadoConfirmacion" to if (recibidoG == null) "confirmada" else "con_diferencia",
            "nota" to nota,
        )
        if (recibidoG != null) cambios["gramosRecibidos"] = recibidoG
        vigilar(negocio.collection("deliveries").document(entregaId.toString()).update(cambios))
    }

    override fun pagar(
        tiendaId: Int,
        centavos: Long,
        forma: FormaPago,
        conComprobante: Boolean,
        porTienda: Boolean,
        hora: String,
    ) {
        // Solo el efectivo que recibe el repartidor queda confirmado de una vez.
        val confirmado = !porTienda && forma == FormaPago.EFECTIVO
        vigilar(
            nuevo("payments").set(
                mapOf(
                    "storeId" to tiendaId.toString(), "centavos" to centavos,
                    "metodo" to forma.name.lowercase(), "estado" to if (confirmado) "confirmado" else "por_verificar",
                    "registradoPor" to uid, "porTienda" to porTienda, "conComprobante" to conComprobante,
                    "fecha" to hoy(), "hora" to hora,
                ),
            ),
        )
    }

    override fun cargar(gramos: Long, hora: String, repartidorId: String) {
        val carga = mutableMapOf<String, Any>("gramos" to gramos, "hora" to hora, "fecha" to hoy(), "cargadaPor" to uid)
        if (repartidorId.isNotEmpty()) carga["driverId"] = repartidorId
        vigilar(nuevo("loads").set(carga))
    }

    override fun confirmarCarga(viajeId: Int) =
        vigilar(negocio.collection("loads").document(viajeId.toString()).update("confirmadaPor", uid))

    override fun pedirCambioDeCarga(
        viajeId: Int,
        anteriorG: Long,
        nuevoG: Long,
        motivo: String,
        fecha: String,
        porRepartidor: Boolean,
    ) =
        vigilar(
            nuevo("changeRequests").set(
                mapOf(
                    "loadId" to viajeId.toString(), "porRepartidor" to porRepartidor, "anteriorG" to anteriorG, "nuevoG" to nuevoG,
                    "motivo" to motivo, "fecha" to fecha, "estado" to "pendiente", "userId" to uid,
                ),
            ),
        )

    /** La respuesta y la corrección van juntas: las reglas no dejan una carga corregida sin solicitud. */
    override fun resolverCambio(solicitudId: Int, aprobar: Boolean) {
        val cambio = cambios.firstOrNull { it.id == solicitudId } ?: return
        val lote = negocio.firestore.batch()
        lote.update(
            negocio.collection("changeRequests").document(solicitudId.toString()),
            "estado", if (aprobar) "aprobada" else "rechazada",
        )
        val carga = cambio.viajeId
        if (aprobar && carga != null) {
            lote.update(
                negocio.collection("loads").document(carga.toString()),
                mapOf(
                    "gramos" to cambio.nuevoG,
                    "confirmadaPor" to FieldValue.delete(),
                    "correccionId" to solicitudId.toString(),
                ),
            )
        } else if (aprobar) {
            // No se toca el conteo: se anota la corrección de ese día.
            lote.set(
                nuevo("supplyMovements"),
                movimiento(cambio.insumoId, "correccion", cambio.nuevoG, cambio.fecha),
            )
        }
        vigilar(lote.commit())
    }

    private fun movimiento(insumoId: String, tipo: String, gramos: Long, fecha: String = hoy()) = mapOf(
        "insumoId" to insumoId, "tipo" to tipo, "gramos" to gramos,
        "fecha" to fecha, "hora" to hora(), "userId" to uid,
    )

    override fun entradaInsumo(insumoId: String, gramos: Long) =
        vigilar(nuevo("supplyMovements").set(movimiento(insumoId, "entrada", gramos)))

    /** El nombre del documento impide contar dos veces el mismo día. */
    override fun contarInsumo(insumoId: String, gramos: Long) =
        vigilar(
            negocio.collection("supplyMovements").document("conteo_${hoy()}_$insumoId")
                .set(movimiento(insumoId, "conteo", gramos)),
        )

    override fun pedirCambioDeInsumo(insumoId: String, anteriorG: Long, nuevoG: Long, motivo: String, fecha: String) =
        vigilar(
            nuevo("changeRequests").set(
                mapOf(
                    "insumoId" to insumoId, "anteriorG" to anteriorG, "nuevoG" to nuevoG,
                    "motivo" to motivo, "fecha" to fecha, "estado" to "pendiente", "userId" to uid,
                ),
            ),
        )

    override fun fijarFondo(centavos: Long) =
        vigilar(negocio.collection("days").document(hoy()).set(mapOf("fondo" to centavos, "userId" to uid)))

    override fun gastar(gasto: Gasto) =
        vigilar(
            nuevo("expenses").set(
                mapOf(
                    "categoria" to gasto.categoria.name, "centavos" to gasto.centavos, "nota" to gasto.nota,
                    "fecha" to gasto.fecha, "hora" to hora(), "quien" to gasto.quien.name,
                    "deCaja" to gasto.deCaja, "quienPago" to gasto.quienPago, "aQuien" to gasto.aQuien,
                    "foto" to gasto.foto, "userId" to uid,
                ),
            ),
        )

    override fun ajustar(ajustes: Ajustes) =
        vigilar(
            negocio.collection("config").document("tortilleria").set(
                mapOf(
                    "rendimientos" to ajustes.rendimientos, "nixtamaliza" to ajustes.nixtamaliza,
                    "precioMostrador" to ajustes.precioMostrador,
                ),
            ),
        )

    override fun cerrarRuta(devueltoG: Long, mermaG: Long, efectivoCentavos: Long, hora: String) =
        vigilar(
            negocio.collection("routes").document("${hoy()}_$uid").set(
                mapOf(
                    "driverId" to uid, "fecha" to hoy(), "hora" to hora, "devueltoG" to devueltoG,
                    "mermaG" to mermaG, "efectivoCentavos" to efectivoCentavos,
                    "cobradoCentavos" to datos.estado.efectivoCobrado, "gastosCentavos" to datos.estado.gastosDeRuta,
                ),
            ),
        )

    /** Necesita conexión: el corte solo lo escribe el servidor. */
    override fun hacerCorte(datos: Corte) {
        val enviar = mapOf(
            "negocio" to negocio.id, "producidoG" to datos.producidoG,
            "sobranteInicialG" to datos.sobranteInicialG, "sobranteFinalG" to datos.sobranteFinalG,
            "mermaG" to datos.mermaG, "precioCentavos" to datos.precioCentavos, "fondo" to datos.fondo,
            "gastos" to datos.gastos, "contado" to datos.contado,
            "usos" to datos.usos.map {
                mapOf("nombre" to it.nombre, "consumoG" to it.consumoG, "tortillaG" to it.tortillaG)
            },
        )
        funciones.getHttpsCallable("hacerCorte").call(enviar).addOnFailureListener {
            val dijo = (it as? FirebaseFunctionsException)
                ?.takeIf { e -> e.code != FirebaseFunctionsException.Code.UNAVAILABLE }?.message
            alFallar(dijo ?: "No hay conexión: el corte no se guardó.")
        }
    }

    override fun resolver(pagoId: Int, estado: EstadoPago) {
        pagos.firstOrNull { it.pago.id == pagoId }?.ids?.forEach {
            vigilar(negocio.collection("payments").document(it.toString()).update("estado", estado.name.lowercase()))
        }
    }
}
