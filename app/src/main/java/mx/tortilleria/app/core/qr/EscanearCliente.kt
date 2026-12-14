package mx.tortilleria.app.core.qr

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import mx.tortilleria.app.core.calculo.clienteDelQr
import mx.tortilleria.app.core.ui.Aviso
import mx.tortilleria.app.core.ui.Pantalla

/** Lee la calcomanía de una tienda o tortillería y, si es de las propias, pasa a ella. */
@Composable
fun EscanearCliente(
    titulo: String,
    negocio: String,
    tipo: String,
    calcomanias: Calcomanias,
    elegir: (Int) -> Unit,
    atras: () -> Unit,
) {
    Pantalla(titulo, atras) {
        var listo by remember { mutableStateOf(false) }
        var ajeno by remember { mutableStateOf(false) }
        Text("Apunta la cámara a la calcomanía.")
        LectorQr { leido ->
            val id = clienteDelQr(leido, negocio, tipo, calcomanias.fichas)
            if (id == null) {
                ajeno = true
            } else if (!listo) {
                listo = true
                elegir(id)
            }
        }
        if (ajeno) Aviso("Ese código no es de ninguno de tus clientes, o ya se cambió.")
    }
}
