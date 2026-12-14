package mx.tortilleria.app

import mx.tortilleria.app.core.calculo.Pedidos
import mx.tortilleria.app.core.modelo.Pedido
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PedidosTest {
    private val pedido = Pedido(1, 10_000, "2026-12-15", "9:00")

    @Test
    fun `se cambia hasta un dia antes (RF-41)`() {
        assertTrue(Pedidos.sePuedeCambiar(pedido, "2026-12-14"))
        assertFalse(Pedidos.sePuedeCambiar(pedido, "2026-12-15"))
    }

    @Test
    fun `se cancela hasta el dia de la entrega`() {
        assertTrue(Pedidos.sePuedeCancelar(pedido, "2026-12-15"))
        assertFalse(Pedidos.sePuedeCancelar(pedido, "2026-12-16"))
    }

    @Test
    fun `uno cancelado ya no se mueve`() {
        val cancelado = pedido.copy(cancelado = true)
        assertFalse(Pedidos.sePuedeCambiar(cancelado, "2026-12-14"))
        assertFalse(Pedidos.sePuedeCancelar(cancelado, "2026-12-14"))
    }
}
