package mx.tortilleria.app

import mx.tortilleria.app.core.seguridad.Acceso
import mx.tortilleria.app.core.seguridad.Cuentas
import mx.tortilleria.app.core.seguridad.Negocio
import mx.tortilleria.app.core.seguridad.Rol
import mx.tortilleria.app.core.seguridad.pinValido
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Reglas de acceso (sección 5, RF-02 y RF-03). */
class AccesoTest {
    private val inicio = Cuentas().crearDueno(Negocio.TORTILLERIA, "Dueño", "482915")!!
    private val dueno = inicio.second
    private val conRepartidor = inicio.first.invitar(dueno, Rol.REPARTIDOR, "Beto", null, "ABCD2345")

    @Test
    fun `el PIN debe ser de seis numeros y no obvio`() {
        assertTrue(pinValido("482915"))
        listOf("12345", "1234567", "111111", "123456", "654321", "48a915").forEach { assertFalse(it, pinValido(it)) }
    }

    @Test
    fun `el PIN no se guarda tal cual y solo hay un dueno por negocio`() {
        assertFalse(dueno.huella.contains("482915"))
        assertNull(inicio.first.crearDueno(Negocio.TORTILLERIA, "Otro", "739104"))
    }

    @Test
    fun `el codigo de invitacion sirve una sola vez`() {
        val (cuentas, primera) = conRepartidor.activar("abcd2345", "739104", 0)!!
        assertTrue(primera is Acceso.Entro)
        assertTrue(cuentas.activar("ABCD2345", "739104", 0)!!.second is Acceso.Incorrecto)
    }

    @Test
    fun `cinco PIN equivocados bloquean cinco minutos, aun con el PIN bueno`() {
        var cuentas = inicio.first
        repeat(4) { cuentas = cuentas.entrar(dueno.id, "000111", 0).first }
        val (bloqueada, quinto) = cuentas.entrar(dueno.id, "000111", 0)
        assertEquals(Acceso.Bloqueado(5), quinto)
        assertTrue(bloqueada.entrar(dueno.id, "482915", 60_000).second is Acceso.Bloqueado)
        assertTrue(bloqueada.entrar(dueno.id, "482915", 300_001).second is Acceso.Entro)
    }

    @Test
    fun `dar de baja o cambiar de telefono invalida el acceso anterior`() {
        val activado = conRepartidor.activar("ABCD2345", "739104", 0)!!.first
        val id = activado.lista.last().id
        assertTrue(activado.darDeBaja(dueno, id).entrar(id, "739104", 0).second is Acceso.Incorrecto)
        val renovado = activado.renovarCodigo(dueno, id, "WXYZ6789")
        assertTrue(renovado.entrar(id, "739104", 0).second is Acceso.Incorrecto)
        assertTrue(renovado.activar("WXYZ6789", "905172", 0)!!.second is Acceso.Entro)
    }

    @Test
    fun `solo el dueno administra y solo su negocio`() {
        val activado = conRepartidor.activar("ABCD2345", "739104", 0)!!.first
        val repartidor = activado.lista.last()
        assertEquals(activado, activado.invitar(repartidor, Rol.ENCARGADO, "Intruso", null))
        assertEquals(activado, activado.darDeBaja(repartidor, dueno.id))
        val (dos, duenoMolino) = activado.crearDueno(Negocio.MOLINO, "Molinero", "615283")!!
        assertEquals(dos, dos.darDeBaja(duenoMolino, repartidor.id))
    }

    @Test
    fun `un dueno puede tener tortilleria y molino con el mismo PIN y los mismos intentos`() {
        val (cuentas, molino) = inicio.first.agregarNegocio(dueno)!!
        assertEquals(Negocio.MOLINO, molino.negocio)
        assertEquals(molino, cuentas.otroDe(dueno))
        assertNull(cuentas.agregarNegocio(dueno))
        var fallando = cuentas
        repeat(3) { fallando = fallando.entrar(dueno.id, "000111", 0).first }
        repeat(2) { fallando = fallando.entrar(molino.id, "000111", 0).first }
        assertTrue(fallando.entrar(dueno.id, "482915", 0).second is Acceso.Bloqueado)
    }

    @Test
    fun `no se puede tomar el negocio de otro dueno`() {
        val (cuentas, _) = inicio.first.crearDueno(Negocio.MOLINO, "Molinero", "615283")!!
        assertNull(cuentas.agregarNegocio(dueno))
        assertNull(cuentas.otroDe(dueno))
        assertNull(conRepartidor.agregarNegocio(conRepartidor.lista.last()))
    }

    @Test
    fun `adivinar codigos tambien se bloquea`() {
        var cuentas = conRepartidor
        repeat(5) { cuentas = cuentas.activar("NOEXISTE", "739104", 0)!!.first }
        assertTrue(cuentas.activar("ABCD2345", "739104", 0)!!.second is Acceso.Bloqueado)
    }
}
