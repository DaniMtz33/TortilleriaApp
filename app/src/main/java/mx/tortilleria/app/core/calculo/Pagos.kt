package mx.tortilleria.app.core.calculo

import mx.tortilleria.app.core.modelo.EstadoPago
import mx.tortilleria.app.core.modelo.FormaPago
import mx.tortilleria.app.core.modelo.Pago

object Pagos {

    /**
     * Agrega un pago reportado por el repartidor o por la tienda (RF-31 a 33).
     * Si la otra parte ya reportó uno igual (tienda, importe y forma), se juntan: no se cuenta dos veces.
     * Solo lo que registra el repartidor en efectivo queda confirmado de una vez.
     */
    fun reportar(
        pagos: List<Pago>,
        tiendaId: Int,
        centavos: Long,
        forma: FormaPago,
        conComprobante: Boolean,
        porTienda: Boolean,
    ): List<Pago> {
        val comprobante = forma != FormaPago.EFECTIVO && conComprobante
        val efectivoDeRepartidor = !porTienda && forma == FormaPago.EFECTIVO
        val igual = pagos.firstOrNull {
            it.tiendaId == tiendaId && it.centavos == centavos && it.forma == forma &&
                it.estado != EstadoPago.RECHAZADO && !it.anterior &&
                if (porTienda) !it.porTienda else !it.porRepartidor
        }
        if (igual != null) {
            val junto = igual.copy(
                porTienda = igual.porTienda || porTienda,
                porRepartidor = igual.porRepartidor || !porTienda,
                conComprobante = igual.conComprobante || comprobante,
                estado = if (efectivoDeRepartidor) EstadoPago.CONFIRMADO else igual.estado,
            )
            return pagos.map { if (it.id == igual.id) junto else it }
        }
        return pagos + Pago(
            id = (pagos.maxOfOrNull { it.id } ?: 0) + 1,
            tiendaId = tiendaId,
            centavos = centavos,
            forma = forma,
            conComprobante = comprobante,
            estado = if (efectivoDeRepartidor) EstadoPago.CONFIRMADO else EstadoPago.POR_VERIFICAR,
            porRepartidor = !porTienda,
            porTienda = porTienda,
        )
    }
}
