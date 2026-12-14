package mx.tortilleria.app

import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import mx.tortilleria.app.core.calculo.Avisos
import mx.tortilleria.app.core.calculo.EventoMolino
import mx.tortilleria.app.core.datos.MolinoViewModel
import mx.tortilleria.app.core.datos.NubeMolino
import mx.tortilleria.app.core.seguridad.Rol

/** Las escuchas de un negocio, para cerrarlas al salir. */
interface Escuchas {
    fun cerrar()
}

/** El molino en Firestore: un documento por cada cosa que se hizo. */
class SincronizacionMolino(
    private val negocio: DocumentReference,
    private val uid: String,
    rol: Rol,
    cliente: Int?,
    datos: MolinoViewModel,
    alFallar: (String) -> Unit,
    alAvisar: (String) -> Unit,
) : NubeMolino, Escuchas {
    private val eventos = negocio.collection("molinoEvents")
    private val escucha = run {
        datos.conectar(this)
        // La tortillería solo puede pedir lo suyo.
        val consulta: Query = if (rol == Rol.CLIENTE) eventos.whereEqualTo("clienteId", cliente.toString()) else eventos
        var alDia = false
        consulta.addSnapshotListener(MetadataChanges.INCLUDE) { resultado, error ->
            if (error != null) alFallar("El servidor no aceptó el cambio.")
            if (resultado == null) return@addSnapshotListener
            datos.recibir(resultado.documents.mapNotNull { eventoDe(it) })
            if (alDia) {
                resultado.documentChanges.forEach {
                    val d = it.document
                    if (it.type == DocumentChange.Type.ADDED && !d.metadata.hasPendingWrites()) {
                        Avisos.de(rol, "molinoEvents", d.data, true)?.let(alAvisar)
                    }
                }
            }
            if (!resultado.metadata.isFromCache) alDia = true
        }
    }

    private val alFallarEnvio = alFallar

    private val escuchaQr = if (rol == Rol.DUENO || rol == Rol.REPARTIDOR) {
        escucharCalcomanias(negocio, datos.calcomanias, alFallar)
    } else {
        null
    }

    private val escuchaLocal = if (rol != Rol.CLIENTE) {
        escucharQrLocal(negocio, datos.calcomaniaLocal, alFallar)
    } else {
        null
    }

    override fun cerrar() {
        escuchaLocal?.remove()
        escucha.remove()
        escuchaQr?.remove()
    }

    @Suppress("UNCHECKED_CAST")
    private fun eventoDe(d: DocumentSnapshot): EventoMolino? = runCatching {
        EventoMolino(
            d.id.toInt(), d.getString("tipo")!!, d.getString("fecha")!!, d.getString("hora")!!,
            d.getString("clienteId").orEmpty(), d.get("datos") as Map<String, Any>, d.getLong("orden")!!,
        )
    }.getOrNull()

    override fun enviar(evento: EventoMolino) {
        eventos.document(evento.id.toString()).set(
            mapOf(
                "tipo" to evento.tipo, "fecha" to evento.fecha, "hora" to evento.hora,
                "clienteId" to evento.clienteId, "datos" to evento.datos, "orden" to evento.orden,
                "userId" to uid,
            ),
        ).addOnFailureListener { alFallarEnvio("El servidor no aceptó el cambio.") }
    }
}
