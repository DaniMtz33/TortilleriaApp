package mx.tortilleria.app

import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random
import mx.tortilleria.app.core.calculo.EntregaFechada
import mx.tortilleria.app.core.calculo.PagoJunto
import mx.tortilleria.app.core.calculo.Reporte
import mx.tortilleria.app.core.calculo.Sincronia
import mx.tortilleria.app.core.datos.Nube
import mx.tortilleria.app.core.modelo.CierreRuta
import mx.tortilleria.app.core.modelo.Corte
import mx.tortilleria.app.core.modelo.Uso
import mx.tortilleria.app.core.datos.PrototipoViewModel
import mx.tortilleria.app.core.modelo.Confirmacion
import mx.tortilleria.app.core.modelo.Entrega
import mx.tortilleria.app.core.modelo.EstadoPago
import mx.tortilleria.app.core.modelo.EstadoSolicitud
import mx.tortilleria.app.core.modelo.FormaPago
import mx.tortilleria.app.core.modelo.Solicitud
import mx.tortilleria.app.core.modelo.Viaje
import mx.tortilleria.app.core.seguridad.Rol

private const val NO_SE_PUDO = "El servidor no aceptó el cambio."

/** Los datos del día en Firestore. Sin conexión, lo escrito se guarda en el teléfono y sube después. */
class Sincronizacion(
    private val negocio: DocumentReference,
    private val funciones: FirebaseFunctions,
    private val uid: String,
    rol: Rol,
    cliente: Int?,
    private val datos: PrototipoViewModel,
    private val alFallar: (String) -> Unit,
) : Nube {
    private var entregas = emptyList<EntregaFechada>()
    private var pagos = emptyList<PagoJunto>()
    private var viajes = emptyList<Viaje>()
    private var cambios = emptyList<Solicitud>()
    private val escuchas = mutableListOf<ListenerRegistration>()

    init {
        datos.nube = this
        if (rol != Rol.CLIENTE) escucharCargas(rol)
        if (rol != Rol.ENCARGADO) escucharVentas(rol, cliente)
    }

    private fun escucharCargas(rol: Rol) {
        escuchas += escuchar(negocio.collection("loads").whereEqualTo("fecha", hoy())) { docs ->
            viajes = docs.mapNotNull { viajeDe(it) }.sortedBy { it.hora }
            datos.recibirCargas(viajes, cambios)
        }
        var cierres: Query = negocio.collection("routes").whereEqualTo("fecha", hoy())
        if (rol == Rol.REPARTIDOR) cierres = cierres.whereEqualTo("driverId", uid)
        escuchas += escuchar(cierres) { docs -> datos.recibirCierres(docs.mapNotNull { cierreDe(it) }) }
        if (rol == Rol.REPARTIDOR) return
        escuchas += escuchar(negocio.collection("cashCuts").whereEqualTo("fecha", hoy())) { docs ->
            datos.recibirCorte(docs.firstOrNull()?.let { corteDe(it) })
        }
        escuchas += escuchar(negocio.collection("changeRequests").whereEqualTo("fecha", hoy())) { docs ->
            cambios = docs.mapNotNull { cambioDe(it) }
            datos.recibirCargas(viajes, cambios)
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
        escuchas += escuchar(dePagos) { docs ->
            pagos = Sincronia.juntar(docs.mapNotNull { reporteDe(it) })
            datos.recibir(entregas, pagos)
        }
    }

    private fun escuchar(consulta: Query, guardar: (List<DocumentSnapshot>) -> Unit) =
        consulta.addSnapshotListener { resultado, error ->
            if (error != null) alFallar(NO_SE_PUDO)
            if (resultado != null) {
                guardar(resultado.documents)
            }
        }

    fun cerrar() = escuchas.forEach { it.remove() }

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
        Viaje(d.id.toInt(), d.getLong("gramos")!!, d.getString("hora")!!, d.getString("confirmadaPor") != null)
    }.getOrNull()

    private fun cambioDe(d: DocumentSnapshot): Solicitud? = runCatching {
        Solicitud(
            id = d.id.toInt(),
            insumoId = "",
            anteriorG = d.getLong("anteriorG")!!,
            nuevoG = d.getLong("nuevoG")!!,
            motivo = d.getString("motivo")!!,
            fecha = d.getString("fecha")!!,
            estado = EstadoSolicitud.valueOf(d.getString("estado")!!.uppercase()),
            viajeId = d.getString("loadId")!!.toInt(),
        )
    }.getOrNull()

    private fun cierreDe(d: DocumentSnapshot): CierreRuta? = runCatching {
        CierreRuta(d.getLong("devueltoG")!!, d.getLong("mermaG")!!, d.getLong("efectivoCentavos")!!)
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

    override fun cargar(gramos: Long, hora: String) =
        vigilar(nuevo("loads").set(mapOf("gramos" to gramos, "hora" to hora, "fecha" to hoy(), "cargadaPor" to uid)))

    override fun confirmarCarga(viajeId: Int) =
        vigilar(negocio.collection("loads").document(viajeId.toString()).update("confirmadaPor", uid))

    override fun pedirCambioDeCarga(viajeId: Int, anteriorG: Long, nuevoG: Long, motivo: String, fecha: String) =
        vigilar(
            nuevo("changeRequests").set(
                mapOf(
                    "loadId" to viajeId.toString(), "anteriorG" to anteriorG, "nuevoG" to nuevoG,
                    "motivo" to motivo, "fecha" to fecha, "estado" to "pendiente", "userId" to uid,
                ),
            ),
        )

    /** La respuesta y la corrección van juntas: las reglas no dejan una sin la otra. */
    override fun resolverCambioDeCarga(solicitudId: Int, aprobar: Boolean) {
        val cambio = cambios.firstOrNull { it.id == solicitudId } ?: return
        val pedido = negocio.collection("changeRequests").document(solicitudId.toString())
        val lote = negocio.firestore.batch()
        lote.update(pedido, "estado", if (aprobar) "aprobada" else "rechazada")
        if (aprobar) {
            lote.update(
                negocio.collection("loads").document(cambio.viajeId.toString()),
                mapOf(
                    "gramos" to cambio.nuevoG,
                    "confirmadaPor" to FieldValue.delete(),
                    "correccionId" to solicitudId.toString(),
                ),
            )
        }
        vigilar(lote.commit())
    }

    override fun cerrarRuta(devueltoG: Long, mermaG: Long, efectivoCentavos: Long, hora: String) =
        vigilar(
            negocio.collection("routes").document("${hoy()}_$uid").set(
                mapOf(
                    "driverId" to uid, "fecha" to hoy(), "hora" to hora, "devueltoG" to devueltoG,
                    "mermaG" to mermaG, "efectivoCentavos" to efectivoCentavos,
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
