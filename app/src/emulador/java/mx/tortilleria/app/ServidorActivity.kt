package mx.tortilleria.app

import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import mx.tortilleria.app.core.ui.BotonCompacto
import mx.tortilleria.app.core.ui.IconoOcultar
import mx.tortilleria.app.core.ui.IconoVer
import mx.tortilleria.app.core.datos.NombreNegocio
import mx.tortilleria.app.core.ui.dibujoDeRol
import mx.tortilleria.app.core.ui.BotonCompartirCodigo
import mx.tortilleria.app.core.ui.IconoLlave
import mx.tortilleria.app.core.ui.BotonEntrada
import mx.tortilleria.app.core.ui.PantallaBienvenida
import mx.tortilleria.app.core.ui.EstadoVacio
import mx.tortilleria.app.core.ui.Opciones
import mx.tortilleria.app.core.ui.coloresDeCampo
import mx.tortilleria.app.core.ui.FormaDeCampo
import mx.tortilleria.app.core.ui.BotonSalida
import androidx.compose.ui.text.input.VisualTransformation
import mx.tortilleria.app.core.ui.Huella
import mx.tortilleria.app.core.ui.BotonHuella
import mx.tortilleria.app.R
import android.Manifest
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import mx.tortilleria.app.core.datos.AccesoViewModel
import mx.tortilleria.app.core.datos.MolinoViewModel
import mx.tortilleria.app.core.datos.PrototipoViewModel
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
import mx.tortilleria.app.core.ui.Dato
import mx.tortilleria.app.core.ui.Pantalla
import mx.tortilleria.app.core.ui.Portada
import mx.tortilleria.app.core.ui.Tarjeta

/** La misma app, pero el acceso lo valida el servidor. Los datos del día siguen en el teléfono. */
class ServidorActivity : MainActivity() {
    private val servidor by lazy { Servidor.de(applicationContext) }

    private val datos by lazy { ViewModelProvider(this)[PrototipoViewModel::class.java] }
    private val molino by lazy { ViewModelProvider(this)[MolinoViewModel::class.java] }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        seguirDentro()
    }

    /** Quien no cerró sesión entra sin volver a poner nada. */
    private fun seguirDentro() {
        val s = servidor.abierta() ?: return
        val acceso = ViewModelProvider(this)[AccesoViewModel::class.java]
        ServidorActivity.negocio = s.negocio
        acceso.entrarDesdeServidor(Cuenta(0, negocioDe(s.negocio), s.rol, s.nombre, s.cliente))
        // Si Android destruyó la pantalla, los datos son nuevos aunque el servidor siga escuchando a los de antes.
        if (datos.nube == null && molino.nube == null) sincronizar(s)
        lifecycleScope.launch {
            if (!servidor.sigueActivo(s)) {
                servidor.salir()
                datos.desconectar()
                molino.desconectar()
                acceso.cerrarSesion()
                Toast.makeText(this@ServidorActivity, "Tu acceso ya no está activo.", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun sincronizar(s: Servidor.Abierta) {
        val contexto = applicationContext
        servidor.sincronizar(s.negocio, s.rol, s.cliente, datos, molino) { mensaje ->
            Toast.makeText(contexto, mensaje, Toast.LENGTH_LONG).show()
        }
    }

    override fun guardarNombreNegocio(negocio: Negocio, nombre: String) =
        servidor.guardarNombreNegocio(ServidorActivity.negocio, negocio, nombre)

    override fun cerrarSesionCompleta() {
        servidor.salir()
        datos.desconectar()
        molino.desconectar()
        super.cerrarSesionCompleta()
    }

    @Composable
    override fun PantallaAcceso(
        acceso: AccesoViewModel,
        ir: (String) -> Unit,
        abrir: (Cuenta) -> Unit,
        entro: (Cuenta) -> Unit,
        borrarTodo: () -> Unit,
    ) {
        Acceso(servidor, datos, molino, acceso, abrir) { idNegocio, cuenta ->
            negocio = idNegocio
            val sesion = Servidor.Abierta(idNegocio, cuenta.nombre, cuenta.rol, cuenta.vinculoId)
            servidor.recordarSesion(sesion)
            sincronizar(sesion)
            acceso.entrarDesdeServidor(cuenta)
            entro(cuenta)
        }
    }

    @Composable
    override fun PantallaPersonal(
        acceso: AccesoViewModel,
        negocio: Negocio,
        clientes: List<Pair<Int, String>>,
        atras: () -> Unit,
    ) {
        PersonalServidor(servidor, ServidorActivity.negocio, clientes, atras)
    }

    private companion object {
        /** Id del negocio de quien está dentro; sobrevive si la pantalla se vuelve a crear. */
        var negocio = ""
    }
}

/** Ejecuta un pedido al servidor y convierte los errores en palabras sencillas. */
private class Pedido(private val lanzar: (suspend () -> Unit) -> Unit) {
    var ocupado by mutableStateOf(false)
    var error by mutableStateOf("")

    fun hacer(que: suspend () -> Unit) {
        if (ocupado) return
        ocupado = true
        error = ""
        lanzar {
            try {
                que()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = enPalabras(e)
            } finally {
                ocupado = false
            }
        }
    }

    private fun enPalabras(e: Exception) = when {
        e is FaltaActivacion -> e.message.orEmpty()
        e is FirebaseNetworkException -> "No hay conexión con el servidor."
        e is FirebaseFunctionsException && e.code == FirebaseFunctionsException.Code.UNAVAILABLE ->
            "No hay conexión con el servidor."
        e is FirebaseFunctionsException -> e.message ?: "No se pudo."
        e is FirebaseAuthException && e.errorCode == "ERROR_EMAIL_ALREADY_IN_USE" -> "Ese correo ya tiene cuenta."
        e is FirebaseAuthException -> "Correo o contraseña incorrectos."
        else -> "No se pudo. Revisa la conexión."
    }
}

@Composable
private fun pedido(): Pedido {
    val alcance = rememberCoroutineScope()
    return remember { Pedido { bloque -> alcance.launch { bloque() } } }
}

@Composable
private fun CampoClave(etiqueta: String, valor: String, numeros: Boolean, onCambio: (String) -> Unit) {
    // Empieza oculta; se puede ver para revisar lo que se escribió.
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = valor,
        onValueChange = { nuevo ->
            onCambio(if (numeros) nuevo.filter { it.isDigit() }.take(DIGITOS_PIN) else nuevo.take(100))
        },
        label = { Text(etiqueta) },
        singleLine = true,
        shape = FormaDeCampo,
        colors = coloresDeCampo(),
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(if (visible) IconoOcultar else IconoVer, if (visible) "Ocultar" else "Ver")
            }
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = if (numeros) KeyboardType.NumberPassword else KeyboardType.Password,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * Los tres campos del nombre. Devuelve "nombres|paterno|materno", o nulo mientras falte
 * el nombre o el apellido paterno (hay quien no tiene materno).
 */
@Composable
private fun camposNombre(): String? {
    var nombres by rememberSaveable { mutableStateOf("") }
    var paterno by rememberSaveable { mutableStateOf("") }
    var materno by rememberSaveable { mutableStateOf("") }
    CampoTexto("Nombre(s)", nombres) { nombres = it.replace("|", "") }
    CampoTexto("Apellido paterno", paterno) { paterno = it.replace("|", "") }
    CampoTexto("Apellido materno", materno) { materno = it.replace("|", "") }
    if (nombres.isBlank() || paterno.isBlank()) return null
    return listOf(nombres, paterno, materno).joinToString("|") { it.trim() }
}

private fun cuentaDe(persona: Persona) =
    Cuenta(0, negocioDe(persona.negocio), persona.rol, persona.nombre, persona.cliente)

@Composable
private fun Acceso(
    servidor: Servidor,
    datos: PrototipoViewModel,
    molino: MolinoViewModel,
    acceso: AccesoViewModel,
    abrir: (Cuenta) -> Unit,
    dentro: (String, Cuenta) -> Unit,
) {
    var paso by rememberSaveable { mutableStateOf("inicio") }
    val cuenta = acceso.sesion
    val red = pedido()
    val atras = {
        paso = "inicio"
        red.error = ""
    }

    // Sin sesión en la app tampoco queda sesión en el servidor.
    LaunchedEffect(cuenta == null, paso) {
        if (cuenta == null && paso == "inicio") {
            servidor.salir()
            datos.desconectar()
            molino.desconectar()
        }
    }

    val entrar = { respuesta: Respuesta ->
        when (respuesta) {
            is Respuesta.No -> red.error = respuesta.mensaje
            is Respuesta.Entro -> {
                paso = "inicio"
                dentro(respuesta.persona.negocio, cuentaDe(respuesta.persona))
            }
        }
    }

    when {
        cuenta != null -> {
            var falta by remember { mutableStateOf(servidor.faltaNombreDueno()) }
            val esDueno = cuenta.rol == Rol.DUENO
            val nombre = servidor.nombreDueno().takeIf { esDueno && !falta } ?: cuenta.nombre
            val contexto = LocalContext.current
            val cerrarSesion = {
                Huella.activar(contexto, false)
                servidor.salir()
                datos.desconectar()
                molino.desconectar()
                acceso.cerrarSesion()
                atras()
            }
            LaunchedEffect(Unit) {
                if (esDueno && falta) {
                    servidor.refrescarCuenta()
                    falta = servidor.faltaNombreDueno()
                }
            }
            var escritoNegocio by rememberSaveable { mutableStateOf("") }
            // Se pregunta una sola vez.
            if (esDueno && !falta && NombreNegocio.de(contexto, cuenta.negocio) == "") {
                Pantalla("Tlaxcalli") {
                    val cual = if (cuenta.negocio == Negocio.MOLINO) "tu molino" else "tu tortillería"
                    Portada("¿Cómo se llama $cual?", "Aparece al entrar y en las estampas con QR.")
                    CampoTexto("Nombre de $cual", escritoNegocio) { escritoNegocio = it }
                    BotonGrande("Guardar nombre", activo = escritoNegocio.isNotBlank()) {
                        servidor.abierta()?.let { servidor.guardarNombreNegocio(it.negocio, cuenta.negocio, escritoNegocio.trim()) }
                        escritoNegocio = ""
                    }
                    BotonSalida("Cerrar sesión") { cerrarSesion() }
                }
            } else if (esDueno && falta) {
                Pantalla("Tlaxcalli") {
                Portada("¿Cómo te llamas?", "Así te saluda la app.")
                val escrito = camposNombre()
                if (red.error.isNotEmpty()) Aviso(red.error)
                BotonGrande("Guardar mi nombre", activo = escrito != null && !red.ocupado) {
                    red.hacer {
                        servidor.guardarNombreDueno(escrito!!)
                        falta = servidor.faltaNombreDueno()
                    }
                }
                BotonSalida("Cerrar sesión") { cerrarSesion() }
                }
            } else {
                PantallaBienvenida(NombreNegocio.paraMostrar(contexto, cuenta.negocio), "Hola, $nombre") {
                BotonEntrada("Entrar a mi pantalla", principal = true, dibujo = dibujoDeRol(cuenta.rol)) { abrir(cuenta) }
                if (cuenta.rol == Rol.DUENO) {
                    val otro = if (cuenta.negocio == Negocio.MOLINO) Negocio.TORTILLERIA else Negocio.MOLINO
                    val cual = if (otro == Negocio.MOLINO) "molino de masa" else "tortillería"
                    BotonEntrada("Ir a mi $cual", dibujo = if (otro == Negocio.MOLINO) R.drawable.ic_molino else R.drawable.ic_tortilleria) {
                        red.hacer {
                            val id = servidor.abrirNegocio(otro)
                            dentro(id, Cuenta(0, otro, Rol.DUENO, cuenta.nombre))
                        }
                    }
                    if (red.error.isNotEmpty()) Aviso(red.error)
                }
                BotonHuella(comoEntrada = true)
                BotonSalida("Cerrar sesión") { cerrarSesion() }
                }
            }
        }

        paso == "dueno" -> EntradaDueno(servidor, red, atras) { id, nueva ->
            paso = "inicio"
            dentro(id, nueva)
        }

        paso == "codigo" -> Pantalla("Código de invitación", atras) {
            var codigo by rememberSaveable { mutableStateOf("") }
            var pin by remember { mutableStateOf("") }
            var otra by remember { mutableStateOf("") }
            var quien by rememberSaveable { mutableStateOf("") }
            var noSirve by remember { mutableStateOf("") }
            Tarjeta(null) {
                CampoTexto("Código que te dio el dueño", codigo) {
                    codigo = it.uppercase().take(8)
                    quien = ""
                    noSirve = ""
                }
                if (quien.isEmpty()) {
                    if (noSirve.isNotEmpty()) Aviso(noSirve)
                    if (red.error.isNotEmpty()) Aviso(red.error)
                    BotonGrande("Continuar", activo = codigo.length == 8 && !red.ocupado) {
                        red.hacer {
                            val (nombre, motivo) = servidor.verInvitacion(codigo)
                            quien = nombre.orEmpty()
                            noSirve = motivo
                        }
                    }
                    return@Tarjeta
                }
                Text("¿Eres $quien? Si no, revisa el código.")
                CampoClave("Crea tu PIN de $DIGITOS_PIN números", pin, true) { pin = it }
                CampoClave("Repite tu PIN", otra, true) { otra = it }
                if (pin.length == DIGITOS_PIN && !pinValido(pin)) Aviso("Ese PIN es muy fácil de adivinar.")
                if (otra.length == DIGITOS_PIN && otra != pin) Aviso("Los dos PIN no son iguales.")
                if (red.error.isNotEmpty()) Aviso(red.error)
                val listo = codigo.length == 8 && pinValido(pin) && pin == otra && !red.ocupado
                BotonGrande("Activar mi acceso", activo = listo) { red.hacer { entrar(servidor.canjear(codigo, pin)) } }
            }
        }

        paso.startsWith("pin:") -> {
            val persona = servidor.conocidas().firstOrNull { "pin:${it.negocio}:${it.uid}" == paso }
            if (persona == null) {
                atras()
            } else {
                // Con una sola cuenta no hace falta decir de quién es.
                Pantalla(if (servidor.conocidas().size == 1) "Tu PIN" else persona.nombre, atras) {
                    var pin by remember { mutableStateOf("") }
                    Tarjeta(null) {
                        CampoClave("Tu PIN", pin, true) { pin = it }
                        if (red.error.isNotEmpty()) Aviso(red.error)
                        BotonGrande("Entrar", activo = pin.length == DIGITOS_PIN && !red.ocupado) {
                            val escrito = pin
                            pin = ""
                            red.hacer { entrar(servidor.entrar(persona, escrito)) }
                        }
                    }
                }
            }
        }

        // Teléfono compartido: cada quien elige la suya.
        paso == "cuentas" -> Pantalla("¿Quién eres?", atras) {
            servidor.conocidas().forEach {
                BotonMenu(R.drawable.ic_persona, "${it.nombre} · ${it.rol.texto} · ${negocioDe(it.negocio).texto}") {
                    paso = "pin:${it.negocio}:${it.uid}"
                }
            }
        }

        else -> PantallaBienvenida(if (BuildConfig.EMULADOR) "Versión de prueba con servidor." else "Tu tortillería y molino.") {
            // Los nombres no se enseñan en la primera pantalla.
            val conocidas = servidor.conocidas()
            if (conocidas.isNotEmpty()) {
                BotonEntrada("Entrar con mi PIN", dibujo = R.drawable.ic_persona) {
                    paso = conocidas.singleOrNull()?.let { "pin:${it.negocio}:${it.uid}" } ?: "cuentas"
                }
            }
            BotonEntrada("Soy el dueño", principal = true, dibujo = R.drawable.ic_dueno) { paso = "dueno" }
            BotonEntrada("Tengo un código de invitación", icono = IconoLlave) { paso = "codigo" }
        }
    }
}

@Composable
private fun EntradaDueno(
    servidor: Servidor,
    red: Pedido,
    atras: () -> Unit,
    dentro: (String, Cuenta) -> Unit,
) {
    var negocio by rememberSaveable { mutableStateOf(Negocio.TORTILLERIA) }
    var correo by rememberSaveable { mutableStateOf("") }
    var clave by remember { mutableStateOf("") }
    var nueva by rememberSaveable { mutableStateOf(false) }
    var ambos by rememberSaveable { mutableStateOf(false) }
    var tortilleria by rememberSaveable { mutableStateOf("") }
    var delMolino by rememberSaveable { mutableStateOf("") }
    var activacion by rememberSaveable { mutableStateOf("") }
    // También se pide al entrar si la cuenta se creó pero todavía no tiene negocio.
    var falta by rememberSaveable { mutableStateOf(false) }
    Pantalla(if (nueva) "Crear cuenta" else "Soy el dueño", atras) {
        Tarjeta(null) {
            if (nueva) {
                Text("¿Qué tienes?")
                Opciones(Negocio.entries + null, negocio.takeUnless { ambos }, { it?.texto ?: "Ambos" }) {
                    ambos = it == null
                    negocio = it ?: Negocio.TORTILLERIA
                }
            } else {
                Opciones(Negocio.entries, negocio, { it.texto }) {
                    negocio = it
                    ambos = false
                }
            }
            val nombre = if (nueva) camposNombre() else null
            if (nueva) {
                if (ambos || negocio == Negocio.TORTILLERIA) {
                    CampoTexto("Nombre de tu tortillería", tortilleria) { tortilleria = it }
                }
                if (ambos || negocio == Negocio.MOLINO) CampoTexto("Nombre de tu molino", delMolino) { delMolino = it }
            }
            val elegidos = if (ambos) Negocio.entries else listOf(negocio)
            val conNombre = !nueva || elegidos.all { (if (it == Negocio.MOLINO) delMolino else tortilleria).isNotBlank() }
            CampoTexto("Correo", correo) { correo = it.trim() }
            CampoClave("Contraseña (8 o más)", clave, false) { clave = it }
            if (nueva || falta) CampoTexto("Código de activación", activacion) { activacion = it.uppercase() }
            if (red.error.isNotEmpty()) Aviso(red.error)
            val listo = "@" in correo && clave.length >= 8 && !red.ocupado && conNombre
            fun entrar() = red.hacer {
                val id = try {
                    servidor.entrarDueno(negocio, correo, clave, nombre, activacion)
                } catch (e: FaltaActivacion) {
                    falta = true
                    throw e
                }
                if (nueva) {
                    elegidos.forEach {
                        val suyo = if (it == negocio) id else servidor.abrirNegocio(it)
                        servidor.guardarNombreNegocio(suyo, it, (if (it == Negocio.MOLINO) delMolino else tortilleria).trim())
                    }
                }
                clave = ""
                dentro(id, Cuenta(0, negocio, Rol.DUENO, servidor.nombreDueno()))
            }
            if (nueva) {
                BotonGrande("Crear mi cuenta", activo = listo && nombre != null && activacion.isNotBlank()) { entrar() }
                BotonSecundario("Ya tengo cuenta") { nueva = false }
            } else {
                BotonGrande("Entrar", activo = listo) { entrar() }
                BotonSecundario("Crear cuenta nueva") { nueva = true }
            }
        }
    }
}

@Composable
private fun PersonalServidor(
    servidor: Servidor,
    negocio: String,
    clientes: List<Pair<Int, String>>,
    atras: () -> Unit,
) {
    var rol by rememberSaveable { mutableStateOf(Rol.ENCARGADO) }
    var nombre by rememberSaveable { mutableStateOf("") }
    var cliente by rememberSaveable { mutableStateOf<Int?>(null) }
    var gente by remember { mutableStateOf(emptyList<Empleado>()) }
    // El código solo se conoce al crearlo: el servidor guarda nada más su huella.
    var recien by rememberSaveable { mutableStateOf("") }
    var recienTienda by rememberSaveable { mutableStateOf<Int?>(null) }
    val red = pedido()
    val contexto = LocalContext.current
    LaunchedEffect(negocio, contexto) { red.hacer { gente = servidor.personal(negocio) } }

    Pantalla("Personal y accesos", atras) {
        if (red.error.isNotEmpty()) Aviso(red.error)
        if (recien.isNotEmpty()) {
            Tarjeta("Código nuevo (se usa una vez)") {
                Text("Dáselo a la persona ahora; no se vuelve a mostrar.")
                Dato("Para ${recien.substringBefore('|')}", recien.substringAfter('|'))
                BotonCompartirCodigo(recien.substringBefore('|'), recien.substringAfter('|'))
            }
        }
        Tarjeta("Invitar") {
            Opciones(listOf(Rol.ENCARGADO, Rol.REPARTIDOR, Rol.CLIENTE), rol, { it.texto }) { rol = it }
            if (rol == Rol.CLIENTE) {
                Text("¿De qué negocio es?")
                Opciones(clientes, clientes.firstOrNull { it.first == cliente }, { it.second }) { cliente = it.first }
            }
            CampoTexto("Nombre de la persona", nombre) { nombre = it }
            val listo = nombre.isNotBlank() && (rol != Rol.CLIENTE || cliente != null) && !red.ocupado
            BotonGrande("Crear código de invitación", activo = listo) {
                red.hacer {
                    val codigo = servidor.invitar(negocio, nombre, rol, cliente.takeIf { rol == Rol.CLIENTE })
                    recienTienda = null
                    recien = "${nombre.trim()}|$codigo"
                    nombre = ""
                    cliente = null
                    gente = servidor.personal(negocio)
                }
            }
        }
        if (gente.isEmpty()) {
            EstadoVacio(R.drawable.ic_personal, "Todavía no has invitado a nadie.", "Crea un código y dáselo a la persona.", completo = false)
        }
        gente.forEach { persona ->
            val tipo = if (persona.rol == "tienda") "Cliente" else persona.rol.replaceFirstChar { it.uppercase() }
            Tarjeta("${persona.nombre} · $tipo") {
                clientes.firstOrNull { it.first == persona.tienda }?.let { Dato("De", it.second) }
                Text(if (persona.activo) "Con acceso o invitado." else "Dado de baja.")
                // Recién invitado desde su tienda: el código se enseña aquí mismo.
                if (persona.tienda != null && persona.tienda == recienTienda && recien.isNotEmpty()) {
                    Dato("Código (se usa una vez)", recien.substringAfter('|'))
                    BotonCompartirCodigo(persona.nombre, recien.substringAfter('|'))
                }
                var editando by rememberSaveable(persona.uid) { mutableStateOf(false) }
                var borrando by rememberSaveable(persona.uid) { mutableStateOf(false) }
                if (editando) {
                    var nuevo by rememberSaveable(persona.uid) { mutableStateOf(persona.nombre) }
                    CampoTexto("Nombre", nuevo) { nuevo = it }
                    BotonGrande(
                        "Guardar nombre",
                        activo = nuevo.isNotBlank() && nuevo.trim() != persona.nombre && !red.ocupado,
                    ) {
                        red.hacer {
                            servidor.renombrar(negocio, persona.uid, nuevo.trim())
                            editando = false
                            gente = servidor.personal(negocio)
                        }
                    }
                    BotonSecundario("Cancelar") { editando = false }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (!editando) Box(Modifier.weight(1f)) { BotonSecundario("Editar nombre") { editando = true } }
                    if (!borrando) Box(Modifier.weight(1f)) { BotonSalida("Eliminar") { borrando = true } }
                }
                BotonCompacto("Nuevo código (cambió de teléfono o olvidó su PIN)") {
                    red.hacer {
                        recienTienda = null
                        recien = "${persona.nombre}|${servidor.renovar(negocio, persona.uid)}"
                        gente = servidor.personal(negocio)
                    }
                }
                if (borrando) {
                    Aviso("${persona.nombre} ya no podrá entrar y saldrá de esta lista.")
                    BotonSecundario("Sí, eliminar") {
                        if (!red.ocupado) {
                            red.hacer {
                                servidor.eliminar(negocio, persona.uid, persona.activo)
                                recien = ""
                                gente = servidor.personal(negocio)
                            }
                        }
                    }
                    BotonSecundario("No") { borrando = false }
                }
            }
        }
        // Las tiendas dadas de alta que todavía no tienen a nadie invitado.
        clientes.filter { (id, _) -> gente.none { it.tienda == id } }.forEach { (id, nombre) ->
            Tarjeta("$nombre · Cliente") {
                Text("Sin acceso a la app.")
                BotonSecundario("Crear código de invitación") {
                    if (!red.ocupado) {
                        red.hacer {
                            val codigo = servidor.invitar(negocio, nombre, Rol.CLIENTE, id)
                            recien = "$nombre|$codigo"
                            recienTienda = id
                            gente = servidor.personal(negocio)
                        }
                    }
                }
            }
        }
    }
}
