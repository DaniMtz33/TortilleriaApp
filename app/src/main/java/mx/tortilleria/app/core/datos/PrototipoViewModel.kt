package mx.tortilleria.app.core.datos

import mx.tortilleria.app.core.modelo.rutasSinCerrar
import mx.tortilleria.app.core.modelo.Repartidor
import mx.tortilleria.app.core.qr.Calcomanias
import mx.tortilleria.app.core.calculo.Turno
import mx.tortilleria.app.core.calculo.Turnos
import mx.tortilleria.app.core.modelo.DetalleGasto
import mx.tortilleria.app.core.modelo.QuienGasta
import mx.tortilleria.app.core.modelo.CategoriaGasto
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import android.app.Application
import android.content.Context
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.random.Random
import mx.tortilleria.app.core.calculo.Ajustes
import mx.tortilleria.app.core.calculo.Calculos
import mx.tortilleria.app.core.calculo.MovimientoInsumo
import mx.tortilleria.app.core.calculo.EntregaFechada
import mx.tortilleria.app.core.calculo.PagoJunto
import mx.tortilleria.app.core.calculo.Sincronia
import mx.tortilleria.app.core.calculo.Pagos
import mx.tortilleria.app.core.modelo.Confirmacion
import mx.tortilleria.app.core.modelo.Movimiento
import mx.tortilleria.app.core.modelo.Pedido
import mx.tortilleria.app.core.modelo.Solicitud
import mx.tortilleria.app.core.modelo.EstadoSolicitud
import mx.tortilleria.app.core.modelo.Viaje
import mx.tortilleria.app.core.modelo.corregir
import org.json.JSONArray
import org.json.JSONObject
import mx.tortilleria.app.core.modelo.CierreRuta
import mx.tortilleria.app.core.modelo.Corte
import mx.tortilleria.app.core.modelo.Entrega
import mx.tortilleria.app.core.modelo.EstadoPago
import mx.tortilleria.app.core.modelo.FormaPago
import mx.tortilleria.app.core.modelo.Gasto
import mx.tortilleria.app.core.modelo.Insumo
import mx.tortilleria.app.core.modelo.Pago
import mx.tortilleria.app.core.modelo.Tienda

/** Datos inventados. Viven en memoria y se pierden al cerrar la app. */
data class Estado(
    val entradaEncargado: String? = null,
    val salidaEncargado: String? = null,
    val entradaRepartidor: String? = null,
    val salidaRepartidor: String? = null,
    /** Turnos que se reabrieron después de marcar salida. */
    val avisosDeTurno: List<String> = emptyList(),
    val precioMostrador: Long = 2200,
    val insumos: List<Insumo> = listOf(
        Insumo("harina", "Harina", 20_000, 2000, existenciaInicialG = 100_000),
        Insumo("masa", "Masa", 50_000, 800, existenciaInicialG = 150_000),
        Insumo("maiz", "Bulto de maíz", 50_000, 1460, existenciaInicialG = 200_000),
    ),
    val viajes: List<Viaje> = emptyList(),
    val fondo: Long? = null,
    val gastos: List<Gasto> = emptyList(),
    val tiendas: List<Tienda> = listOf(
        Tienda(1, "Abarrotes La Esquina", "5550000001", 2000, saldoAnteriorCentavos = 30_000, tieneApp = true, anteriores = listOf(
            Movimiento("11 dic", "Entrega de 15 kg, $300.00, quedó a deber"),
            Movimiento("10 dic", "Entrega de 10 kg, $200.00, pagada en efectivo"),
        )),
        Tienda(2, "Fonda Doña Mari", "5550000002", 2000, tieneApp = true, anteriores = listOf(
            Movimiento("11 dic", "Entrega de 40 kg, $800.00, pagada en efectivo"),
        )),
        Tienda(3, "Taquería El Güero", "5550000003", 1900),
    ),
    val entregas: List<Entrega> = emptyList(),
    val pagos: List<Pago> = emptyList(),
    val cierreRuta: CierreRuta? = null,
    /** Con servidor: quiénes reparten y el cierre de cada quien. */
    val repartidores: List<Repartidor> = emptyList(),
    val cierres: List<CierreRuta> = emptyList(),
    /** Solo en el teléfono de un repartidor: su identificador. */
    val yo: String = "",
    val corte: Corte? = null,
    val pedidos: List<Pedido> = emptyList(),
    val sobranteAyerG: Long = 0,
    val solicitudes: List<Solicitud> = emptyList(),
    val rendimientosListos: Boolean = false,
    /** Si no muele maíz, la masa la trae un tercero y el bulto de maíz no se usa. */
    val nixtamaliza: Boolean = true,
) {
    /** Los insumos que esta tortillería sí maneja. */
    val insumosEnUso get() = insumos.filter { nixtamaliza || it.id != "maiz" }
    /** No se captura: sale de lo que se consumió de cada insumo ya contado. */
    val producidoG
        get() = insumosEnUso.sumOf { Calculos.produccion(it.consumoG ?: 0, it.rendimiento) }
    val cargaG: Long? get() = if (viajes.isEmpty()) null else viajes.sumOf { it.gramos }
    val cargaConfirmada get() = viajes.isNotEmpty() && viajes.all { it.confirmado }
    val insumosContados get() = insumosEnUso.all { it.existenciaFinalG != null }
    val entregadoG get() = entregas.filter { yo.isEmpty() || it.repartidorId == yo }.sumOf { it.gramos }
    fun nombreRepartidor(id: String) = repartidores.firstOrNull { it.id == id }?.nombre ?: "Repartidor"
    /** Lo de hoy que salió de la caja del local. */
    val gastosTotal
        get() = gastos.filter { !it.anterior && it.deCaja && it.quien != QuienGasta.REPARTIDOR }
            .sumOf { it.centavos }
    val gastosDeRuta
        get() = gastos.filter { !it.anterior && it.quien == QuienGasta.REPARTIDOR }.sumOf { it.centavos }
    val efectivoCobrado
        get() = pagos.filter { it.forma == FormaPago.EFECTIVO && it.porRepartidor }.sumOf { it.centavos }

    /** Con servidor, la tienda puede no haber llegado todavía. */
    fun tienda(id: Int) = tiendas.firstOrNull { it.id == id } ?: Tienda(id, "Tienda", "", 0)

    fun saldo(tienda: Tienda): Long = Calculos.saldoTienda(
        anterior = tienda.saldoAnteriorCentavos,
        entregas = entregas.filter { it.tiendaId == tienda.id }.sumOf { it.importe },
        devoluciones = entregas.filter { it.tiendaId == tienda.id }.sumOf { it.importeDevuelto },
        pagosConfirmados = pagos
            .filter { it.tiendaId == tienda.id && it.estado == EstadoPago.CONFIRMADO }
            .sumOf { it.centavos },
    )
}

/** Adónde se mandan las entregas y los pagos cuando hay servidor. Lo que cambie regresa por [PrototipoViewModel.recibir]. */
interface Nube {
    fun entregar(tiendaId: Int, gramos: Long, devueltoG: Long, precioCentavos: Long, hora: String)
    fun responder(entregaId: Int, recibidoG: Long?, nota: String)
    fun pagar(tiendaId: Int, centavos: Long, forma: FormaPago, conComprobante: Boolean, porTienda: Boolean, hora: String)
    fun resolver(pagoId: Int, estado: EstadoPago)
    fun cargar(gramos: Long, hora: String, repartidorId: String)
    fun confirmarCarga(viajeId: Int)
    fun resolverCambio(solicitudId: Int, aprobar: Boolean)
    fun pedirCambioDeCarga(
        viajeId: Int, anteriorG: Long, nuevoG: Long, motivo: String, fecha: String, porRepartidor: Boolean,
    )
    fun entradaInsumo(insumoId: String, gramos: Long)
    fun contarInsumo(insumoId: String, gramos: Long)
    fun pedirCambioDeInsumo(insumoId: String, anteriorG: Long, nuevoG: Long, motivo: String, fecha: String)
    fun fijarFondo(centavos: Long)
    fun gastar(gasto: Gasto)
    fun ajustar(ajustes: Ajustes)
    fun cerrarRuta(devueltoG: Long, mermaG: Long, efectivoCentavos: Long, hora: String)
    /** El servidor pone la carga, lo que regresó, el efectivo, la fecha y las cuentas. */
    fun hacerCorte(datos: Corte)
    fun altaTienda(id: Int, nombre: String, telefono: String, precio: Long, conQr: Boolean)
    fun pedir(pedido: Pedido)
    fun cambiarPedido(pedido: Pedido)
    /** Turno de quien usa este teléfono; la entrada abre uno nuevo. */
    fun marcarEntrada(hora: String)
    fun marcarSalida(hora: String)
}

class PrototipoViewModel(app: Application) : AndroidViewModel(app) {
    var nube: Nube? = null
    val calcomanias = Calcomanias()
    val calcomaniaLocal = Calcomanias()

    private var entregasServidor = emptyList<EntregaFechada>()
    private var pagosServidor = emptyList<PagoJunto>()

    private var tiendasConApp = emptySet<Int>()

    /** Las que el dueño ya invitó; las demás no reciben avisos (RF-28). */
    fun recibirTiendasConApp(ids: Set<Int>) {
        tiendasConApp = ids
        estado = estado.copy(tiendas = estado.tiendas.map { it.copy(tieneApp = it.id in ids) })
    }

    fun recibirTiendas(tiendas: List<Tienda>) {
        estado = estado.copy(tiendas = tiendas.map { it.copy(tieneApp = it.id in tiendasConApp) })
        recibir(entregasServidor, pagosServidor)
    }

    fun recibirPedidos(pedidos: List<Pedido>) {
        estado = estado.copy(pedidos = pedidos)
    }

    fun recibir(entregas: List<EntregaFechada>, pagos: List<PagoJunto>) {
        entregasServidor = entregas
        pagosServidor = pagos
        val del = Sincronia.armar(tiendasSinMovimientos(), entregas, pagos, hoy())
        estado = estado.copy(tiendas = del.tiendas, entregas = del.entregas, pagos = del.pagos)
    }

    /** Lo del día pasa a venir del servidor; lo que había en el teléfono se deja de mostrar. */
    fun conectar(nueva: Nube) {
        nube = nueva
        tiendasConApp = emptySet()
        estado = estado.copy(
            insumos = Estado().insumos, gastos = emptyList(), solicitudes = emptyList(), fondo = null,
            tiendas = emptyList(), pedidos = emptyList(), entregas = emptyList(), pagos = emptyList(),
            entradaEncargado = null, salidaEncargado = null, entradaRepartidor = null, salidaRepartidor = null,
            avisosDeTurno = emptyList(),
        )
    }

    fun recibirTurnos(turnos: List<Turno>) {
        val encargado = Turnos.jornada(turnos, QuienGasta.ENCARGADO)
        val repartidor = Turnos.jornada(turnos, QuienGasta.REPARTIDOR)
        estado = estado.copy(
            entradaEncargado = encargado.entrada, salidaEncargado = encargado.salida,
            entradaRepartidor = repartidor.entrada, salidaRepartidor = repartidor.salida,
            avisosDeTurno = encargado.avisos + repartidor.avisos,
        )
    }

    fun recibirCargas(viajes: List<Viaje>, cambios: List<Solicitud>) {
        estado = estado.copy(viajes = viajes, solicitudes = cambios)
        recalcularCorte()
    }

    fun recibirInsumos(movimientos: List<MovimientoInsumo>) {
        val base = Estado().insumos.map { b ->
            b.copy(rendimiento = estado.insumos.first { it.id == b.id }.rendimiento)
        }
        estado = estado.copy(insumos = Sincronia.insumos(base, movimientos, hoy()))
    }

    fun recibirAjustes(a: Ajustes) {
        estado = estado.copy(
            insumos = estado.insumos.map { it.copy(rendimiento = a.rendimientos[it.id] ?: it.rendimiento) },
            nixtamaliza = a.nixtamaliza,
            precioMostrador = a.precioMostrador,
            rendimientosListos = true,
        )
    }

    fun recibirFondo(centavos: Long?) {
        estado = estado.copy(fondo = centavos)
    }

    fun recibirGastos(gastos: List<Gasto>) {
        estado = estado.copy(gastos = gastos.map { it.copy(anterior = it.fecha < hoy()) })
    }

    private fun mandarAjustes() {
        nube?.ajustar(
            Ajustes(
                estado.insumos.associate { it.id to it.rendimiento }, estado.nixtamaliza, estado.precioMostrador,
            ),
        )
    }

    /** El corte tal como lo guardó el servidor. */
    private var corteServidor: Corte? = null

    fun recibirCierres(cierres: List<CierreRuta>) {
        val cierre = if (cierres.isEmpty()) null else CierreRuta(
            cierres.sumOf { it.devueltoG }, cierres.sumOf { it.mermaG }, cierres.sumOf { it.efectivoEntregado },
        )
        estado = estado.copy(cierreRuta = cierre, cierres = cierres)
    }

    fun recibirRepartidores(lista: List<Repartidor>) {
        estado = estado.copy(repartidores = lista)
    }

    fun soyRepartidor(uid: String) {
        estado = estado.copy(yo = uid)
    }

    fun recibirCorte(corte: Corte?) {
        corteServidor = corte
        estado = estado.copy(corte = corte?.conCarga(estado.cargaG ?: 0))
    }

    /** Al salir no debe quedar en pantalla nada de lo que bajó del servidor. */
    fun desconectar() {
        if (nube == null) return
        nube = null
        calcomanias.quitar()
        calcomaniaLocal.quitar()
        corteServidor = null
        entregasServidor = emptyList()
        pagosServidor = emptyList()
        estado = estado.copy(
            tiendas = leerTiendas(), pedidos = emptyList(), entregas = emptyList(), pagos = emptyList(),
            viajes = emptyList(), cierreRuta = null, corte = null, fondo = null,
            repartidores = emptyList(), cierres = emptyList(), yo = "",
            insumos = leerInsumos(), solicitudes = leerSolicitudes(), gastos = leerGastos(),
            entradaEncargado = null, salidaEncargado = null, entradaRepartidor = null, salidaRepartidor = null,
            avisosDeTurno = emptyList(),
        )
        leerTurnos()
    }

    private fun tiendasSinMovimientos() = estado.tiendas.map { tienda ->
        val inicial = Estado().tiendas.firstOrNull { it.id == tienda.id }?.saldoAnteriorCentavos ?: 0
        tienda.copy(saldoAnteriorCentavos = inicial)
    }

    // Solo los insumos se guardan en el teléfono; lo demás del prototipo sigue en memoria.
    private val memoria = app.getSharedPreferences("insumos", Context.MODE_PRIVATE)

    var estado by mutableStateOf(Estado(tiendas = leerTiendas(), insumos = leerInsumos(), solicitudes = leerSolicitudes(), gastos = leerGastos(), rendimientosListos = memoria.getBoolean("rendimientosListos", false), nixtamaliza = memoria.getBoolean("nixtamaliza", true)))
        private set

    init {
        revisarFecha()
        leerTurnos()
    }

    /** Quien ya marcó su entrada no vuelve a hacerlo por cerrar la app. */
    private fun guardarTurnos() {
        val o = JSONObject()
            .put("fecha", hoy())
            .putOpt("entradaEncargado", estado.entradaEncargado).putOpt("salidaEncargado", estado.salidaEncargado)
            .putOpt("entradaRepartidor", estado.entradaRepartidor).putOpt("salidaRepartidor", estado.salidaRepartidor)
            .put("avisos", JSONArray(estado.avisosDeTurno))
        memoria.edit().putString("turnos", o.toString()).apply()
    }

    private fun leerTurnos() {
        val o = JSONObject(memoria.getString("turnos", null) ?: return)
        if (o.getString("fecha") != hoy()) return
        fun hora(campo: String) = if (o.has(campo)) o.getString(campo) else null
        val avisos = o.getJSONArray("avisos")
        estado = estado.copy(
            entradaEncargado = hora("entradaEncargado"), salidaEncargado = hora("salidaEncargado"),
            entradaRepartidor = hora("entradaRepartidor"), salidaRepartidor = hora("salidaRepartidor"),
            avisosDeTurno = List(avisos.length()) { avisos.getString(it) },
        )
    }

    private fun hoy() = LocalDate.now(ZoneId.of("America/Mexico_City")).toString()

    private fun leerInsumos(): List<Insumo> = Estado().insumos.map { base ->
        val v = memoria.getString(base.id, null)?.split(",") ?: return@map base
        base.copy(
            existenciaInicialG = v[0].toLong(),
            entradasG = v[1].toLong(),
            existenciaFinalG = v[2].toLongOrNull(),
            rendimiento = v[3].toLong(),
        )
    }

    private fun guardarInsumos() {
        // Con servidor nada se copia al teléfono: lo guarda Firestore.
        if (nube != null) return
        memoria.edit().apply {
            estado.insumos.forEach {
                putString(
                    it.id,
                    "${it.existenciaInicialG},${it.entradasG},${it.existenciaFinalG ?: ""},${it.rendimiento}",
                )
            }
            val lista = JSONArray()
            estado.solicitudes.filter { it.viajeId == null }.forEach {
                lista.put(
                    JSONObject()
                        .put("id", it.id).put("insumo", it.insumoId)
                        .put("anterior", it.anteriorG).put("nuevo", it.nuevoG)
                        .put("motivo", it.motivo).put("fecha", it.fecha)
                        .put("estado", it.estado.name).put("deDiaAnterior", it.deDiaAnterior),
                )
            }
            putString("solicitudes", lista.toString())
            putString("gastos", estado.gastos.aJson())
            putBoolean("rendimientosListos", estado.rendimientosListos)
            putBoolean("nixtamaliza", estado.nixtamaliza)
        }.apply()
        guardarTiendas()
    }

    private fun guardarTiendas() {
        val nuevas = JSONArray()
        estado.tiendas.filter { it.id > Estado().tiendas.size }.forEach {
            nuevas.put(
                JSONObject().put("id", it.id).put("nombre", it.nombre)
                    .put("telefono", it.telefono).put("precio", it.precioCentavos).put("conQr", it.conQr),
            )
        }
        memoria.edit().putString("tiendas", nuevas.toString()).apply()
    }

    private fun leerTiendas(): List<Tienda> {
        val lista = JSONArray(memoria.getString("tiendas", "[]"))
        return Estado().tiendas + List(lista.length()) { i ->
            val o = lista.getJSONObject(i)
            Tienda(
                o.getInt("id"), o.getString("nombre"), o.getString("telefono"), o.getLong("precio"),
                conQr = o.optBoolean("conQr", true),
            )
        }
    }

    private fun leerGastos(): List<Gasto> = gastosDeJson(memoria.getString("gastos", "[]")!!)

    private fun leerSolicitudes(): List<Solicitud> {
        val lista = JSONArray(memoria.getString("solicitudes", "[]"))
        return List(lista.length()) { i ->
            val o = lista.getJSONObject(i)
            Solicitud(
                o.getInt("id"), o.getString("insumo"), o.getLong("anterior"), o.getLong("nuevo"),
                o.getString("motivo"), o.getString("fecha"),
                EstadoSolicitud.valueOf(o.getString("estado")), o.getBoolean("deDiaAnterior"),
            )
        }
    }

    /** Si ya cambió la fecha, lo que sobró pasa a ser con lo que se empieza. */
    fun revisarFecha() {
        val guardada = memoria.getString("fecha", null)
        if (guardada != null && guardada != hoy()) nuevoDia()
        memoria.edit().putString("fecha", hoy()).apply()
    }

    /** Conserva insumos, precios, tiendas, saldos y pagos por verificar; limpia lo del día. */
    fun nuevoDia() {
        // Con servidor, lo de cada día llega ya separado por fecha.
        if (nube != null) return
        val e = estado
        estado = Estado(
            precioMostrador = e.precioMostrador,
            insumos = e.insumos.map { it.diaSiguiente() },
            tiendas = e.tiendas.map { it.copy(saldoAnteriorCentavos = e.saldo(it)) },
            pagos = e.pagos.filter { it.estado == EstadoPago.POR_VERIFICAR }.map { it.copy(anterior = true) },
            pedidos = e.pedidos,
            sobranteAyerG = e.corte?.sobranteFinalG ?: 0,
            rendimientosListos = e.rendimientosListos,
            nixtamaliza = e.nixtamaliza,
            gastos = e.gastos.map { it.copy(anterior = true) },
            solicitudes = e.solicitudes.filter { it.viajeId == null }.map {
                if (it.estado == EstadoSolicitud.PENDIENTE) it.copy(deDiaAnterior = true) else it
            },
        )
        guardarInsumos()
    }

    private fun ahora(): String = LocalTime.now(ZoneId.of("America/Mexico_City"))
        .format(DateTimeFormatter.ofPattern("HH:mm"))

    fun reiniciar() {
        memoria.edit().clear().putString("fecha", hoy()).apply()
        estado = Estado()
    }

    fun entradaEncargado() {
        nube?.let { return it.marcarEntrada(ahora()) }
        estado = estado.copy(entradaEncargado = ahora())
        guardarTurnos()
    }

    fun salidaEncargado() {
        nube?.let { return it.marcarSalida(ahora()) }
        estado = estado.copy(salidaEncargado = ahora())
        guardarTurnos()
    }

    fun entradaRepartidor() {
        nube?.let { return it.marcarEntrada(ahora()) }
        estado = estado.copy(entradaRepartidor = ahora())
        guardarTurnos()
    }

    /** Reabre un turno ya cerrado y deja el aviso para el dueño. */
    fun continuarTurno(quien: QuienGasta) {
        val salida = when (quien) {
            QuienGasta.ENCARGADO -> estado.salidaEncargado
            QuienGasta.REPARTIDOR -> estado.salidaRepartidor
            QuienGasta.DUENO -> null
        } ?: return
        // Con servidor, continuar es abrir otro turno; el aviso sale de los dos.
        nube?.let { return it.marcarEntrada(ahora()) }
        val aviso = "${quien.texto}: marcó salida por error a las $salida y continuó a las ${ahora()}."
        val base = estado.copy(avisosDeTurno = estado.avisosDeTurno + aviso)
        estado = if (quien == QuienGasta.ENCARGADO) base.copy(salidaEncargado = null)
        else base.copy(salidaRepartidor = null)
        guardarTurnos()
    }

    fun salidaRepartidor() {
        nube?.let { return it.marcarSalida(ahora()) }
        estado = estado.copy(salidaRepartidor = ahora())
        guardarTurnos()
    }

    private fun cambiarInsumo(id: String, cambio: (Insumo) -> Insumo) {
        estado = estado.copy(insumos = estado.insumos.map { if (it.id == id) cambio(it) else it })
        guardarInsumos()
    }

    fun entradaInsumo(id: String, gramos: Long) {
        nube?.let {
            it.entradaInsumo(id, gramos)
            return
        }
        cambiarInsumo(id) { it.copy(entradasG = it.entradasG + gramos) }
    }

    /** El sobrante se guarda una sola vez al día; después solo cambia con permiso del dueño. */
    fun contarInsumo(id: String, gramos: Long) {
        nube?.let {
            if (estado.insumos.first { i -> i.id == id }.existenciaFinalG == null) it.contarInsumo(id, gramos)
            return
        }
        cambiarInsumo(id) { if (it.existenciaFinalG != null) it else it.copy(existenciaFinalG = gramos) }
    }

    fun pedirCambio(insumoId: String, nuevoG: Long, motivo: String) {
        val anterior = estado.insumos.first { it.id == insumoId }.existenciaFinalG ?: return
        if (estado.solicitudes.any { it.insumoId == insumoId && it.estado == EstadoSolicitud.PENDIENTE }) return
        nube?.let {
            it.pedirCambioDeInsumo(insumoId, anterior, nuevoG, motivo, hoy())
            return
        }
        val id = (estado.solicitudes.maxOfOrNull { it.id } ?: 0) + 1
        estado = estado.copy(
            solicitudes = estado.solicitudes + Solicitud(id, insumoId, anterior, nuevoG, motivo, hoy()),
        )
        guardarInsumos()
    }

    fun resolverSolicitud(id: Int, aprobar: Boolean) {
        val s = estado.solicitudes.first { it.id == id }
        if (s.estado != EstadoSolicitud.PENDIENTE) return
        nube?.let {
            it.resolverCambio(id, aprobar)
            return
        }
        val resuelta = s.copy(estado = if (aprobar) EstadoSolicitud.APROBADA else EstadoSolicitud.RECHAZADA)
        estado = estado.copy(solicitudes = estado.solicitudes.map { if (it.id == id) resuelta else it })
        if (aprobar) {
            if (s.viajeId == null) cambiarInsumo(s.insumoId) { it.corregir(s) }
            else estado = estado.copy(viajes = estado.viajes.corregir(s.viajeId, s.nuevoG))
            recalcularCorte()
        }
        guardarInsumos()
    }

    /** Si ya había corte, se rehacen las cuentas con el dato corregido; lo contado no cambia. */
    private fun recalcularCorte() {
        if (nube != null) {
            recibirCorte(corteServidor)
            return
        }
        val c = estado.corte ?: return
        val producido = estado.producidoG
        val cargado = estado.cargaG ?: 0
        val mostrador = Calculos.mostradorGramos(
            c.sobranteInicialG, producido, cargado, c.devueltoG, c.sobranteFinalG, c.mermaG,
        )
        val venta = Calculos.importe(mostrador, c.precioCentavos)
        estado = estado.copy(
            corte = c.copy(
                producidoG = producido,
                cargadoG = cargado,
                mostradorG = mostrador,
                venta = venta,
                esperado = Calculos.dineroEsperado(c.fondo, venta, c.cobros, c.gastos),
                usos = estado.insumosEnUso.mapNotNull { it.uso },
            ),
        )
    }

    fun configurarInsumo(id: String, rendimiento: Long) =
        cambiarInsumo(id) { it.copy(rendimiento = rendimiento) }.also { mandarAjustes() }

    fun cambiarNixtamal(nixtamaliza: Boolean) {
        estado = estado.copy(nixtamaliza = nixtamaliza)
        guardarInsumos()
        mandarAjustes()
    }

    /** [tortillaPorBultoG] es lo que el dueño espera de un bulto de cada insumo. */
    fun fijarRendimientos(tortillaPorBultoG: Map<String, Long>) {
        estado = estado.copy(
            insumos = estado.insumos.map { insumo ->
                val tortilla = tortillaPorBultoG[insumo.id] ?: return@map insumo
                insumo.copy(rendimiento = Calculos.rendimientoPorBulto(tortilla, insumo.pesoBultoG))
            },
            rendimientosListos = true,
        )
        guardarInsumos()
        mandarAjustes()
    }

    fun cambiarPrecioMostrador(centavos: Long) {
        estado = estado.copy(precioMostrador = centavos)
        mandarAjustes()
    }

    fun cargar(gramos: Long, repartidorId: String = "") {
        nube?.let {
            it.cargar(gramos, ahora(), repartidorId)
            return
        }
        val id = (estado.viajes.maxOfOrNull { it.id } ?: 0) + 1
        estado = estado.copy(viajes = estado.viajes + Viaje(id, gramos, ahora()))
    }

    fun confirmarViaje(id: Int) {
        nube?.let {
            it.confirmarCarga(id)
            return
        }
        estado = estado.copy(viajes = estado.viajes.map { if (it.id == id) it.copy(confirmado = true) else it })
    }

    fun pedirCambioDeCarga(viajeId: Int, nuevoG: Long, motivo: String, porRepartidor: Boolean = false) {
        val viaje = estado.viajes.firstOrNull { it.id == viajeId } ?: return
        if (estado.solicitudes.any { it.viajeId == viajeId && it.estado == EstadoSolicitud.PENDIENTE }) return
        nube?.let {
            it.pedirCambioDeCarga(viajeId, viaje.gramos, nuevoG, motivo, hoy(), porRepartidor)
            return
        }
        val id = (estado.solicitudes.maxOfOrNull { it.id } ?: 0) + 1
        estado = estado.copy(
            solicitudes = estado.solicitudes +
                Solicitud(
                    id, "", viaje.gramos, nuevoG, motivo, hoy(),
                    viajeId = viajeId, porRepartidor = porRepartidor,
                ),
        )
    }

    fun fijarFondo(centavos: Long) {
        nube?.let {
            it.fijarFondo(centavos)
            return
        }
        estado = estado.copy(fondo = centavos)
    }

    fun gastar(
        categoria: CategoriaGasto,
        centavos: Long,
        detalle: DetalleGasto,
        quien: QuienGasta,
        deCaja: Boolean = true,
    ) {
        val gasto = Gasto(
            categoria, centavos, detalle.nota, hoy(), quien, deCaja,
            quienPago = detalle.quienPago, aQuien = detalle.aQuien, foto = detalle.foto,
        )
        nube?.let {
            it.gastar(gasto)
            return
        }
        estado = estado.copy(gastos = estado.gastos + gasto)
        guardarInsumos()
    }

    /** Corrige nombre o teléfono; el precio y lo demás se quedan igual. */
    fun editarTienda(id: Int, nombre: String, telefono: String) {
        val tienda = estado.tiendas.firstOrNull { it.id == id } ?: return
        nube?.let { return it.altaTienda(id, nombre, telefono, tienda.precioCentavos, tienda.conQr) }
        estado = estado.copy(
            tiendas = estado.tiendas.map { if (it.id == id) it.copy(nombre = nombre, telefono = telefono) else it },
        )
        guardarInsumos()
    }

    /** A una tienda que se dio de alta sin calcomanía, el dueño se la puede pedir después. */
    fun ponerQr(id: Int) {
        val tienda = estado.tiendas.firstOrNull { it.id == id } ?: return
        nube?.let { return it.altaTienda(id, tienda.nombre, tienda.telefono, tienda.precioCentavos, true) }
        estado = estado.copy(tiendas = estado.tiendas.map { if (it.id == id) it.copy(conQr = true) else it })
        guardarInsumos()
    }

    fun altaTienda(nombre: String, telefono: String, precio: Long, conQr: Boolean = true): Int {
        nube?.let {
            val id = Random.nextInt(1, Int.MAX_VALUE)
            it.altaTienda(id, nombre, telefono, precio, conQr)
            return id
        }
        val id = (estado.tiendas.maxOfOrNull { it.id } ?: 0) + 1
        estado = estado.copy(tiendas = estado.tiendas + Tienda(id, nombre, telefono, precio, conQr = conQr))
        guardarInsumos()
        return id
    }

    fun entregar(
        tiendaId: Int,
        gramos: Long,
        devueltoG: Long,
        pagado: Long,
        forma: FormaPago,
        conComprobante: Boolean,
    ) {
        val tienda = estado.tienda(tiendaId)
        nube?.let {
            it.entregar(tiendaId, gramos, devueltoG, tienda.precioCentavos, ahora())
            if (pagado > 0) {
                it.pagar(tiendaId, pagado, forma, conComprobante && forma != FormaPago.EFECTIVO, false, ahora())
            }
            return
        }
        val entrega = Entrega(
            estado.entregas.size + 1, tiendaId, gramos, devueltoG, tienda.precioCentavos, ahora(),
        )
        estado = estado.copy(
            entregas = estado.entregas + entrega,
            pagos = if (pagado > 0) {
                Pagos.reportar(estado.pagos, tiendaId, pagado, forma, conComprobante, porTienda = false)
            } else {
                estado.pagos
            },
        )
    }

    /** La tienda confirma (RF-29) o reporta cuántos kilos recibió en realidad. */
    fun responderEntrega(id: Int, recibidoG: Long?, nota: String = "") {
        nube?.let {
            it.responder(id, recibidoG, nota)
            return
        }
        estado = estado.copy(
            entregas = estado.entregas.map {
                if (it.id != id) it else it.copy(
                    confirmacion = if (recibidoG == null) Confirmacion.CONFIRMADA
                    else Confirmacion.CON_DIFERENCIA,
                    recibidoG = recibidoG,
                    nota = nota,
                )
            },
        )
    }

    fun tiendaReportaPago(tiendaId: Int, centavos: Long, forma: FormaPago, conComprobante: Boolean) {
        nube?.let {
            it.pagar(tiendaId, centavos, forma, conComprobante && forma != FormaPago.EFECTIVO, true, ahora())
            return
        }
        estado = estado.copy(
            pagos = Pagos.reportar(estado.pagos, tiendaId, centavos, forma, conComprobante, porTienda = true),
        )
    }

    fun tiendaAdjunta(pagoId: Int) {
        nube?.let {
            val pago = estado.pagos.firstOrNull { p -> p.id == pagoId } ?: return
            it.pagar(pago.tiendaId, pago.centavos, pago.forma, true, true, ahora())
            return
        }
        estado = estado.copy(
            pagos = estado.pagos.map {
                if (it.id == pagoId) it.copy(conComprobante = true, porTienda = true) else it
            },
        )
    }

    fun tiendaEntro(id: Int) {
        estado = estado.copy(tiendas = estado.tiendas.map { if (it.id == id) it.copy(tieneApp = true) else it })
    }

    fun pedir(tiendaId: Int, gramos: Long, fecha: String, hora: String) {
        val pedido = Pedido(tiendaId, gramos, fecha, hora, id = java.util.UUID.randomUUID().toString())
        nube?.let {
            it.pedir(pedido)
            return
        }
        estado = estado.copy(pedidos = estado.pedidos + pedido)
    }

    /** Cambiar o cancelar: se guarda el mismo pedido con lo nuevo (RF-41). */
    fun cambiarPedido(pedido: Pedido) {
        nube?.let {
            it.cambiarPedido(pedido)
            return
        }
        estado = estado.copy(pedidos = estado.pedidos.map { if (it.id == pedido.id) pedido else it })
    }

    fun revisarPago(id: Int, nuevo: EstadoPago) {
        nube?.let {
            it.resolver(id, nuevo)
            return
        }
        estado = estado.copy(pagos = estado.pagos.map { if (it.id == id) it.copy(estado = nuevo) else it })
    }

    fun cerrarRuta(devueltoG: Long, mermaG: Long, efectivoEntregado: Long) {
        nube?.let {
            it.cerrarRuta(devueltoG, mermaG, efectivoEntregado, ahora())
            return
        }
        estado = estado.copy(cierreRuta = CierreRuta(devueltoG, mermaG, efectivoEntregado))
    }

    /** Qué falta capturar antes de poder hacer el corte (RF-11). */
    fun pendientesDeCorte(): List<String> = buildList {
        if (estado.fondo == null) add("Fondo de caja (en Gastos y fondo)")
        estado.insumosEnUso.filter { it.existenciaFinalG == null }
            .forEach { add("Conteo final de ${it.nombre} (en Insumos)") }
        rutasSinCerrar(estado.viajes, estado.cierres.ifEmpty { listOfNotNull(estado.cierreRuta) }).forEach {
            add(if (it.isEmpty()) "Cierre de ruta del repartidor" else "Cierre de ruta de ${estado.nombreRepartidor(it)}")
        }
    }

    fun hacerCorte(sobranteInicialG: Long, sobranteFinalG: Long, mermaG: Long, contado: Long) {
        if (pendientesDeCorte().isNotEmpty()) return
        val e = estado
        val fondo = e.fondo ?: return
        val cargado = e.cargaG ?: 0
        val devuelto = e.cierreRuta?.devueltoG ?: 0
        val cobros = e.cierreRuta?.efectivoEntregado ?: 0
        val mostrador = Calculos.mostradorGramos(
            sobranteInicialG, e.producidoG, cargado, devuelto, sobranteFinalG, mermaG,
        )
        val venta = Calculos.importe(mostrador, e.precioMostrador)
        val corte = Corte(
                hora = ahora(),
                producidoG = e.producidoG,
                cargadoG = cargado,
                devueltoG = devuelto,
                sobranteInicialG = sobranteInicialG,
                sobranteFinalG = sobranteFinalG,
                mermaG = mermaG,
                mostradorG = mostrador,
                precioCentavos = e.precioMostrador,
                venta = venta,
                fondo = fondo,
                cobros = cobros,
                gastos = e.gastosTotal,
                esperado = Calculos.dineroEsperado(fondo, venta, cobros, e.gastosTotal),
                contado = contado,
                usos = e.insumosEnUso.mapNotNull { it.uso },
        )
        nube?.let {
            it.hacerCorte(corte)
            return
        }
        estado = e.copy(corte = corte)
    }
}
