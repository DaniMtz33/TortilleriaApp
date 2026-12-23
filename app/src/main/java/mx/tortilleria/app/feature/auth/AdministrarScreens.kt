package mx.tortilleria.app.feature.auth

import androidx.compose.material3.MaterialTheme
import mx.tortilleria.app.core.ui.BotonCompacto
import mx.tortilleria.app.core.ui.IconoCompartir
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.shadow
import mx.tortilleria.app.core.qr.compartirHoja
import mx.tortilleria.app.core.ui.Nota
import mx.tortilleria.app.core.ui.CampoNumero
import mx.tortilleria.app.core.datos.NombreNegocio
import mx.tortilleria.app.core.ui.BotonCompartirCodigo
import mx.tortilleria.app.core.ui.EstadoVacio
import mx.tortilleria.app.core.ui.Opciones
import mx.tortilleria.app.core.ui.BotonSalida
import mx.tortilleria.app.core.seguridad.fichaQr
import mx.tortilleria.app.core.qr.Calcomanias
import mx.tortilleria.app.core.calculo.textoQr
import androidx.compose.runtime.LaunchedEffect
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
            Opciones(listOf(Rol.ENCARGADO, Rol.REPARTIDOR, Rol.CLIENTE), rol, { it.texto }) { rol = it }
            if (rol == Rol.CLIENTE) {
                Text("¿De qué negocio es?")
                Opciones(clientes, clientes.firstOrNull { it.first == cliente }, { it.second }) { cliente = it.first }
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
        if (gente.isEmpty()) {
            EstadoVacio(R.drawable.ic_personal, "Todavía no has invitado a nadie.", "Crea un código y dáselo a la persona.", completo = false)
        }
        gente.asReversed().forEach { persona ->
            Tarjeta("${persona.nombre} · ${persona.rol.texto}") {
                clientes.firstOrNull { it.first == persona.vinculoId }?.let { Dato("De", it.second) }
                when {
                    !persona.activa -> Text("Dado de baja.")
                    persona.codigo != null -> {
                        Dato("Código (se usa una vez)", persona.codigo)
                        BotonCompartirCodigo(persona.nombre, persona.codigo)
                    }
                    else -> Text("Activo.")
                }
                BotonCompacto("Nuevo código (cambió de teléfono o olvidó su PIN)") {
                    acceso.renovarCodigo(persona.id)
                }
                if (persona.activa) BotonSalida("Dar de baja") { acceso.darDeBaja(persona.id) }
            }
        }
    }
}

/** Un QR que se puede generar: [tipo] y [id] dicen de qué es. */
data class PuntoQr(val titulo: String, val tipo: String, val id: Int = 0, val telefono: String = "") {
    /** Lo que dice arriba de la estampa. */
    val enEstampa get() = if (tipo == "local") "Entrada y salida" else titulo
}

@Composable
fun ListaQr(
    negocio: Negocio,
    puntos: List<PuntoQr>,
    textoDe: (PuntoQr) -> String?,
    preparar: (PuntoQr) -> Unit,
    guardarNombre: (String) -> Unit,
    abrir: (PuntoQr) -> Unit,
    sinQr: List<Pair<Int, String>>,
    darQr: (Int) -> Unit,
    atras: () -> Unit,
) {
    val contexto = LocalContext.current
    val actual = NombreNegocio.de(contexto, negocio).orEmpty()
    var nombre by rememberSaveable(actual) { mutableStateOf(actual) }
    var preparando by rememberSaveable { mutableStateOf(false) }
    Pantalla("Códigos QR", atras) {
        Tarjeta("Nombre en las estampas") {
            CampoTexto(if (negocio == Negocio.MOLINO) "Nombre de tu molino" else "Nombre de tu tortillería", nombre) {
                nombre = it
            }
            BotonGrande("Guardar nombre", activo = nombre.isNotBlank() && nombre.trim() != actual) {
                guardarNombre(nombre.trim())
            }
        }
        BotonGrande("Hoja para imprimir (PDF)") {
            val textos = puntos.map { it to textoDe(it) }
            preparando = textos.any { it.second == null }
            if (preparando) {
                textos.filter { it.second == null }.forEach { preparar(it.first) }
            } else {
                val abajo = NombreNegocio.paraMostrar(contexto, negocio)
                compartirHoja(contexto, textos.map { imagenQr(contexto, it.second!!, it.first.enEstampa, abajo) })
            }
        }
        if (preparando) Nota("Preparando los códigos. Vuelve a tocar en un momento.")
        Text("Toca uno para verlo, imprimirlo o cambiarlo.")
        puntos.forEach { punto -> BotonMenu(R.drawable.ic_qr, punto.titulo) { abrir(punto) } }
        if (sinQr.isNotEmpty()) {
            Tarjeta("Tiendas sin QR") {
                sinQr.forEach { (id, tienda) -> BotonSecundario("Crear QR de $tienda") { darQr(id) } }
            }
        }
    }
}

@Composable
fun VerQr(
    acceso: AccesoViewModel,
    negocio: Negocio,
    punto: PuntoQr,
    calcomanias: Calcomanias,
    editar: (String, String) -> Unit,
    atras: () -> Unit,
) {
    val contexto = LocalContext.current
    var confirmar by rememberSaveable { mutableStateOf(false) }
    // Con servidor se comparte, para que la lea el teléfono de otra persona.
    val compartida = calcomanias.enServidor
    val texto = if (compartida) {
        calcomanias.fichas[punto.id]?.let { textoQr(negocio.name, punto.tipo, punto.id, it) }
    } else {
        acceso.textoQr(negocio, punto.tipo, punto.id)
    }
    if (compartida && calcomanias.alDia && texto == null) {
        LaunchedEffect(punto.id) { calcomanias.guardar?.invoke(punto.id, fichaQr()) }
    }
    Pantalla(punto.titulo, atras) {
        if (texto == null) {
            Text("Preparando el código. La primera vez hace falta internet.")
            return@Pantalla
        }
        val abajo = NombreNegocio.paraMostrar(contexto, negocio)
        val imagen = remember(texto, punto.titulo, abajo) { imagenQr(contexto, texto, punto.enEstampa, abajo) }
        Image(
            imagen.asImageBitmap(),
            contentDescription = "Código QR de ${punto.titulo}",
            Modifier.fillMaxWidth().padding(horizontal = 8.dp).shadow(6.dp, RoundedCornerShape(22.dp)),
        )
        BotonGrande("Compartir o imprimir", icono = IconoCompartir) { compartirQr(contexto, imagen, punto.titulo) }
        if (punto.tipo != "local") {
            var nombre by rememberSaveable(punto.titulo) { mutableStateOf(punto.titulo) }
            var telefono by rememberSaveable(punto.telefono) { mutableStateOf(punto.telefono) }
            Tarjeta("Editar datos") {
                CampoTexto("Nombre", nombre) { nombre = it }
                CampoNumero("Teléfono", telefono) { telefono = it }
                Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background, RoundedCornerShape(12.dp)).padding(12.dp)) {
                    Nota("La estampa ya impresa sigue sirviendo; imprime otra si quieres el nombre nuevo.")
                }
                BotonGrande(
                    "Guardar cambios",
                    activo = nombre.isNotBlank() &&
                        (nombre.trim() != punto.titulo || telefono.trim() != punto.telefono),
                ) { editar(nombre.trim(), telefono.trim()) }
            }
        }
        if (!confirmar) {
            BotonSecundario("Cambiar este código") { confirmar = true }
        } else {
            Text("La calcomanía anterior dejará de servir. ¿Cambiarlo?")
            BotonSecundario("Sí, cambiar") {
                if (compartida) calcomanias.guardar?.invoke(punto.id, fichaQr())
                else acceso.cambiarQr(negocio, punto.tipo, punto.id)
                confirmar = false
            }
            BotonSecundario("No") { confirmar = false }
        }
    }
}
