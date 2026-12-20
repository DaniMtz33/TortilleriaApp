package mx.tortilleria.app.core.ui

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/**
 * Manda el código de invitación con la app que elija el dueño. Tlaxcalli no envía nada por su
 * cuenta: solo abre el menú de compartir del teléfono.
 */
@Composable
fun BotonCompartirCodigo(nombre: String, codigo: String) {
    val contexto = LocalContext.current
    BotonSecundario("Compartir código", icono = IconoCompartir) {
        val mensaje = "Hola, $nombre. Tu código para entrar a Tlaxcalli es: $codigo\n" +
            "Abre la app, toca \"Tengo un código de invitación\" y escríbelo. Solo se usa una vez."
        val envio = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, mensaje)
        contexto.startActivity(Intent.createChooser(envio, "Compartir código"))
    }
}
