package mx.tortilleria.app

import mx.tortilleria.app.core.calculo.Turno
import mx.tortilleria.app.core.calculo.Turnos
import mx.tortilleria.app.core.modelo.QuienGasta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TurnosTest {
    private fun turno(entrada: String, salida: String?) = Turno(entrada, "enc", QuienGasta.ENCARGADO, entrada, salida)

    @Test
    fun `sin turnos no hay entrada (RF-04)`() {
        assertNull(Turnos.jornada(emptyList(), QuienGasta.ENCARGADO).entrada)
    }

    @Test
    fun `al continuar se conserva la primera entrada y queda aviso (RF-04)`() {
        val j = Turnos.jornada(listOf(turno("12:10", null), turno("07:00", "12:00")), QuienGasta.ENCARGADO)
        assertEquals("07:00", j.entrada)
        assertNull(j.salida)
        assertEquals(listOf("Encargado: marcó salida por error a las 12:00 y continuó a las 12:10."), j.avisos)
    }
}
