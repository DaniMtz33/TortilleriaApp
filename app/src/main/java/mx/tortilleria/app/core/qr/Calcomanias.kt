package mx.tortilleria.app.core.qr

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Las fichas de las calcomanías que se comparten por el servidor, para que las lea otro teléfono. */
class Calcomanias {
    var fichas by mutableStateOf<Map<Int, String>>(emptyMap())

    /** Ya contestó el servidor: antes no se crea ninguna, para no anular una ya impresa. */
    var alDia by mutableStateOf(false)

    /** Nulo sin servidor. */
    var guardar by mutableStateOf<((Int, String) -> Unit)?>(null)

    val enServidor get() = guardar != null

    fun quitar() {
        guardar = null
        alDia = false
        fichas = emptyMap()
    }
}
