package mx.tortilleria.app.core.seguridad

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

enum class Negocio(val texto: String) { TORTILLERIA("Tortillería"), MOLINO("Molino de masa") }

enum class Rol(val texto: String) {
    DUENO("Dueño"),
    ENCARGADO("Encargado"),
    REPARTIDOR("Repartidor"),
    CLIENTE("Cliente"),
}

data class Cuenta(
    val id: Int,
    val negocio: Negocio,
    val rol: Rol,
    val nombre: String,
    /** Si es cliente, el id de su tienda o tortillería. */
    val vinculoId: Int? = null,
    /** Código de invitación de un solo uso; nulo cuando ya se usó. */
    val codigo: String? = null,
    /** Nunca se guarda el PIN, solo su huella. */
    val sal: String = "",
    val huella: String = "",
    val activa: Boolean = true,
    val fallos: Int = 0,
    val bloqueadaHasta: Long = 0,
) {
    val pendiente get() = huella.isEmpty()
}

sealed interface Acceso {
    data class Entro(val cuenta: Cuenta) : Acceso
    data class Incorrecto(val quedan: Int) : Acceso
    data class Bloqueado(val minutos: Long) : Acceso
}

const val DIGITOS_PIN = 6
private const val INTENTOS = 5
private const val CASTIGO_MS = 5 * 60_000L
private const val VUELTAS = 120_000

/** Sin letras ni números que se confundan al dictarlos. */
private const val LETRAS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"

private val azar = SecureRandom()

fun codigoNuevo(): String = String(CharArray(8) { LETRAS[azar.nextInt(LETRAS.length)] })

/** Lo que lleva un QR además de decir qué es: imposible de adivinar. */
fun fichaQr(): String = ByteArray(16).also { azar.nextBytes(it) }.joinToString("") { "%02x".format(it) }

/** Seis números que no sean todos iguales ni en escalera. */
fun pinValido(pin: String): Boolean = pin.length == DIGITOS_PIN && pin.all { it in '0'..'9' } &&
    pin.toSet().size > 1 && pin != "123456" && pin != "654321"

private fun huellaDe(pin: String, sal: ByteArray): String {
    val clave = PBEKeySpec(pin.toCharArray(), sal, VUELTAS, 256)
    return Base64.getEncoder()
        .encodeToString(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(clave).encoded)
}

private fun Cuenta.conPin(pin: String): Cuenta {
    val sal = ByteArray(16).also { azar.nextBytes(it) }
    return copy(
        sal = Base64.getEncoder().encodeToString(sal),
        huella = huellaDe(pin, sal),
        codigo = null,
        fallos = 0,
        bloqueadaHasta = 0,
    )
}

private fun Cuenta.pinCorrecto(pin: String) = !pendiente && MessageDigest.isEqual(
    huellaDe(pin, Base64.getDecoder().decode(sal)).toByteArray(),
    huella.toByteArray(),
)

/** Las reglas de acceso, sin nada de Android para poder probarlas. */
data class Cuentas(
    val lista: List<Cuenta> = emptyList(),
    val fallosCodigo: Int = 0,
    val codigoBloqueadoHasta: Long = 0,
) {
    fun duenoDe(negocio: Negocio) = lista.firstOrNull { it.negocio == negocio && it.rol == Rol.DUENO }

    private fun siguienteId() = (lista.maxOfOrNull { it.id } ?: 0) + 1

    private fun poner(cuenta: Cuenta) = copy(lista = lista.map { if (it.id == cuenta.id) cuenta else it })

    /** Solo hay un dueño por negocio. Nulo si ya existe o si el PIN no sirve. */
    fun crearDueno(negocio: Negocio, nombre: String, pin: String): Pair<Cuentas, Cuenta>? {
        if (duenoDe(negocio) != null || nombre.isBlank() || !pinValido(pin)) return null
        val dueno = Cuenta(siguienteId(), negocio, Rol.DUENO, nombre.trim()).conPin(pin)
        return copy(lista = lista + dueno) to dueno
    }

    /** La cuenta del mismo dueño en su otro negocio: comparten PIN. */
    fun otroDe(quien: Cuenta) = lista.firstOrNull {
        it.rol == Rol.DUENO && it.negocio != quien.negocio && it.activa && it.sal == quien.sal
    }

    /** Un dueño puede tener tortillería y molino. Nulo si el otro negocio ya es de alguien más. */
    fun agregarNegocio(quien: Cuenta): Pair<Cuentas, Cuenta>? {
        val negocio = if (quien.negocio == Negocio.MOLINO) Negocio.TORTILLERIA else Negocio.MOLINO
        if (!manda(quien, quien.negocio) || duenoDe(negocio) != null) return null
        val actual = lista.first { it.id == quien.id }
        val nueva = actual.copy(id = siguienteId(), negocio = negocio)
        return copy(lista = lista + nueva) to nueva
    }

    /** Las cuentas con el mismo PIN comparten intentos, para no duplicarlos. */
    private fun contar(cuenta: Cuenta, fallos: Int, bloqueadaHasta: Long) = copy(
        lista = lista.map {
            if (it.sal == cuenta.sal) it.copy(fallos = fallos, bloqueadaHasta = bloqueadaHasta) else it
        },
    )

    /** Solo el dueño administra, y solo lo de su negocio. */
    private fun manda(quien: Cuenta, negocio: Negocio) =
        lista.any { it.id == quien.id && it.activa && it.rol == Rol.DUENO && it.negocio == negocio }

    fun invitar(quien: Cuenta, rol: Rol, nombre: String, vinculoId: Int?, codigo: String = codigoNuevo()): Cuentas {
        if (!manda(quien, quien.negocio) || rol == Rol.DUENO || nombre.isBlank()) return this
        if (rol == Rol.CLIENTE && vinculoId == null) return this
        val nueva = Cuenta(siguienteId(), quien.negocio, rol, nombre.trim(), vinculoId, codigo)
        return copy(lista = lista + nueva)
    }

    fun darDeBaja(quien: Cuenta, id: Int): Cuentas {
        val cuenta = lista.firstOrNull { it.id == id } ?: return this
        if (!manda(quien, cuenta.negocio) || cuenta.rol == Rol.DUENO) return this
        return poner(cuenta.copy(activa = false, codigo = null, sal = "", huella = ""))
    }

    /** Cambió de teléfono u olvidó su PIN: el acceso anterior deja de servir (RF-03). */
    fun renovarCodigo(quien: Cuenta, id: Int, codigo: String = codigoNuevo()): Cuentas {
        val cuenta = lista.firstOrNull { it.id == id } ?: return this
        if (!manda(quien, cuenta.negocio) || cuenta.rol == Rol.DUENO) return this
        return poner(cuenta.copy(activa = true, codigo = codigo, sal = "", huella = ""))
    }

    /** Canjea el código por un PIN. Nulo si el PIN no sirve. */
    fun activar(codigo: String, pin: String, ahora: Long): Pair<Cuentas, Acceso>? {
        if (!pinValido(pin)) return null
        if (ahora < codigoBloqueadoHasta) return this to Acceso.Bloqueado(minutosHasta(codigoBloqueadoHasta, ahora))
        val buscada = codigo.trim().uppercase()
        val cuenta = lista.firstOrNull { it.activa && it.codigo != null && it.codigo == buscada }
        if (cuenta == null) {
            val fallos = fallosCodigo + 1
            return if (fallos >= INTENTOS) {
                copy(fallosCodigo = 0, codigoBloqueadoHasta = ahora + CASTIGO_MS) to
                    Acceso.Bloqueado(CASTIGO_MS / 60_000)
            } else {
                copy(fallosCodigo = fallos) to Acceso.Incorrecto(INTENTOS - fallos)
            }
        }
        val lista = cuenta.conPin(pin)
        return poner(lista).copy(fallosCodigo = 0) to Acceso.Entro(lista)
    }

    fun entrar(id: Int, pin: String, ahora: Long): Pair<Cuentas, Acceso> {
        val cuenta = lista.firstOrNull { it.id == id && it.activa && !it.pendiente }
            ?: return this to Acceso.Incorrecto(0)
        if (ahora < cuenta.bloqueadaHasta) return this to Acceso.Bloqueado(minutosHasta(cuenta.bloqueadaHasta, ahora))
        if (cuenta.pinCorrecto(pin)) {
            val limpia = cuenta.copy(fallos = 0, bloqueadaHasta = 0)
            return contar(cuenta, 0, 0) to Acceso.Entro(limpia)
        }
        val fallos = cuenta.fallos + 1
        return if (fallos >= INTENTOS) {
            contar(cuenta, 0, ahora + CASTIGO_MS) to
                Acceso.Bloqueado(CASTIGO_MS / 60_000)
        } else {
            contar(cuenta, fallos, 0) to Acceso.Incorrecto(INTENTOS - fallos)
        }
    }

    private fun minutosHasta(limite: Long, ahora: Long) = (limite - ahora + 59_999) / 60_000
}
