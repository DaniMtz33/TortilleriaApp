package mx.tortilleria.app.feature.auth

import mx.tortilleria.app.core.ui.Tarjeta
import mx.tortilleria.app.core.datos.NombreNegocio
import mx.tortilleria.app.core.ui.dibujoDeRol
import mx.tortilleria.app.core.ui.BotonEntrada
import mx.tortilleria.app.core.ui.PantallaBienvenida
import mx.tortilleria.app.core.ui.coloresDeCampo
import mx.tortilleria.app.core.ui.FormaDeCampo
import mx.tortilleria.app.core.ui.BotonSalida
import mx.tortilleria.app.core.ui.Huella
import mx.tortilleria.app.core.ui.BotonHuella
import androidx.compose.ui.platform.LocalContext
import mx.tortilleria.app.R
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import mx.tortilleria.app.core.datos.AccesoViewModel
import mx.tortilleria.app.core.seguridad.Acceso
import mx.tortilleria.app.core.seguridad.Cuenta
import mx.tortilleria.app.core.seguridad.DIGITOS_PIN
import mx.tortilleria.app.core.seguridad.Negocio
import mx.tortilleria.app.core.seguridad.Rol
import mx.tortilleria.app.core.seguridad.pinValido
import mx.tortilleria.app.core.ui.Aviso
import mx.tortilleria.app.core.ui.BotonGrande
import mx.tortilleria.app.core.ui.BotonMenu
import mx.tortilleria.app.core.ui.BotonSecundario
import mx.tortilleria.app.core.ui.CampoTexto
import mx.tortilleria.app.core.ui.Pantalla
import mx.tortilleria.app.core.ui.Portada

/** El PIN no se ve ni se guarda con el estado de la pantalla. */
@Composable
private fun CampoPin(etiqueta: String, valor: String, onCambio: (String) -> Unit) {
    OutlinedTextField(
        value = valor,
        onValueChange = { nuevo -> onCambio(nuevo.filter { it.isDigit() }.take(DIGITOS_PIN)) },
        label = { Text(etiqueta) },
        singleLine = true,
        shape = FormaDeCampo,
        colors = coloresDeCampo(),
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        modifier = Modifier.fillMaxWidth(),
    )
}

private fun mensaje(acceso: Acceso, que: String) = when (acceso) {
    is Acceso.Entro -> ""
    is Acceso.Incorrecto -> "$que incorrecto. Te quedan ${acceso.quedan} intentos."
    is Acceso.Bloqueado -> "Demasiados intentos. Espera ${acceso.minutos} minutos."
}

/** PIN nuevo escrito dos veces; devuelve el PIN solo si sirve y coincide. */
@Composable
private fun pinNuevo(): String? {
    var pin by remember { mutableStateOf("") }
    var otra by remember { mutableStateOf("") }
    CampoPin("Crea tu PIN de $DIGITOS_PIN números", pin) { pin = it }
    CampoPin("Repite tu PIN", otra) { otra = it }
    if (pin.length == DIGITOS_PIN && !pinValido(pin)) Aviso("Ese PIN es muy fácil de adivinar.")
    if (otra.length == DIGITOS_PIN && otra != pin) Aviso("Los dos PIN no son iguales.")
    return pin.takeIf { pinValido(it) && it == otra }
}

@Composable
fun Inicio(
    acceso: AccesoViewModel,
    ir: (String) -> Unit,
    abrirMiPantalla: (Cuenta) -> Unit,
    borrarTodo: () -> Unit,
) {
    val contexto = LocalContext.current
    var confirmarBorrado by rememberSaveable { mutableStateOf(false) }
    val cuenta = acceso.sesion
    if (cuenta == null) {
        Pantalla("Tlaxcalli") {
            Portada("Tlaxcalli", "Entra con tu cuenta.")
            BotonMenu(R.drawable.ic_tortilleria, "Tortillería") { ir("entrar/${Negocio.TORTILLERIA.name}") }
            BotonMenu(R.drawable.ic_molino, "Molino de masa") { ir("entrar/${Negocio.MOLINO.name}") }
            BotonSecundario("Tengo un código de invitación") { ir("codigo") }
        }
    } else {
        PantallaBienvenida(NombreNegocio.paraMostrar(contexto, cuenta.negocio), "Hola, ${cuenta.nombre}") {
            BotonEntrada("Entrar a mi pantalla", principal = true, dibujo = dibujoDeRol(cuenta.rol)) { abrirMiPantalla(cuenta) }
            BotonHuella(comoEntrada = true)
            if (cuenta.rol == Rol.DUENO) {
                val molino = cuenta.negocio == Negocio.TORTILLERIA
                val otro = if (molino) Negocio.MOLINO else Negocio.TORTILLERIA
                val cual = if (molino) "molino de masa" else "tortillería"
                val dibujo = if (molino) R.drawable.ic_molino else R.drawable.ic_tortilleria
                if (acceso.cuentas.otroDe(cuenta) != null) {
                    BotonEntrada("Ir a mi $cual", dibujo = dibujo) { acceso.irAOtroNegocio()?.let(abrirMiPantalla) }
                } else if (acceso.cuentas.duenoDe(otro) == null) {
                    BotonEntrada("También tengo ${if (molino) "un molino de masa" else "una tortillería"}", dibujo = dibujo) {
                        acceso.irAOtroNegocio()?.let(abrirMiPantalla)
                    }
                }
            }
            BotonSalida("Cerrar sesión") {
                confirmarBorrado = false
                Huella.activar(contexto, false)
                acceso.cerrarSesion()
            }
            if (cuenta.rol == Rol.DUENO) {
                if (!confirmarBorrado) {
                    BotonSalida("Borrar y empezar de nuevo (prueba)") { confirmarBorrado = true }
                } else {
                    Aviso("Se borran datos, cuentas y códigos QR. No se puede deshacer.")
                    BotonSecundario("Sí, borrar todo") {
                        confirmarBorrado = false
                        borrarTodo()
                    }
                    BotonSecundario("No borrar") { confirmarBorrado = false }
                }
            }
        }
    }
}

@Composable
fun EntrarNegocio(
    acceso: AccesoViewModel,
    negocio: Negocio,
    elegir: (Int) -> Unit,
    entro: (Cuenta) -> Unit,
    atras: () -> Unit,
) {
    var nombre by rememberSaveable { mutableStateOf("") }
    Pantalla(negocio.texto, atras) {
        if (acceso.cuentas.duenoDe(negocio) == null) {
            Tarjeta(null) {
                Text("Todavía no hay dueño en este teléfono. Si tú eres el dueño, crea tu cuenta.")
                CampoTexto("Tu nombre completo", nombre) { nombre = it }
                val pin = pinNuevo()
                BotonGrande("Crear mi cuenta de dueño", activo = nombre.isNotBlank() && pin != null) {
                    acceso.crearDueno(negocio, nombre, pin!!)?.let(entro)
                }
        }
        } else {
            Text("¿Quién eres?")
            acceso.cuentas.lista.filter { it.negocio == negocio && it.activa && !it.pendiente }.forEach {
                BotonMenu(if (it.rol == Rol.DUENO) R.drawable.ic_dueno else R.drawable.ic_persona, "${it.nombre} · ${it.rol.texto}") { elegir(it.id) }
            }
            Text("¿No apareces? Pide tu código al dueño y entra con \"Tengo un código\".")
        }
    }
}

@Composable
fun PonerPin(acceso: AccesoViewModel, id: Int, entro: (Cuenta) -> Unit, atras: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf("") }
    val cuenta = acceso.cuentas.lista.firstOrNull { it.id == id } ?: return
    Pantalla(cuenta.nombre, atras) {
        Tarjeta(null) {
            CampoPin("Tu PIN", pin) { pin = it }
            if (error.isNotEmpty()) Aviso(error)
            BotonGrande("Entrar", activo = pin.length == DIGITOS_PIN) {
                val resultado = acceso.entrar(id, pin)
                pin = ""
                error = mensaje(resultado, "PIN")
                if (resultado is Acceso.Entro) entro(resultado.cuenta)
            }
        }
    }
}

@Composable
fun UsarCodigo(acceso: AccesoViewModel, entro: (Cuenta) -> Unit, atras: () -> Unit) {
    var codigo by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf("") }
    Pantalla("Código de invitación", atras) {
        Tarjeta(null) {
            CampoTexto("Código que te dio el dueño", codigo) { codigo = it.uppercase().take(8) }
            val pin = pinNuevo()
            if (error.isNotEmpty()) Aviso(error)
            BotonGrande("Activar mi acceso", activo = codigo.length == 8 && pin != null) {
                val resultado = acceso.activar(codigo, pin!!) ?: return@BotonGrande
                error = mensaje(resultado, "Código")
                if (resultado is Acceso.Entro) entro(resultado.cuenta)
            }
        }
    }
}
