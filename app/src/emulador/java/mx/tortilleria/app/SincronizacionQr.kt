package mx.tortilleria.app

import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import mx.tortilleria.app.core.qr.Calcomanias

/** Las fichas de las calcomanías: el dueño las escribe y el repartidor las lee. */
fun escucharCalcomanias(negocio: DocumentReference, destino: Calcomanias, alFallar: (String) -> Unit): ListenerRegistration {
    val fichas = negocio.collection("stickers")
    destino.guardar = { id, ficha ->
        fichas.document(id.toString()).set(mapOf("ficha" to ficha))
            .addOnFailureListener { alFallar("El servidor no aceptó el cambio.") }
    }
    return fichas.addSnapshotListener(MetadataChanges.INCLUDE) { resultado, error ->
        if (error != null) alFallar("El servidor no aceptó el cambio.")
        if (resultado == null) return@addSnapshotListener
        destino.fichas = resultado.documents.mapNotNull { d ->
            val id = d.id.toIntOrNull() ?: return@mapNotNull null
            id to (d.getString("ficha") ?: return@mapNotNull null)
        }.toMap()
        if (!resultado.metadata.isFromCache) destino.alDia = true
    }
}
