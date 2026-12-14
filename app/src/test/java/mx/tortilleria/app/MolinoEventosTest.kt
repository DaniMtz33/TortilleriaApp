package mx.tortilleria.app

import mx.tortilleria.app.core.calculo.EventoMolino
import mx.tortilleria.app.core.calculo.MolinoEventos
import mx.tortilleria.app.core.modelo.Confirmacion
import org.junit.Assert.assertEquals
import org.junit.Test

class MolinoEventosTest {
    private var n = 0

    private fun ev(tipo: String, datos: Map<String, Any> = emptyMap(), cliente: String = "", fecha: String = "2026-12-14") =
        EventoMolino(++n, tipo, fecha, "08:00", cliente, datos, n.toLong())

    private val alta = ev("altaCliente", mapOf("nombre" to "La Espiga", "telefono" to "5550000011", "precio" to 50_000L), "7")
    private val dejada = ev(
        "dejar",
        mapOf("gramos" to 100_000L, "precio" to 50_000L, "pago" to "FIADO", "harina" to emptyList<Any>()), "7",
    )

    @Test
    fun `lo fiado sigue debiendose al otro dia`() {
        val e = MolinoEventos.reconstruir(listOf(alta, dejada), "2026-12-15")
        assertEquals(100_000L, e.saldo(e.clientes.single()))
        assertEquals(0L, e.dejadaG)
    }

    @Test
    fun `un conteo repetido no cambia el primero`() {
        val e = MolinoEventos.reconstruir(
            listOf(
                ev("maiz", mapOf("gramos" to 500_000L)),
                ev("contarMaiz", mapOf("gramos" to 100_000L)),
                ev("contarMaiz", mapOf("gramos" to 0L)),
            ),
            "2026-12-14",
        )
        assertEquals(100_000L, e.maiz.existenciaFinalG)
    }

    @Test
    fun `una tortilleria no confirma lo de otra`() {
        val ajena = ev("confirmarEntrega", mapOf("entrega" to dejada.id.toLong(), "bien" to true), "8")
        val propia = ev("confirmarEntrega", mapOf("entrega" to dejada.id.toLong(), "bien" to true), "7")
        val sin = MolinoEventos.reconstruir(listOf(alta, dejada, ajena), "2026-12-14")
        assertEquals(Confirmacion.PENDIENTE, sin.dejadas.single().confirmacion)
        val con = MolinoEventos.reconstruir(listOf(alta, dejada, ajena, propia), "2026-12-14")
        assertEquals(Confirmacion.CONFIRMADA, con.dejadas.single().confirmacion)
    }
}
