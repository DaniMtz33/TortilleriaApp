package mx.tortilleria.app

import mx.tortilleria.app.core.calculo.Avisos
import mx.tortilleria.app.core.seguridad.Rol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AvisosTest {
    @Test
    fun `el dueno se entera de la entrada y la salida (RF-04)`() {
        val turno = mapOf("rol" to "ENCARGADO", "entrada" to "07:00")
        assertEquals("El encargado marcó su entrada a las 07:00.", Avisos.de(Rol.DUENO, "shifts", turno, true))
        assertEquals(
            "El encargado marcó su salida a las 15:00.",
            Avisos.de(Rol.DUENO, "shifts", turno + ("salida" to "15:00"), false),
        )
        assertNull(Avisos.de(Rol.ENCARGADO, "shifts", turno, true))
    }

    @Test
    fun `la tienda se entera de su entrega con kilos y hora (RF-28)`() {
        val entrega = mapOf<String, Any?>("gramos" to 15_000L, "hora" to "10:30", "estadoConfirmacion" to "pendiente")
        val aviso = Avisos.de(Rol.CLIENTE, "deliveries", entrega, nuevo = true)!!
        assertEquals(true, "15" in aviso && "10:30" in aviso)
        assertNull(Avisos.de(Rol.REPARTIDOR, "deliveries", entrega, nuevo = true))
    }

    @Test
    fun `cambiar o cancelar un pedido avisa a todos (RF-41)`() {
        val pedido = mapOf<String, Any?>("gramos" to 15_000L, "fecha" to "2026-12-15", "hora" to "9:00")
        for (rol in listOf(Rol.DUENO, Rol.ENCARGADO, Rol.REPARTIDOR, Rol.CLIENTE)) {
            assertEquals(true, "cambiado" in Avisos.de(rol, "orders", pedido, nuevo = false)!!)
            val cancelado = pedido + ("cancelado" to true)
            assertEquals(true, "cancelado" in Avisos.de(rol, "orders", cancelado, nuevo = false)!!)
        }
    }

    @Test
    fun `el cambio avisa al dueno y la respuesta a quien lo pidio`() {
        val pedido = mapOf<String, Any?>(
            "loadId" to "1", "anteriorG" to 40_000L, "nuevoG" to 35_000L, "motivo" to "conté mal",
            "porRepartidor" to true, "estado" to "pendiente",
        )
        assertEquals(true, "conté mal" in Avisos.de(Rol.DUENO, "changeRequests", pedido, nuevo = true)!!)
        assertNull(Avisos.de(Rol.ENCARGADO, "changeRequests", pedido, nuevo = true))
        val no = pedido + ("estado" to "rechazada")
        assertEquals(true, "no aceptó" in Avisos.de(Rol.REPARTIDOR, "changeRequests", no, nuevo = false)!!)
        assertNull(Avisos.de(Rol.ENCARGADO, "changeRequests", no, nuevo = false))
    }

    @Test
    fun `el dueno se entera del corte y el repartidor de su carga`() {
        val corte = mapOf<String, Any?>("contado" to 1000L, "esperado" to 1500L)
        assertNotNull(Avisos.de(Rol.DUENO, "cashCuts", corte, nuevo = true))
        assertNull(Avisos.de(Rol.ENCARGADO, "cashCuts", corte, nuevo = true))
        assertNotNull(Avisos.de(Rol.REPARTIDOR, "loads", mapOf("gramos" to 40_000L), nuevo = true))
        assertNull(Avisos.de(Rol.REPARTIDOR, "loads", mapOf("confirmadaPor" to "rep"), nuevo = false))
    }
}
