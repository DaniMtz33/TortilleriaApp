package mx.tortilleria.app

import android.widget.Toast
import com.google.firebase.firestore.ListenerRegistration
import mx.tortilleria.app.core.datos.NombreNegocio
import mx.tortilleria.app.core.calculo.Avisos
import java.util.concurrent.TimeUnit
import com.google.android.gms.tasks.Tasks
import com.google.firebase.messaging.FirebaseMessaging
import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.functions.FirebaseFunctions
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine
import mx.tortilleria.app.core.datos.MolinoViewModel
import mx.tortilleria.app.core.datos.PrototipoViewModel
import mx.tortilleria.app.core.seguridad.Negocio
import mx.tortilleria.app.core.seguridad.Rol

/** Así ve el emulador de Android a la computadora. */
private const val COMPUTADORA = "10.0.2.2"

/** Una persona que ya entró alguna vez en este teléfono. Nada de esto es secreto. */
data class Persona(val negocio: String, val uid: String, val nombre: String, val rol: Rol, val cliente: Int?)

data class Empleado(val uid: String, val nombre: String, val rol: String, val activo: Boolean, val tienda: Int? = null)

/** Respuesta de las funciones de PIN. */
sealed interface Respuesta {
    data class Entro(val persona: Persona) : Respuesta
    data class No(val mensaje: String) : Respuesta
}

private suspend fun <T> Task<T>.esperar(): T = suspendCoroutine { sigue ->
    addOnCompleteListener {
        val error = it.exception
        if (error == null) sigue.resume(it.result) else sigue.resumeWithException(error)
    }
}

fun negocioDe(id: String) = if (id.startsWith("molino-")) Negocio.MOLINO else Negocio.TORTILLERIA

/** Todo lo que se le pide al servidor. La versión de prueba usa los emuladores; la del piloto, el proyecto real. */
class Servidor private constructor(private val contexto: Context) {
    private val app = FirebaseApp.getApps(contexto).firstOrNull() ?: FirebaseApp.initializeApp(
        contexto.applicationContext,
        FirebaseOptions.Builder()
            .setProjectId(if (BuildConfig.EMULADOR) "demo-tortilleria" else BuildConfig.FIREBASE_PROYECTO)
            .setApplicationId(if (BuildConfig.EMULADOR) "1:1:android:1" else BuildConfig.FIREBASE_APP)
            .setApiKey(if (BuildConfig.EMULADOR) "A".repeat(39) else BuildConfig.FIREBASE_LLAVE)
            // El número del proyecto va dentro del id de la app: "1:número:android:...".
            .setGcmSenderId(if (BuildConfig.EMULADOR) "1" else BuildConfig.FIREBASE_APP.split(":").getOrNull(1))
            .build(),
    )
    private val auth = FirebaseAuth.getInstance(app)
    private val base = FirebaseFirestore.getInstance(app)
    private val funciones = FirebaseFunctions.getInstance(app)
    private val memoria = contexto.getSharedPreferences("servidor", Context.MODE_PRIVATE)

    init {
        // Solo se puede configurar una vez por proceso.
        if (BuildConfig.EMULADOR && !conectado) {
            auth.useEmulator(COMPUTADORA, 9099)
            base.useEmulator(COMPUTADORA, 8080)
            funciones.useEmulator(COMPUTADORA, 5001)
            conectado = true
        }
    }

    private var enLinea: Escuchas? = null
    private var escuchaNombre: ListenerRegistration? = null

    fun salir() {
        olvidarTelefono()
        enLinea?.cerrar()
        enLinea = null
        escuchaNombre?.remove()
        escuchaNombre = null
        NombreNegocio.olvidar(contexto)
        auth.signOut()
        memoria.edit().remove("negocio").remove("nombre").remove("rol").remove("cliente").apply()
    }

    /** Cargas, entregas y pagos de la tortillería, según lo que cada rol puede ver. */
    fun sincronizar(
        negocio: String,
        rol: Rol,
        cliente: Int?,
        datos: PrototipoViewModel,
        molino: MolinoViewModel,
        alFallar: (String) -> Unit,
    ) {
        val uid = auth.currentUser?.uid ?: return
        enLinea?.cerrar()
        enLinea = null
        datos.desconectar()
        molino.desconectar()
        val doc = base.document("businesses/$negocio")
        escuchaNombre?.remove()
        escuchaNombre = doc.addSnapshotListener { d, _ ->
            if (d != null && d.exists()) recordarNombre(negocioDe(negocio), d.getString("nombre"))
        }
        val alAvisar = { texto: String -> avisar(contexto, texto) }
        enLinea = if (negocioDe(negocio) == Negocio.MOLINO) {
            SincronizacionMolino(doc, uid, rol, cliente, molino, alFallar, alAvisar)
        } else {
            Sincronizacion(doc, funciones, uid, rol, cliente, datos, alFallar, alAvisar)
        }
        // Los emuladores no mandan avisos a teléfonos.
        if (!BuildConfig.EMULADOR) {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { guardarTelefono(it) }
        }
    }

    // --- Avisos con la app cerrada ---

    /** Apunta este teléfono a nombre de quien tiene la sesión. */
    fun guardarTelefono(ficha: String) {
        val uid = auth.currentUser?.uid ?: return
        val negocio = memoria.getString("negocio", null) ?: return
        base.document("businesses/$negocio/devices/$ficha").set(mapOf("userId" to uid))
        memoria.edit().putString("ficha", ficha).apply()
    }

    private fun olvidarTelefono() {
        val negocio = memoria.getString("negocio", null)
        val ficha = memoria.getString("ficha", null)
        if (negocio != null && ficha != null) base.document("businesses/$negocio/devices/$ficha").delete()
        memoria.edit().remove("ficha").apply()
        // Aunque no haya señal para borrarlo arriba, la ficha deja de servir.
        if (!BuildConfig.EMULADOR) FirebaseMessaging.getInstance().deleteToken()
    }

    /** Lee lo que cambió, con los permisos de la sesión. Espera respuesta: no llamar desde la pantalla. */
    fun textoDelAviso(negocio: String, coleccion: String, id: String, nuevo: Boolean): String? {
        val sesion = abierta() ?: return null
        return runCatching {
            val doc = Tasks.await(base.document("businesses/$negocio/$coleccion/$id").get(), 8, TimeUnit.SECONDS)
            doc.data?.let { Avisos.de(sesion.rol, coleccion, it, nuevo, FirebaseAuth.getInstance().currentUser?.uid.orEmpty()) }
        }.getOrNull()
    }

    // --- Dueño: correo y contraseña ---

    /**
     * El nombre del dueño vive en su cuenta, así es el mismo en cualquier teléfono.
     * Se guarda como "nombres|paterno|materno"; para saludar se usan solo los nombres.
     */
    fun nombreDueno(): String = auth.currentUser?.displayName.orEmpty().substringBefore('|')

    /** Las cuentas de antes no tienen nombre, o lo tienen sin separar. */
    fun faltaNombreDueno(): Boolean = '|' !in auth.currentUser?.displayName.orEmpty()

    /** El nombre pudo guardarse desde otro teléfono. Sin conexión se queda con lo que había. */
    suspend fun refrescarCuenta() {
        runCatching { auth.currentUser?.reload()?.esperar() }
    }

    suspend fun guardarNombreDueno(nombre: String) {
        auth.currentUser!!.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(nombre).build())
            .esperar()
    }

    /** Devuelve el id del negocio; lo crea la primera vez. Con [nombre] se crea la cuenta. */
    suspend fun entrarDueno(
        negocio: Negocio,
        correo: String,
        clave: String,
        nombre: String?,
        activacion: String = "",
    ): String {
        // Si el código salió mal al primer intento, la cuenta ya existe: no se vuelve a crear.
        val yaCreada = auth.currentUser?.email.equals(correo, ignoreCase = true)
        if (nombre != null && !yaCreada) {
            auth.createUserWithEmailAndPassword(correo, clave).esperar()
        } else {
            auth.signInWithEmailAndPassword(correo, clave).esperar()
        }
        if (nombre != null) guardarNombreDueno(nombre)
        return abrirNegocio(negocio, activacion)
    }

    /** El mismo correo puede tener tortillería y molino. */
    suspend fun abrirNegocio(negocio: Negocio, activacion: String = ""): String {
        val uid = auth.currentUser!!.uid
        val prefijo = if (negocio == Negocio.MOLINO) "molino" else "tort"
        val id = "$prefijo-$uid"
        val doc = base.document("businesses/$id")
        // Solo se crea la primera vez: volver a escribirlo borraría el nombre que puso el dueño.
        // Las reglas niegan leer un negocio que todavía no existe.
        val actual = try {
            doc.get().esperar().takeIf { it.exists() }
        } catch (e: FirebaseFirestoreException) {
            if (e.code != FirebaseFirestoreException.Code.PERMISSION_DENIED) throw e
            null
        }
        if (actual == null) {
            autorizar(activacion)
            doc.set(mapOf("ownerUid" to uid, "nombre" to negocio.texto)).esperar()
        }
        recordarNombre(negocio, actual?.getString("nombre"))
        return id
    }

    /** Para abrir un negocio nuevo hace falta un código de activación, una sola vez. */
    private suspend fun autorizar(codigo: String) {
        val datos = llamar("activarDueno", mapOf("codigo" to codigo))
        if (datos["entro"] == true) return
        val minutos = (datos["minutos"] as? Number)?.toInt()
        throw FaltaActivacion(
            when {
                minutos != null -> "Demasiados intentos. Espera $minutos minutos."
                codigo.isBlank() -> "Escribe tu código de activación."
                else -> "Ese código de activación no sirve."
            },
        )
    }

    /** El nombre de quien fue invitado, para que confirme que el código es suyo. */
    suspend fun verInvitacion(codigo: String): Pair<String?, String> {
        val datos = llamar("verInvitacion", mapOf("codigo" to codigo))
        if (datos["entro"] == true) return datos["nombre"] as String to ""
        val minutos = (datos["minutos"] as? Number)?.toInt()
        return null to if (minutos != null) {
            "Demasiados intentos. Espera $minutos minutos."
        } else {
            "Ese código no sirve o ya venció. Pide uno nuevo al dueño."
        }
    }

    /** El nombre genérico con el que se crea cuenta como "sin nombre". */
    private fun recordarNombre(negocio: Negocio, nombre: String?) =
        NombreNegocio.guardar(contexto, negocio, nombre.orEmpty().takeUnless { it == negocio.texto }.orEmpty())

    /** Sin esperar respuesta: sin señal se manda después. */
    fun guardarNombreNegocio(id: String, negocio: Negocio, nombre: String) {
        base.document("businesses/$id").update("nombre", nombre)
        NombreNegocio.guardar(contexto, negocio, nombre)
    }

    suspend fun personal(negocio: String): List<Empleado> {
        val leido = base.collection("businesses/$negocio/users").get().esperar()
        // Sin señal la copia puede estar incompleta: con ella no se quita a nadie del teléfono.
        if (!leido.metadata.isFromCache) {
            ajustarConocidas(
                negocio,
                leido.documents.filter { it.getBoolean("activo") == true && it.getBoolean("eliminado") != true }
                    .associate { it.id to it.getString("nombre").orEmpty() },
            )
        }
        return leido.documents.filter {
            it.getBoolean("eliminado") != true
        }.map {
            Empleado(
                it.id, it.getString("nombre").orEmpty(), it.getString("rol").orEmpty(), it.getBoolean("activo") == true,
                it.getString("tienda")?.toIntOrNull(),
            )
        }.sortedBy { it.nombre }
    }

    /**
     * Quita el acceso y saca a la persona de la lista. Su registro no se borra, porque de él
     * cuelgan las entregas y los pagos que hizo.
     */
    suspend fun eliminar(negocio: String, uid: String, activo: Boolean) {
        if (activo) darDeBaja(negocio, uid)
        base.document("businesses/$negocio/users/$uid").update("eliminado", true).esperar()
    }

    /** Las reglas solo se lo permiten al dueño; quien ya entró ve el cambio al volver a entrar. */
    suspend fun renombrar(negocio: String, uid: String, nombre: String) {
        base.document("businesses/$negocio/users/$uid").update("nombre", nombre).esperar()
    }

    private suspend fun llamar(funcion: String, datos: Map<String, Any?>): Map<*, *> =
        funciones.getHttpsCallable(funcion).call(datos).esperar().getData() as Map<*, *>

    suspend fun invitar(negocio: String, nombre: String, rol: Rol, cliente: Int?): String {
        val datos = mutableMapOf<String, Any?>(
            "negocio" to negocio,
            "nombre" to nombre,
            "rol" to if (rol == Rol.CLIENTE) "tienda" else rol.name.lowercase(),
        )
        if (rol == Rol.CLIENTE) datos["tienda"] = cliente.toString()
        return llamar("crearInvitacion", datos)["codigo"] as String
    }

    suspend fun renovar(negocio: String, uid: String) =
        llamar("renovarInvitacion", mapOf("negocio" to negocio, "uid" to uid))["codigo"] as String

    suspend fun darDeBaja(negocio: String, uid: String) {
        llamar("darDeBaja", mapOf("negocio" to negocio, "uid" to uid))
    }

    // --- Personal y clientes: código y PIN ---

    suspend fun canjear(codigo: String, pin: String) =
        responder(llamar("canjearInvitacion", mapOf("codigo" to codigo, "pin" to pin)), "Código")

    suspend fun entrar(persona: Persona, pin: String): Respuesta {
        val datos = llamar("entrarConPin", mapOf("negocio" to persona.negocio, "uid" to persona.uid, "pin" to pin))
        // De baja, eliminado o con código nuevo: ese acceso ya no sirve y sale de "¿Quién eres?".
        if (datos["entro"] != true && datos["minutos"] == null && (datos["quedan"] as? Number)?.toInt() == 0) {
            guardarConocidas(conocidas().filterNot { it.negocio == persona.negocio && it.uid == persona.uid })
            Toast.makeText(contexto, "Ese acceso ya no sirve. Pide un código nuevo al dueño.", Toast.LENGTH_LONG).show()
        }
        return responder(datos, "PIN")
    }

    private suspend fun responder(datos: Map<*, *>, que: String): Respuesta {
        if (datos["entro"] != true) {
            val minutos = datos["minutos"] as? Number
            val quedan = (datos["quedan"] as? Number)?.toInt() ?: 0
            return Respuesta.No(
                when {
                    minutos != null -> "Demasiados intentos. Espera ${minutos.toInt()} minutos."
                    quedan == 0 -> "Ese acceso ya no sirve. Pide un código nuevo al dueño."
                    else -> "$que incorrecto. Te quedan $quedan intentos."
                },
            )
        }
        auth.signInWithCustomToken(datos["token"] as String).esperar()
        val persona = leer(datos["negocio"] as String, datos["uid"] as String)
            ?: return Respuesta.No("Ese acceso ya no sirve. Pide un código nuevo al dueño.")
        recordar(persona)
        return Respuesta.Entro(persona)
    }

    /** Nulo si está de baja. */
    private suspend fun leer(negocio: String, uid: String): Persona? {
        val doc = base.document("businesses/$negocio/users/$uid").get().esperar()
        if (doc.getBoolean("activo") != true) return null
        val rol = doc.getString("rol").orEmpty()
        return Persona(
            negocio, uid, doc.getString("nombre").orEmpty(),
            if (rol == "tienda") Rol.CLIENTE else Rol.valueOf(rol.uppercase()),
            doc.getString("tienda")?.toIntOrNull(),
        )
    }

    fun conocidas(): List<Persona> = memoria.getStringSet("personas", emptySet())!!.mapNotNull {
        val p = it.split('\n')
        if (p.size != 5) null else Persona(p[0], p[1], p[2], Rol.valueOf(p[3]), p[4].toIntOrNull())
    }.sortedBy { it.nombre }

    private fun recordar(persona: Persona) {
        val otras = conocidas().filterNot { it.negocio == persona.negocio && it.uid == persona.uid }
        guardarConocidas(otras + persona)
    }

    /** Quita de este teléfono a quien ya no tiene acceso en [negocio] y pone los nombres corregidos. */
    private fun ajustarConocidas(negocio: String, vigentes: Map<String, String>) {
        guardarConocidas(
            conocidas().mapNotNull {
                if (it.negocio != negocio) it else vigentes[it.uid]?.let { nombre -> it.copy(nombre = nombre) }
            },
        )
    }

    private fun guardarConocidas(personas: List<Persona>) {
        val lineas = personas.map {
            listOf(it.negocio, it.uid, it.nombre.replace('\n', ' '), it.rol.name, it.cliente ?: "").joinToString("\n")
        }
        memoria.edit().putStringSet("personas", lineas.toSet()).apply()
    }

    /** Quién dejó la sesión abierta en este teléfono. */
    data class Abierta(val negocio: String, val nombre: String, val rol: Rol, val cliente: Int?)

    fun abierta(): Abierta? {
        if (auth.currentUser == null) return null
        val negocio = memoria.getString("negocio", null) ?: return null
        return Abierta(
            negocio, memoria.getString("nombre", "")!!, Rol.valueOf(memoria.getString("rol", null)!!),
            memoria.getInt("cliente", 0).takeIf { it > 0 },
        )
    }

    fun recordarSesion(s: Abierta) {
        memoria.edit().putString("negocio", s.negocio).putString("nombre", s.nombre)
            .putString("rol", s.rol.name).putInt("cliente", s.cliente ?: 0).apply()
    }

    /** Falso solo si el servidor dice que ya no; sin conexión se deja la sesión como está (RF-03). */
    suspend fun sigueActivo(s: Abierta): Boolean {
        if (s.rol == Rol.DUENO) return true
        val uid = auth.currentUser?.uid ?: return false
        return try {
            leer(s.negocio, uid) != null
        } catch (e: FirebaseFirestoreException) {
            e.code != FirebaseFirestoreException.Code.PERMISSION_DENIED
        }
    }


    companion object {
        private var conectado = false
        private var unico: Servidor? = null

        /** Uno solo por proceso: así las escuchas sobreviven si la pantalla se vuelve a crear. */
        fun de(contexto: Context) = unico ?: Servidor(contexto.applicationContext).also { unico = it }
    }
}

class FaltaActivacion(mensaje: String) : Exception(mensaje)
