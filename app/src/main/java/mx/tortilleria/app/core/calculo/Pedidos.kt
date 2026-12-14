package mx.tortilleria.app.core.calculo

import mx.tortilleria.app.core.modelo.Pedido
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Hasta cuándo se puede mover un pedido (RF-40 y RF-41). Las fechas son "AAAA-MM-DD". */
object Pedidos {
    /** "2026-12-15" como se le enseña a la gente: "mar 15 dic". */
    fun dia(fecha: String): String = runCatching {
        LocalDate.parse(fecha).format(DateTimeFormatter.ofPattern("EEE d MMM", Locale("es", "MX")))
    }.getOrDefault(fecha)

    /** Se cambia hasta un día antes, igual que se pide (propuesta). */
    fun sePuedeCambiar(pedido: Pedido, hoy: String) = !pedido.cancelado && pedido.fecha > hoy

    /** Se cancela hasta el mismo día de la entrega (propuesta). */
    fun sePuedeCancelar(pedido: Pedido, hoy: String) = !pedido.cancelado && pedido.fecha >= hoy
}
