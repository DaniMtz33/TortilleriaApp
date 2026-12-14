package mx.tortilleria.app.core.calculo

import mx.tortilleria.app.core.modelo.Entrega
import mx.tortilleria.app.core.modelo.EstadoPago
import mx.tortilleria.app.core.modelo.FormaPago
import mx.tortilleria.app.core.modelo.Insumo
import mx.tortilleria.app.core.modelo.Pago
import mx.tortilleria.app.core.modelo.Tienda

data class EntregaFechada(val fecha: String, val entrega: Entrega)

/** Un aviso de pago tal como se guarda en el servidor: uno por cada quien lo reporta. */
data class Reporte(
    val id: Int,
    val fecha: String,
    val hora: String,
    val tiendaId: Int,
    val centavos: Long,
    val forma: FormaPago,
    val conComprobante: Boolean,
    val porTienda: Boolean,
    val estado: EstadoPago,
)

/** Un pago ya juntado; [ids] son los reportes que lo forman. */
data class PagoJunto(val fecha: String, val pago: Pago, val ids: List<Int>)

enum class TipoMovimiento { ENTRADA, CONTEO, CORRECCION }

data class MovimientoInsumo(val insumoId: String, val tipo: TipoMovimiento, val gramos: Long, val fecha: String)

/** Lo que el dueño decide y todos los teléfonos necesitan. */
data class Ajustes(
    val rendimientos: Map<String, Long>,
    val nixtamaliza: Boolean,
    val precioMostrador: Long,
)

data class DelServidor(val tiendas: List<Tienda>, val entregas: List<Entrega>, val pagos: List<Pago>)

object Sincronia {

    /**
     * Con qué se empezó hoy y qué ha pasado, a partir de todo lo anotado.
     * Cada día termina con lo contado (o corregido); si nadie contó, se arrastra todo.
     */
    fun insumos(base: List<Insumo>, movimientos: List<MovimientoInsumo>, hoy: String): List<Insumo> =
        base.map { insumo ->
            val dias = movimientos.filter { it.insumoId == insumo.id }.groupBy { it.fecha }
            fun entradas(dia: List<MovimientoInsumo>) =
                dia.filter { it.tipo == TipoMovimiento.ENTRADA }.sumOf { it.gramos }
            fun quedo(dia: List<MovimientoInsumo>) =
                (dia.lastOrNull { it.tipo == TipoMovimiento.CORRECCION }
                    ?: dia.lastOrNull { it.tipo == TipoMovimiento.CONTEO })?.gramos
            var inicial = insumo.existenciaInicialG
            dias.keys.filter { it < hoy }.sorted().forEach {
                val dia = dias.getValue(it)
                inicial = quedo(dia) ?: (inicial + entradas(dia))
            }
            val deHoy = dias[hoy].orEmpty()
            insumo.copy(existenciaInicialG = inicial, entradasG = entradas(deHoy), existenciaFinalG = quedo(deHoy))
        }

    /** El repartidor y la tienda avisan por separado del mismo pago; no se cuenta dos veces (RF-31 a 33). */
    fun juntar(reportes: List<Reporte>): List<PagoJunto> {
        val juntos = mutableListOf<PagoJunto>()
        reportes.sortedWith(compareBy({ it.fecha }, { it.hora }, { it.id })).forEach { r ->
            val i = juntos.indexOfFirst {
                it.fecha == r.fecha && it.pago.tiendaId == r.tiendaId && it.pago.centavos == r.centavos &&
                    it.pago.forma == r.forma &&
                    (it.pago.estado == EstadoPago.RECHAZADO) == (r.estado == EstadoPago.RECHAZADO) &&
                    if (r.porTienda) !it.pago.porTienda else !it.pago.porRepartidor
            }
            if (i < 0) {
                val pago = Pago(
                    r.id, r.tiendaId, r.centavos, r.forma, r.conComprobante, r.estado,
                    porRepartidor = !r.porTienda, porTienda = r.porTienda,
                )
                juntos.add(PagoJunto(r.fecha, pago, listOf(r.id)))
            } else {
                val antes = juntos[i]
                val estado =
                    if (r.estado == EstadoPago.CONFIRMADO) EstadoPago.CONFIRMADO else antes.pago.estado
                juntos[i] = antes.copy(
                    pago = antes.pago.copy(
                        porRepartidor = antes.pago.porRepartidor || !r.porTienda,
                        porTienda = antes.pago.porTienda || r.porTienda,
                        conComprobante = antes.pago.conComprobante || r.conComprobante,
                        estado = estado,
                    ),
                    ids = antes.ids + r.id,
                )
            }
        }
        return juntos
    }

    /**
     * Lo de hoy se muestra aparte; lo de días anteriores ya solo cuenta en el saldo.
     * [base] son las tiendas con el saldo que tenían antes de usar el servidor.
     */
    fun armar(
        base: List<Tienda>,
        entregas: List<EntregaFechada>,
        pagos: List<PagoJunto>,
        hoy: String,
    ): DelServidor {
        val conocidas = base.map { it.id }.toSet()
        val tiendas = base.map { tienda ->
            val viejas = entregas.filter { it.fecha < hoy && it.entrega.tiendaId == tienda.id }
            tienda.copy(
                saldoAnteriorCentavos = Calculos.saldoTienda(
                    anterior = tienda.saldoAnteriorCentavos,
                    entregas = viejas.sumOf { it.entrega.importe },
                    devoluciones = viejas.sumOf { it.entrega.importeDevuelto },
                    pagosConfirmados = pagos.filter {
                        it.fecha < hoy && it.pago.tiendaId == tienda.id && it.pago.estado == EstadoPago.CONFIRMADO
                    }.sumOf { it.pago.centavos },
                ),
            )
        }
        return DelServidor(
            tiendas = tiendas,
            entregas = entregas.filter { it.fecha == hoy && it.entrega.tiendaId in conocidas }
                .map { it.entrega }.sortedBy { it.hora },
            pagos = pagos.filter { it.pago.tiendaId in conocidas }.mapNotNull {
                when {
                    it.fecha == hoy -> it.pago
                    it.pago.estado == EstadoPago.POR_VERIFICAR -> it.pago.copy(anterior = true)
                    else -> null
                }
            },
        )
    }
}
