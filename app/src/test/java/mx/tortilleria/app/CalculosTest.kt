package mx.tortilleria.app

import mx.tortilleria.app.core.modelo.porCategoria
import mx.tortilleria.app.core.modelo.QuienGasta
import mx.tortilleria.app.core.modelo.Gasto
import mx.tortilleria.app.core.modelo.CategoriaGasto
import mx.tortilleria.app.core.calculo.Calculos
import mx.tortilleria.app.core.modelo.Insumo
import mx.tortilleria.app.core.modelo.Solicitud
import mx.tortilleria.app.core.modelo.Viaje
import mx.tortilleria.app.core.modelo.corregir
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculosTest {

    @Test
    fun ejemploDeLaSeccion7() {
        val mostrador = Calculos.mostradorGramos(0, 300_000, 100_000, 5_000, 10_000, 2_000)
        assertEquals(193_000L, mostrador)
        val venta = Calculos.importe(mostrador, 2200)
        assertEquals(424_600L, venta)
        val esperado = Calculos.dineroEsperado(50_000, venta, 180_000, 20_000)
        assertEquals(634_600L, esperado)
        assertEquals(-4_600L, Calculos.diferenciaCaja(630_000, esperado))
    }

    @Test
    fun importeRedondeaAlCentavo() {
        assertEquals(1L, Calculos.importe(1, 500))
        assertEquals(0L, Calculos.importe(1, 499))
    }

    @Test
    fun rf08_laProduccionSaleDeLoConsumido() {
        val consumo = Calculos.consumo(100_000, 0, 40_000)
        assertEquals(60_000L, consumo)
        assertEquals(120_000L, Calculos.produccion(consumo, 2000))
    }

    @Test
    fun loQueSobraEsConLoQueSeEmpiezaManana() {
        val hoy = Insumo("harina", "Harina", 20_000, 2000, existenciaInicialG = 50_000, existenciaFinalG = 20_000)
        val manana = hoy.diaSiguiente()
        assertEquals(20_000L, manana.existenciaInicialG)
        assertEquals(0L, manana.entradasG)
        assertEquals(null, manana.existenciaFinalG)
    }

    @Test
    fun rf15_elCambioAutorizadoCorrigeElSobrante() {
        val insumo = Insumo("harina", "Harina", 20_000, 2000, existenciaInicialG = 50_000, existenciaFinalG = 20_000)
        val hoy = Solicitud(1, "harina", 20_000, 25_000, "Conté mal", "2026-12-13")
        assertEquals(25_000L, insumo.corregir(hoy).existenciaFinalG)
        val manana = insumo.diaSiguiente().corregir(hoy.copy(deDiaAnterior = true))
        assertEquals(25_000L, manana.existenciaInicialG)
    }

    @Test
    fun rf09_alCorregirUnaCargaSeVuelveAConfirmar() {
        val viajes = listOf(Viaje(1, 5_000, "08:00", true), Viaje(2, 10_000, "10:00", true)).corregir(2, 8_000)
        assertEquals(13_000L, viajes.sumOf { it.gramos })
        assertTrue(viajes[0].confirmado)
        assertFalse(viajes[1].confirmado)
    }

    @Test
    fun rendimientoDesdeElBulto() {
        assertEquals(2_000L, Calculos.rendimientoPorBulto(40_000, 20_000))
        assertEquals(800L, Calculos.rendimientoPorBulto(40_000, 50_000))
        assertEquals(1_460L, Calculos.rendimientoPorBulto(73_000, 50_000))
    }

    @Test
    fun rf16_gastosDelMesPorCategoriaSinRetiros() {
        fun gasto(c: CategoriaGasto, centavos: Long, fecha: String) =
            Gasto(c, centavos, "", fecha, QuienGasta.ENCARGADO)
        val gastos = listOf(
            gasto(CategoriaGasto.LUZ, 100, "2026-12-01"),
            gasto(CategoriaGasto.GAS, 300, "2026-12-02"),
            gasto(CategoriaGasto.LUZ, 50, "2026-12-03"),
            gasto(CategoriaGasto.RETIRO, 900, "2026-12-03"),
            gasto(CategoriaGasto.GAS, 700, "2026-11-30"),
        )
        assertEquals(
            listOf(CategoriaGasto.GAS to 300L, CategoriaGasto.LUZ to 150L),
            gastos.porCategoria("2026-12"),
        )
        assertEquals(0L, Calculos.cuadreEfectivo(100_000, 90_000, 10_000))
    }

    @Test
    fun rutaYEfectivoCuadran() {
        assertEquals(0L, Calculos.cuadreRuta(100_000, 93_000, 5_000, 2_000))
        assertEquals(5_000L, Calculos.cuadreEfectivo(100_000, 95_000))
    }

    @Test
    fun saldoDeTienda() {
        assertEquals(36_000L, Calculos.saldoTienda(30_000, 20_000, 4_000, 10_000))
    }

    @Test
    fun `molino - de bultos de maiz a masa, cobro y cuadre`() {
        // 2 bultos de maíz a 90 kg de masa cada uno.
        assertEquals(180_000L, Calculos.produccion(100_000, Calculos.rendimientoPorBulto(90_000, 50_000)))
        assertEquals(75_000L, Calculos.importeBultos(75_000, 50_000))
        // Salieron 3 bultos, dejó 2 y medio y regresó medio.
        assertEquals(0L, Calculos.cuadreRuta(150_000, 125_000, 25_000, 0))
    }

    @Test
    fun `molino - cada tipo de harina debe cuadrar por separado`() {
        val cargado = mapOf("minsa" to 3L, "agroinsa" to 2L)
        val dejado = mapOf("minsa" to 2L, "agroinsa" to 2L)
        assertEquals(emptyMap<String, Long>(), Calculos.cuadrePorTipo(cargado, dejado, mapOf("minsa" to 1L)))
        // Regresó de la harina equivocada: no se compensa entre tipos.
        assertEquals(
            mapOf("minsa" to 1L, "agroinsa" to -1L),
            Calculos.cuadrePorTipo(cargado, dejado, mapOf("agroinsa" to 1L)),
        )
    }

    @Test
    fun `molino - la harina que falta al contar se le cobra al encargado`() {
        // Había 10 y llegaron 5 de Minsa; sobraron 12: salieron 3. Agroinsa completa.
        val salio = Calculos.harinaMostrador(mapOf("minsa" to 15L, "agroinsa" to 10L), mapOf("minsa" to 12L, "agroinsa" to 10L))
        assertEquals(mapOf("minsa" to 3L), salio)
    }
}
