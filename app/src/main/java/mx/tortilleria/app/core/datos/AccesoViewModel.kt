package mx.tortilleria.app.core.datos

import android.app.Application
import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import mx.tortilleria.app.core.seguridad.Acceso
import mx.tortilleria.app.core.seguridad.Cuenta
import mx.tortilleria.app.core.seguridad.Cuentas
import mx.tortilleria.app.core.seguridad.Negocio
import mx.tortilleria.app.core.seguridad.Rol
import mx.tortilleria.app.core.seguridad.fichaQr
import org.json.JSONArray
import org.json.JSONObject

/** Minutos fuera de la app antes de volver a pedir el PIN. */
private const val MINUTOS_SIN_USO = 5

/**
 * Cuentas y códigos QR guardados en el teléfono. Con Firebase, esto pasa a Authentication,
 * Firestore y una Cloud Function que valida el PIN en el servidor.
 */
class AccesoViewModel(app: Application) : AndroidViewModel(app) {
    private val memoria = app.getSharedPreferences("acceso", Context.MODE_PRIVATE)

    var cuentas by mutableStateOf(leer())
        private set

    /** La sesión no se guarda: al cerrar la app hay que volver a poner el PIN. */
    private var sesionId by mutableStateOf<Int?>(null)

    /** Cuenta que ya validó el servidor; tampoco se guarda. */
    private var externa by mutableStateOf<Cuenta?>(null)

    val sesion: Cuenta? get() = externa ?: cuentas.lista.firstOrNull { it.id == sesionId && it.activa }

    fun entrarDesdeServidor(cuenta: Cuenta) {
        externa = cuenta
    }

    private var salioEn: Long? = null

    fun alSalirDeLaApp() {
        salioEn = SystemClock.elapsedRealtime()
    }

    fun alVolver() {
        val salio = salioEn ?: return
        if (SystemClock.elapsedRealtime() - salio > MINUTOS_SIN_USO * 60_000L) cerrarSesion()
        salioEn = null
    }

    fun cerrarSesion() {
        sesionId = null
        externa = null
    }

    fun crearDueno(negocio: Negocio, nombre: String, pin: String): Cuenta? {
        val (nuevas, dueno) = cuentas.crearDueno(negocio, nombre, pin) ?: return null
        guardar(nuevas)
        sesionId = dueno.id
        return dueno
    }

    /** Cambia al otro negocio del mismo dueño; lo crea la primera vez. */
    fun irAOtroNegocio(): Cuenta? {
        val actual = sesion?.takeIf { it.rol == Rol.DUENO } ?: return null
        val otra = cuentas.otroDe(actual) ?: cuentas.agregarNegocio(actual)?.let { (nuevas, cuenta) ->
            guardar(nuevas)
            cuenta
        } ?: return null
        sesionId = otra.id
        return otra
    }

    fun entrar(id: Int, pin: String): Acceso = aplicar(cuentas.entrar(id, pin, System.currentTimeMillis()))

    fun activar(codigo: String, pin: String): Acceso? =
        cuentas.activar(codigo, pin, System.currentTimeMillis())?.let { aplicar(it) }

    private fun aplicar(resultado: Pair<Cuentas, Acceso>): Acceso {
        val (nuevas, acceso) = resultado
        guardar(nuevas)
        if (acceso is Acceso.Entro) sesionId = acceso.cuenta.id
        return acceso
    }

    fun invitar(rol: Rol, nombre: String, vinculoId: Int?) {
        guardar(cuentas.invitar(sesion ?: return, rol, nombre, vinculoId))
    }

    fun darDeBaja(id: Int) {
        guardar(cuentas.darDeBaja(sesion ?: return, id))
    }

    fun renovarCodigo(id: Int) {
        guardar(cuentas.renovarCodigo(sesion ?: return, id))
    }

    fun borrarTodo() {
        memoria.edit().clear().apply()
        cuentas = Cuentas()
        sesionId = null
        versionQr++
    }

    // --- Códigos QR ---

    private var versionQr by mutableStateOf(0)

    /** Texto del QR de un local, tienda o tortillería. Se crea la primera vez que se pide. */
    fun textoQr(negocio: Negocio, tipo: String, id: Int = 0): String {
        versionQr // para que la pantalla se redibuje al cambiarlo
        val clave = "qr:${negocio.name}:$tipo:$id"
        val ficha = memoria.getString(clave, null)
            ?: fichaQr().also { memoria.edit().putString(clave, it).apply() }
        return "TORT1:${negocio.name}:$tipo:$id:$ficha"
    }

    /** La calcomanía anterior queda anulada (RF-21). */
    fun cambiarQr(negocio: Negocio, tipo: String, id: Int = 0) {
        if (sesion?.rol != Rol.DUENO || sesion?.negocio != negocio) return
        memoria.edit().putString("qr:${negocio.name}:$tipo:$id", fichaQr()).apply()
        versionQr++
    }

    private fun leer(): Cuentas {
        val o = JSONObject(memoria.getString("cuentas", null) ?: return Cuentas())
        val lista = o.getJSONArray("lista")
        return Cuentas(
            List(lista.length()) { i ->
                val c = lista.getJSONObject(i)
                Cuenta(
                    id = c.getInt("id"),
                    negocio = Negocio.valueOf(c.getString("negocio")),
                    rol = Rol.valueOf(c.getString("rol")),
                    nombre = c.getString("nombre"),
                    vinculoId = if (c.has("vinculo")) c.getInt("vinculo") else null,
                    codigo = if (c.has("codigo")) c.getString("codigo") else null,
                    sal = c.getString("sal"),
                    huella = c.getString("huella"),
                    activa = c.getBoolean("activa"),
                    fallos = c.getInt("fallos"),
                    bloqueadaHasta = c.getLong("bloqueadaHasta"),
                )
            },
            fallosCodigo = o.getInt("fallosCodigo"),
            codigoBloqueadoHasta = o.getLong("codigoBloqueadoHasta"),
        )
    }

    private fun guardar(nuevas: Cuentas) {
        cuentas = nuevas
        val lista = JSONArray()
        nuevas.lista.forEach {
            lista.put(
                JSONObject().put("id", it.id).put("negocio", it.negocio.name).put("rol", it.rol.name)
                    .put("nombre", it.nombre).putOpt("vinculo", it.vinculoId).putOpt("codigo", it.codigo)
                    .put("sal", it.sal).put("huella", it.huella).put("activa", it.activa)
                    .put("fallos", it.fallos).put("bloqueadaHasta", it.bloqueadaHasta),
            )
        }
        val o = JSONObject().put("lista", lista).put("fallosCodigo", nuevas.fallosCodigo)
            .put("codigoBloqueadoHasta", nuevas.codigoBloqueadoHasta)
        memoria.edit().putString("cuentas", o.toString()).apply()
    }
}
