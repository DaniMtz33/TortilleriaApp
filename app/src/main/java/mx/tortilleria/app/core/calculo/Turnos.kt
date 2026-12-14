package mx.tortilleria.app.core.calculo

import mx.tortilleria.app.core.modelo.QuienGasta

/** Una jornada anotada en el servidor (RF-04). [id] es el nombre del documento. */
data class Turno(
    val id: String,
    val userId: String,
    val quien: QuienGasta,
    val entrada: String,
    val salida: String? = null,
)

/** Lo que se ve de un puesto en el día. */
data class Jornada(val entrada: String?, val salida: String?, val avisos: List<String>)

object Turnos {
    /**
     * Quien marca salida por error y continúa deja un turno nuevo: la entrada es la del primero,
     * la salida la del último, y cada reapertura queda como aviso para el dueño.
     */
    fun jornada(turnos: List<Turno>, quien: QuienGasta): Jornada {
        val suyos = turnos.filter { it.quien == quien }.sortedBy { it.entrada }
        val avisos = suyos.zipWithNext().map { (antes, despues) ->
            "${quien.texto}: marcó salida por error a las ${antes.salida} y continuó a las ${despues.entrada}."
        }
        return Jornada(suyos.firstOrNull()?.entrada, suyos.lastOrNull()?.salida, avisos)
    }
}
