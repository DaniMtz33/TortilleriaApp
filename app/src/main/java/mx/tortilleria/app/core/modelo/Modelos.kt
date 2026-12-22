package mx.tortilleria.app.core.modelo

import mx.tortilleria.app.R
import mx.tortilleria.app.core.calculo.Calculos

data class Insumo(
    val id: String,
    val nombre: String,
    val pesoBultoG: Long,
    val rendimiento: Long,
    val existenciaInicialG: Long,
    val entradasG: Long = 0,
    val existenciaFinalG: Long? = null,
) {
    val consumoG: Long?
        get() = existenciaFinalG?.let { Calculos.consumo(existenciaInicialG, entradasG, it) }

    fun corregir(solicitud: Solicitud) =
        if (solicitud.deDiaAnterior) {
            val ajuste = solicitud.nuevoG - solicitud.anteriorG
            copy(existenciaInicialG = (existenciaInicialG + ajuste).coerceAtLeast(0))
        } else {
            copy(existenciaFinalG = solicitud.nuevoG)
        }

    val uso get() = consumoG?.let { Uso(nombre, it, Calculos.produccion(it, rendimiento)) }

    /** Lo que queda hoy es con lo que se empieza mañana. Sin conteo, se arrastra todo. */
    fun diaSiguiente() = copy(
        existenciaInicialG = existenciaFinalG ?: (existenciaInicialG + entradasG),
        entradasG = 0,
        existenciaFinalG = null,
    )
}

data class Tienda(
    val id: Int,
    val nombre: String,
    val telefono: String,
    val precioCentavos: Long,
    val saldoAnteriorCentavos: Long = 0,
    val tieneApp: Boolean = false,
    val anteriores: List<Movimiento> = emptyList(),
    /** El dueño decide si a esta tienda se le genera calcomanía. */
    val conQr: Boolean = true,
)

/** Historial inventado de días anteriores. */
data class Movimiento(val fecha: String, val detalle: String)

enum class Confirmacion(val texto: String) {
    PENDIENTE("Sin confirmar"),
    CONFIRMADA("Confirmada"),
    CON_DIFERENCIA("Con diferencia"),
}

enum class EstadoSolicitud(val texto: String) {
    PENDIENTE("Esperando al dueño"),
    APROBADA("Aprobada"),
    RECHAZADA("Rechazada"),
}

/** Kilos que se lleva el repartidor en una salida. */
data class Viaje(
    val id: Int,
    val gramos: Long,
    val hora: String,
    val confirmado: Boolean = false,
    val repartidorId: String = "",
)

data class Repartidor(val id: String, val nombre: String, val activo: Boolean = true)

/**
 * Repartidores que sacaron carga y todavía no cierran su ruta. Una carga sin nombre ("") queda
 * cubierta con el cierre de cualquiera.
 */
fun rutasSinCerrar(viajes: List<Viaje>, cierres: List<CierreRuta>): List<String> =
    viajes.map { it.repartidorId }.distinct().filter { quien ->
        if (quien.isEmpty()) cierres.isEmpty() else cierres.none { it.repartidorId == quien }
    }

/** Si se corrigen los kilos, el repartidor tiene que volver a confirmarlos (RF-09). */
fun List<Viaje>.corregir(id: Int, gramos: Long) =
    map { if (it.id == id) it.copy(gramos = gramos, confirmado = false) else it }

/** Petición de cambiar un sobrante o una carga ya guardados. El valor anterior se conserva (RF-13). */
data class Solicitud(
    val id: Int,
    val insumoId: String,
    val anteriorG: Long,
    val nuevoG: Long,
    val motivo: String,
    val fecha: String,
    val estado: EstadoSolicitud = EstadoSolicitud.PENDIENTE,
    /** El sobrante que se quiere cambiar ya pasó a ser la existencia inicial. */
    val deDiaAnterior: Boolean = false,
    /** Si es de una carga, su id; entonces [insumoId] va vacío. */
    val viajeId: Int? = null,
    /** La respuesta le toca a quien preguntó. */
    val porRepartidor: Boolean = false,
)

data class Pedido(
    val tiendaId: Int,
    val gramos: Long,
    val fecha: String,
    val hora: String,
    val id: String = "",
    val cancelado: Boolean = false,
)

enum class FormaPago(val texto: String) {
    EFECTIVO("Efectivo"),
    TRANSFERENCIA("Transferencia"),
    DEPOSITO("Depósito"),
}

enum class EstadoPago(val texto: String) {
    POR_VERIFICAR("Por verificar"),
    CONFIRMADO("Confirmado"),
    RECHAZADO("Rechazado"),
}

data class Entrega(
    val id: Int,
    val tiendaId: Int,
    val gramos: Long,
    val devueltoG: Long,
    val precioCentavos: Long,
    val hora: String,
    val confirmacion: Confirmacion = Confirmacion.PENDIENTE,
    val recibidoG: Long? = null,
    val nota: String = "",
    val repartidorId: String = "",
) {
    val importe get() = Calculos.importe(gramos, precioCentavos)
    val importeDevuelto get() = Calculos.importe(devueltoG, precioCentavos)
}

data class Pago(
    val id: Int,
    val tiendaId: Int,
    val centavos: Long,
    val forma: FormaPago,
    val conComprobante: Boolean,
    val estado: EstadoPago,
    val porRepartidor: Boolean = true,
    val porTienda: Boolean = false,
    /** Viene de un día anterior y sigue sin confirmar. */
    val anterior: Boolean = false,
)

enum class CategoriaGasto(val dibujo: Int, val texto: String) {
    GAS(R.drawable.ic_gas, "Gas"),
    LUZ(R.drawable.ic_luz, "Luz"),
    AGUA(R.drawable.ic_agua, "Agua"),
    RENTA(R.drawable.ic_renta, "Renta"),
    SUELDOS(R.drawable.ic_sueldos, "Sueldos"),
    JABON(R.drawable.ic_limpieza, "Jabón y limpieza"),
    BOLSAS(R.drawable.ic_bolsas, "Papel y bolsas"),
    MANTENIMIENTO(R.drawable.ic_arreglos, "Arreglos de máquina"),
    GASOLINA(R.drawable.ic_gasolina, "Gasolina"),
    MOTO(R.drawable.ic_vehiculo, "Moto o camioneta"),
    RETIRO(R.drawable.ic_retiro, "Retiro de efectivo"),
    OTRO(R.drawable.ic_otro, "Otro"),
    /** Las compras de insumos se anotan solas al registrar lo que llega. */
    MAIZ(R.drawable.ic_maiz, "Compra de maíz"),
    HARINA(R.drawable.ic_harina, "Compra de harina"),
}

enum class QuienGasta(val texto: String) { ENCARGADO("Encargado"), REPARTIDOR("Repartidor"), DUENO("Dueño") }

data class Gasto(
    val categoria: CategoriaGasto,
    val centavos: Long,
    val nota: String,
    /** aaaa-mm-dd */
    val fecha: String,
    val quien: QuienGasta,
    /** Salió del dinero de la caja (o, si es del repartidor, de lo cobrado en la ruta). */
    val deCaja: Boolean = true,
    /** De un día ya cerrado. */
    val anterior: Boolean = false,
    val quienPago: String = "",
    val aQuien: String = "",
    /** Nombre del archivo con la foto de la nota. */
    val foto: String = "",
)

/** Lo que se puede anexar a un gasto; todo es opcional. */
data class DetalleGasto(
    val nota: String = "",
    val quienPago: String = "",
    val aQuien: String = "",
    val foto: String = "",
)

/** Total por categoría de un mes (aaaa-mm), de mayor a menor. Un retiro no es un gasto. */
fun List<Gasto>.porCategoria(mes: String): List<Pair<CategoriaGasto, Long>> =
    filter { it.fecha.startsWith(mes) && it.categoria != CategoriaGasto.RETIRO }
        .groupBy { it.categoria }
        .map { (categoria, gastos) -> categoria to gastos.sumOf { it.centavos } }
        .sortedByDescending { it.second }

data class CierreRuta(
    val devueltoG: Long,
    val mermaG: Long,
    val efectivoEntregado: Long,
    val repartidorId: String = "",
    /** Lo que ese repartidor cobró y gastó al cerrar, para cuadrar su efectivo. */
    val cobrado: Long = 0,
    val gastos: Long = 0,
)

/** Lo ocupado de un insumo en el día y la tortilla que le corresponde. */
data class Uso(val nombre: String, val consumoG: Long, val tortillaG: Long)

data class Corte(
    val hora: String,
    val producidoG: Long,
    val cargadoG: Long,
    val devueltoG: Long,
    val sobranteInicialG: Long,
    val sobranteFinalG: Long,
    val mermaG: Long,
    val mostradorG: Long,
    val precioCentavos: Long,
    val venta: Long,
    val fondo: Long,
    val cobros: Long,
    val gastos: Long,
    val esperado: Long,
    val contado: Long,
    val usos: List<Uso>,
) {
    val diferencia get() = Calculos.diferenciaCaja(contado, esperado)

    /** Las mismas cuentas con la carga corregida; lo contado no cambia (RF-13). */
    fun conCarga(gramos: Long): Corte {
        val mostrador = Calculos.mostradorGramos(
            sobranteInicialG, producidoG, gramos, devueltoG, sobranteFinalG, mermaG,
        )
        val venta = Calculos.importe(mostrador, precioCentavos)
        return copy(
            cargadoG = gramos,
            mostradorG = mostrador,
            venta = venta,
            esperado = Calculos.dineroEsperado(fondo, venta, cobros, this.gastos),
        )
    }
    val faltaDinero get() = diferencia < 0
}
