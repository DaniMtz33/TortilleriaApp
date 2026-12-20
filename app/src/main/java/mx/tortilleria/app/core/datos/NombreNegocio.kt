package mx.tortilleria.app.core.datos

import android.content.Context
import androidx.compose.runtime.mutableStateMapOf
import mx.tortilleria.app.core.seguridad.Negocio

/**
 * Cómo se llama la tortillería o el molino, para saludar y para las estampas.
 * Nulo: todavía no se sabe. Vacío: el dueño no le ha puesto nombre.
 */
object NombreNegocio {
    private val vistos = mutableStateMapOf<Negocio, String>()

    private fun memoria(contexto: Context) = contexto.getSharedPreferences("negocios", Context.MODE_PRIVATE)

    fun de(contexto: Context, negocio: Negocio): String? =
        vistos[negocio] ?: memoria(contexto).getString(negocio.name, null)

    fun paraMostrar(contexto: Context, negocio: Negocio): String =
        de(contexto, negocio).takeUnless { it.isNullOrBlank() } ?: negocio.texto

    fun guardar(contexto: Context, negocio: Negocio, nombre: String) {
        vistos[negocio] = nombre
        memoria(contexto).edit().putString(negocio.name, nombre).apply()
    }

    fun olvidar(contexto: Context) {
        vistos.clear()
        memoria(contexto).edit().clear().apply()
    }
}
