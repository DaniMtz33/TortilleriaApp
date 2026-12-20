package mx.tortilleria.app.core.qr

import mx.tortilleria.app.core.ui.AvisoCentrado
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import mx.tortilleria.app.core.calculo.clienteDelQr
import mx.tortilleria.app.core.ui.Aviso
import mx.tortilleria.app.core.ui.Pantalla

/**
 * Entrada y salida solo con el QR pegado en el local (RF-04). Devuelve cómo pedirlo: se le pasa
 * lo que hay que hacer cuando la cámara lo lea. Sin servidor (demostración) se hace de una vez.
 */
@Composable
fun conQrDelLocal(negocio: String, local: Calcomanias): (() -> Unit) -> Unit {
    var pendiente by remember { mutableStateOf<(() -> Unit)?>(null) }
    if (pendiente != null) {
        Dialog(onDismissRequest = { pendiente = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Pantalla("Escanear el local", { pendiente = null }) {
                var ajeno by remember { mutableStateOf(false) }
                if (local.fichas.isEmpty()) {
                    AvisoCentrado("El dueño todavía no genera el QR del local.") { pendiente = null }
                } else {
                    Text("Apunta la cámara al QR que está en el local.")
                    LectorQr { leido ->
                        if (clienteDelQr(leido, negocio, "local", local.fichas) == null) {
                            ajeno = true
                        } else {
                            val hacer = pendiente
                            pendiente = null
                            hacer?.invoke()
                        }
                    }
                    if (ajeno) Aviso("Ese no es el QR de este local, o ya se cambió.")
                }
            }
        }
    }
    return { hacer -> if (local.enServidor) pendiente = hacer else hacer() }
}
