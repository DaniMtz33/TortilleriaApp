package mx.tortilleria.app.feature.auth

import mx.tortilleria.app.R
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import mx.tortilleria.app.core.datos.AccesoViewModel
import mx.tortilleria.app.core.qr.compartirQr
import mx.tortilleria.app.core.qr.imagenQr
import mx.tortilleria.app.core.seguridad.Negocio
import mx.tortilleria.app.core.seguridad.Rol
import mx.tortilleria.app.core.ui.BotonGrande
import mx.tortilleria.app.core.ui.BotonMenu
import mx.tortilleria.app.core.ui.BotonSecundario
import mx.tortilleria.app.core.ui.CampoTexto
import mx.tortilleria.app.core.ui.Dato
import mx.tortilleria.app.core.ui.Pantalla
import mx.tortilleria.app.core.ui.Tarjeta

/** [clientes] son las tiendas o tortillerías, con su id y nombre. */
@Composable
fun Personal(acceso: AccesoViewModel, negocio: Negocio, clientes: List<Pair<Int, String>>, atras: () -> Unit) {
    var rol by rememberSaveable { mutableStateOf(Rol.ENCARGADO) }
    var nombre by rememberSaveable { mutableStateOf("") }
    var cliente by rememberSaveable { mutableStateOf<Int?>(null) }
    Pantalla("Personal y accesos", atras) {
        Tarjeta("Invitar") {
            listOf(Rol.ENCARGADO, Rol.REPARTIDOR, Rol.CLIENTE).forEach {
                if (it == rol) BotonGrande("✓ ${it.texto}") {} else BotonSecundario(it.texto) { rol = it }
            }
            if (rol == Rol.CLIENTE) {
                Text("¿De qué negocio es?")
                clientes.forEach { (id, cual) ->
                    if (id == cliente) BotonGrande("✓ $cual") {} else BotonSecundario(cual) { cliente = id }
                }
            }
            CampoTexto("Nombre de la persona", nombre) { nombre = it }
            val listo = nombre.isNotBlank() && (rol != Rol.CLIENTE || cliente != null)
            BotonGrande("Crear código de invitación", activo = listo) {
                acceso.invitar(rol, nombre, cliente.takeIf { rol == Rol.CLIENTE })
                nombre = ""
                cliente = null
            }
        }
        val gente = acceso.cuentas.lista.filter { it.negocio == negocio && it.rol != Rol.DUENO }
        if (gente.isEmpty()) Text("Todavía no has invitado a nadie.")
        gente.asReversed().forEach { persona ->
            Tarjeta("${persona.nombre} · ${persona.rol.texto}") {
                clientes.firstOrNull { it.first == persona.vinculoId }?.let { Dato("De", it.second) }
                when {
                    !persona.activa -> Text("Dado de baja.")
                    persona.codigo != null -> {
                        Dato("Código (se usa una vez)", persona.codigo)
                    }
                    else -> Text("Activo.")
                }
                BotonSecundario("Nuevo código (cambió de teléfono o olvidó su PIN)") {
                    acceso.renovarCodigo(persona.id)
                }
                if (persona.activa) BotonSecundario("Dar de baja") { acceso.darDeBaja(persona.id) }
            }
        }
    }
}

/** Un QR que se puede generar: [tipo] y [id] dicen de qué es. */
data class PuntoQr(val titulo: String, val tipo: String, val id: Int = 0)

@Composable
fun ListaQr(puntos: List<PuntoQr>, abrir: (PuntoQr) -> Unit, atras: () -> Unit) {
    Pantalla("Códigos QR", atras) {
        Text("Toca uno para verlo, imprimirlo o cambiarlo.")
        puntos.forEach { punto -> BotonMenu(R.drawable.ic_qr, punto.titulo) { abrir(punto) } }
    }
}

@Composable
fun VerQr(acceso: AccesoViewModel, negocio: Negocio, punto: PuntoQr, atras: () -> Unit) {
    val contexto = LocalContext.current
    var confirmar by rememberSaveable { mutableStateOf(false) }
    val texto = acceso.textoQr(negocio, punto.tipo, punto.id)
    val imagen = remember(texto, punto.titulo) { imagenQr(texto, punto.titulo) }
    Pantalla(punto.titulo, atras) {
        Image(imagen.asImageBitmap(), contentDescription = "Código QR de ${punto.titulo}", Modifier.fillMaxWidth())
        BotonGrande("Compartir o imprimir") { compartirQr(contexto, imagen, punto.titulo) }
        if (!confirmar) {
            BotonSecundario("Cambiar este código") { confirmar = true }
        } else {
            Text("La calcomanía anterior dejará de servir. ¿Cambiarlo?")
            BotonSecundario("Sí, cambiar") {
                acceso.cambiarQr(negocio, punto.tipo, punto.id)
                confirmar = false
            }
            BotonSecundario("No") { confirmar = false }
        }
    }
}
