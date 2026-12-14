package mx.tortilleria.app

import mx.tortilleria.app.core.calculo.Pagos
import mx.tortilleria.app.core.modelo.EstadoPago
import mx.tortilleria.app.core.modelo.FormaPago
import mx.tortilleria.app.core.modelo.Pago
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PagosTest {

    private fun List<Pago>.mas(porTienda: Boolean, forma: FormaPago, comprobante: Boolean = false) =
        Pagos.reportar(this, 1, 10_000, forma, comprobante, porTienda)

    @Test
    fun rf33_elMismoPagoNoSeCuentaDosVeces() {
        val pagos = emptyList<Pago>()
            .mas(porTienda = false, FormaPago.TRANSFERENCIA)
            .mas(porTienda = true, FormaPago.TRANSFERENCIA, comprobante = true)
        assertEquals(1, pagos.size)
        assertTrue(pagos[0].porTienda && pagos[0].porRepartidor && pagos[0].conComprobante)
        assertEquals(EstadoPago.POR_VERIFICAR, pagos[0].estado)
    }

    @Test
    fun dosPagosIgualesDeLaMismaParteSonDos() {
        val pagos = emptyList<Pago>()
            .mas(porTienda = false, FormaPago.EFECTIVO)
            .mas(porTienda = false, FormaPago.EFECTIVO)
        assertEquals(2, pagos.size)
    }

    @Test
    fun efectivoQueSoloDiceLaTiendaQuedaPorVerificar() {
        val pagos = emptyList<Pago>().mas(porTienda = true, FormaPago.EFECTIVO)
        assertEquals(EstadoPago.POR_VERIFICAR, pagos[0].estado)
    }

    @Test
    fun elRepartidorConfirmaElEfectivoQueDijoLaTienda() {
        val pagos = emptyList<Pago>()
            .mas(porTienda = true, FormaPago.EFECTIVO)
            .mas(porTienda = false, FormaPago.EFECTIVO)
        assertEquals(1, pagos.size)
        assertEquals(EstadoPago.CONFIRMADO, pagos[0].estado)
    }
}
