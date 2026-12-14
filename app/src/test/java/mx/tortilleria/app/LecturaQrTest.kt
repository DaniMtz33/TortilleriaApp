package mx.tortilleria.app

import mx.tortilleria.app.core.calculo.clienteDelQr
import mx.tortilleria.app.core.calculo.textoQr
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LecturaQrTest {
    @Test
    fun `el QR del local sirve para la entrada y el de una tienda no (RF-04)`() {
        val local = mapOf(0 to "xyz")
        assertEquals(0, clienteDelQr(textoQr("TORTILLERIA", "local", 0, "xyz"), "TORTILLERIA", "local", local))
        assertNull(clienteDelQr(textoQr("TORTILLERIA", "tienda", 7, "abc"), "TORTILLERIA", "local", local))
    }

    private val fichas = mapOf(7 to "abc")

    private fun leer(texto: String) = clienteDelQr(texto, "TORTILLERIA", "tienda", fichas)

    @Test
    fun `la calcomania vigente dice de que tienda es (RF-21)`() {
        assertEquals(7, leer(textoQr("TORTILLERIA", "tienda", 7, "abc")))
    }

    @Test
    fun `no sirve una anulada, de otro negocio, de otra tienda o cualquier texto (RF-21, RNF-05)`() {
        assertNull(leer(textoQr("TORTILLERIA", "tienda", 7, "vieja")))
        assertNull(leer(textoQr("MOLINO", "tienda", 7, "abc")))
        assertNull(leer(textoQr("TORTILLERIA", "tienda", 8, "abc")))
        assertNull(leer("https://ejemplo.com"))
    }
}
