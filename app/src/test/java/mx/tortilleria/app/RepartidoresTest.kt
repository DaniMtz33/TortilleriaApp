package mx.tortilleria.app

import mx.tortilleria.app.core.calculo.Avisos
import mx.tortilleria.app.core.modelo.CierreRuta
import mx.tortilleria.app.core.modelo.Viaje
import mx.tortilleria.app.core.modelo.rutasSinCerrar
import mx.tortilleria.app.core.seguridad.Rol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RepartidoresTest {
    private fun viaje(quien: String) = Viaje(1, 1_000, "08:00", repartidorId = quien)
    private fun cierre(quien: String) = CierreRuta(0, 0, 0, quien)

    @Test
    fun `el corte espera a cada repartidor que saco carga (RF-09, RF-27)`() {
        assertEquals(listOf("b"), rutasSinCerrar(listOf(viaje("a"), viaje("b")), listOf(cierre("a"))))
        assertEquals(emptyList<String>(), rutasSinCerrar(listOf(viaje("a"), viaje("")), listOf(cierre("a"))))
        assertEquals(listOf(""), rutasSinCerrar(listOf(viaje("")), emptyList()))
    }

    @Test
    fun `no se avisa la carga de otro repartidor`() {
        val carga = mapOf("gramos" to 1_000L, "driverId" to "b")
        assertNull(Avisos.de(Rol.REPARTIDOR, "loads", carga, true, "a"))
    }
}
