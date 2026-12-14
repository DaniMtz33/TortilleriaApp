package mx.tortilleria.app

import mx.tortilleria.app.core.calculo.EntregaFechada
import mx.tortilleria.app.core.calculo.MovimientoInsumo
import mx.tortilleria.app.core.calculo.TipoMovimiento
import mx.tortilleria.app.core.calculo.Reporte
import mx.tortilleria.app.core.calculo.Sincronia
import mx.tortilleria.app.core.modelo.Corte
import mx.tortilleria.app.core.modelo.Entrega
import mx.tortilleria.app.core.modelo.EstadoPago
import mx.tortilleria.app.core.modelo.FormaPago
import mx.tortilleria.app.core.modelo.Insumo
import mx.tortilleria.app.core.modelo.Tienda
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SincroniaTest {
    private fun reporte(id: Int, porTienda: Boolean, fecha: String = "2026-12-14", estado: EstadoPago = EstadoPago.POR_VERIFICAR) =
        Reporte(id, fecha, "10:00", 1, 10_000, FormaPago.TRANSFERENCIA, porTienda, porTienda, estado)

    @Test
    fun `el aviso del repartidor y el de la tienda son un solo pago`() {
        val juntos = Sincronia.juntar(listOf(reporte(1, false), reporte(2, true)))
        assertEquals(1, juntos.size)
        assertEquals(listOf(1, 2), juntos[0].ids)
        assertEquals(true, juntos[0].pago.porRepartidor && juntos[0].pago.porTienda && juntos[0].pago.conComprobante)
    }

    @Test
    fun `dos avisos del mismo lado son dos pagos`() {
        assertEquals(2, Sincronia.juntar(listOf(reporte(1, false), reporte(2, false))).size)
    }

    @Test
    fun `lo de dias anteriores pasa al saldo y lo pendiente se sigue viendo`() {
        val tienda = Tienda(1, "La Esquina", "", 2000, saldoAnteriorCentavos = 30_000)
        val ayer = EntregaFechada("2026-12-13", Entrega(1, 1, 10_000, 1_000, 2000, "09:00"))
        val hoy = EntregaFechada("2026-12-14", Entrega(2, 1, 5_000, 0, 2000, "09:00"))
        val pagos = Sincronia.juntar(
            listOf(
                reporte(3, false, "2026-12-13", EstadoPago.CONFIRMADO),
                reporte(4, false, "2026-12-12"),
            ),
        )
        val del = Sincronia.armar(listOf(tienda), listOf(ayer, hoy), pagos, "2026-12-14")
        // 300 de antes + 200 de ayer - 20 devueltos - 100 pagados
        assertEquals(38_000L, del.tiendas[0].saldoAnteriorCentavos)
        assertEquals(listOf(2), del.entregas.map { it.id })
        assertEquals(listOf(true), del.pagos.map { it.anterior })
    }

    @Test
    fun `lo que quedo ayer, o su correccion, es con lo que se empieza hoy`() {
        val masa = Insumo("masa", "Masa", 50_000, 800, existenciaInicialG = 150_000)
        fun mov(tipo: TipoMovimiento, gramos: Long, dia: Int) = MovimientoInsumo("masa", tipo, gramos, "2026-12-$dia")
        val movimientos = listOf(
            mov(TipoMovimiento.ENTRADA, 50_000, 12),
            mov(TipoMovimiento.CONTEO, 90_000, 13),
            mov(TipoMovimiento.CORRECCION, 80_000, 13),
            mov(TipoMovimiento.ENTRADA, 20_000, 14),
        )
        val hoy = Sincronia.insumos(listOf(masa), movimientos, "2026-12-14")[0]
        assertEquals(80_000L, hoy.existenciaInicialG)
        assertEquals(20_000L, hoy.entradasG)
        assertNull(hoy.existenciaFinalG)
    }

    @Test
    fun `si se corrige la carga se rehacen las cuentas del corte y no lo contado`() {
        val corte = Corte(
            "20:00", 100_000, 40_000, 3_000, 0, 5_000, 0, 58_000, 2200,
            127_600, 50_000, 30_000, 1_000, 206_600, 200_000, emptyList(),
        ).conCarga(35_000)
        assertEquals(63_000L, corte.mostradorG)
        assertEquals(217_600L, corte.esperado)
        assertEquals(200_000L, corte.contado)
    }
}
