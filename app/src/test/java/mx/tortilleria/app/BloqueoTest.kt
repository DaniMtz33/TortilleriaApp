package mx.tortilleria.app

import mx.tortilleria.app.core.seguridad.Bloqueo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BloqueoTest {
    @Test
    fun `al abrir la app pide la huella (RF-02)`() {
        assertTrue(Bloqueo.pide(activada = true, haySesion = true, abierta = false, salio = null, ahora = 0))
    }

    @Test
    fun `sin activarla o sin sesion no la pide`() {
        assertFalse(Bloqueo.pide(activada = false, haySesion = true, abierta = false, salio = null, ahora = 0))
        assertFalse(Bloqueo.pide(activada = true, haySesion = false, abierta = false, salio = null, ahora = 0))
    }

    @Test
    fun `solo vuelve a pedirla si se estuvo fuera mas de un minuto`() {
        assertFalse(Bloqueo.pide(true, true, abierta = true, salio = 1_000, ahora = 31_000))
        assertTrue(Bloqueo.pide(true, true, abierta = true, salio = 1_000, ahora = 62_000))
    }
}
