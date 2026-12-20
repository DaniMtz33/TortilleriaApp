package mx.tortilleria.app.core.datos

import mx.tortilleria.app.core.qr.Calcomanias
import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.random.Random
import mx.tortilleria.app.core.calculo.Calculos
import mx.tortilleria.app.core.calculo.EventoMolino
import mx.tortilleria.app.core.calculo.MolinoEventos
import mx.tortilleria.app.core.modelo.CategoriaGasto
import mx.tortilleria.app.core.modelo.CierreRuta
import mx.tortilleria.app.core.modelo.Confirmacion
import mx.tortilleria.app.core.modelo.DetalleGasto
import mx.tortilleria.app.core.modelo.Gasto
import mx.tortilleria.app.core.modelo.Insumo
import mx.tortilleria.app.core.modelo.QuienGasta
import org.json.JSONArray
import org.json.JSONObject

enum class PagoMasa(val texto: String) {
    EFECTIVO("Pagó en efectivo"),
    TRANSFERENCIA("Transferencia"),
    FIADO("Queda a deber"),
}

/** Una tortillería que le compra masa al molino. */
data class ClienteMolino(
    val id: Int,
    val nombre: String,
    val telefono: String,
    /** Cada tortillería tiene su precio por bulto de masa. */
    val precioBultoCentavos: Long,
    val saldoAnteriorCentavos: Long = 0,
    /** Precio especial por tipo de harina; los que faltan usan el precio general. */
    val preciosHarina: Map<String, Long> = emptyMap(),
) {
    fun precioDe(tipo: TipoHarina) = preciosHarina[tipo.id] ?: tipo.ventaCentavos
}

/** Una harina de reventa, con su color para reconocerla. No tiene merma. */
data class TipoHarina(
    val id: String,
    val nombre: String,
    val color: Long,
    val compraCentavos: Long = 30_000,
    val ventaCentavos: Long = 36_000,
    val enBodega: Long = 0,
)

/** Las harinas más comunes; el dueño puede agregar otras. */
val HARINAS_COMUNES = listOf(
    TipoHarina("minsa", "Minsa", 0xFF2E7D32, enBodega = 10),
    TipoHarina("toluca", "Azul Toluca", 0xFF1565C0, enBodega = 10),
    TipoHarina("mixta", "Mixta masa", 0xFFEF6C00, enBodega = 10),
    TipoHarina("premium", "Extra Premium", 0xFF8D6E00, enBodega = 10),
    TipoHarina("azul", "Harina azul", 0xFF4527A0, enBodega = 10),
    TipoHarina("agroinsa", "Agroinsa", 0xFFC62828, enBodega = 10),
)

private val COLORES_EXTRA = listOf(0xFF00838F, 0xFF6D4C41, 0xFFAD1457, 0xFF455A64)

/** Lo que se dejó de una harina, con los precios de ese momento. */
data class HarinaDejada(val tipoId: String, val nombre: String, val bultos: Long, val precio: Long, val compra: Long)

/** Lo que se lleva el repartidor en una salida. */
data class CargaMolino(
    val id: Int,
    val hora: String,
    val gramos: Long,
    val harina: Map<String, Long>,
    /** El encargado afirma que de verdad salió esto. */
    val confirmada: Boolean = false,
)

data class DejadaMasa(
    val id: Int,
    val clienteId: Int,
    val gramos: Long,
    val precioBultoCentavos: Long,
    val hora: String,
    val pago: PagoMasa,
    /** El dueño ya vio la transferencia en el banco. */
    val verificada: Boolean = false,
    /** De un día ya cerrado. */
    val anterior: Boolean = false,
    val harina: List<HarinaDejada> = emptyList(),
    /** Respuesta de la tortillería que recibió. */
    val confirmacion: Confirmacion = Confirmacion.PENDIENTE,
    val nota: String = "",
) {
    val importeMasa get() = Calculos.importeBultos(gramos, precioBultoCentavos)
    val importeHarina get() = harina.sumOf { it.bultos * it.precio }
    val importe get() = importeMasa + importeHarina
    val porCobrar get() = pago == PagoMasa.FIADO || (pago == PagoMasa.TRANSFERENCIA && !verificada)
}

/** Dinero que la tortillería manda con el repartidor para abonar a lo que debe. */
data class AbonoMasa(
    val id: Int,
    val clienteId: Int,
    val centavos: Long,
    val transferencia: Boolean,
    val hora: String,
    val confirmacion: Confirmacion = Confirmacion.PENDIENTE,
    val verificada: Boolean = false,
    val anterior: Boolean = false,
) {
    val forma get() = if (transferencia) "Transferencia" else "Efectivo"

    /** La transferencia no baja el adeudo hasta que el dueño la ve. */
    val cuenta get() = !transferencia || verificada
}

data class CorteMolino(val hora: String, val esperado: Long, val contado: Long) {
    val diferencia get() = Calculos.diferenciaCaja(contado, esperado)
}

const val BULTO_G = 50_000L

data class EstadoMolino(
    /** Rendimiento: gramos de masa por kg de maíz (1800 = 90 kg de masa por bulto). */
    val maiz: Insumo = Insumo("maizmolino", "Bulto de maíz", BULTO_G, 1800, existenciaInicialG = 1_000_000),
    val precioMaizCentavos: Long = 40_000,
    val harinas: List<TipoHarina> = HARINAS_COMUNES,
    val harinaDevuelta: Map<String, Long> = emptyMap(),
    val harinaLlegada: Map<String, Long> = emptyMap(),
    /** Lo que contó el encargado de cada harina; cada una se cuenta una vez al día. */
    val harinaContada: Map<String, Long> = emptyMap(),
    /** Lo que salió por mostrador según el conteo: se le cobra al encargado. */
    val harinaMostrador: List<HarinaDejada> = emptyList(),
    val abonos: List<AbonoMasa> = emptyList(),
    val cargas: List<CargaMolino> = emptyList(),
    val dejadas: List<DejadaMasa> = emptyList(),
    val clientes: List<ClienteMolino> = listOf(
        ClienteMolino(1, "Tortillería La Espiga", "5550000011", 50_000, saldoAnteriorCentavos = 100_000),
        ClienteMolino(2, "Tortillería Doña Lupe", "5550000012", 52_000),
        ClienteMolino(3, "Tortillería El Comal", "5550000013", 48_000),
    ),
    val cierre: CierreRuta? = null,
    val corte: CorteMolino? = null,
    val gastos: List<Gasto> = emptyList(),
    val entradaEncargado: String? = null,
    val salidaEncargado: String? = null,
    val entradaRepartidor: String? = null,
    val salidaRepartidor: String? = null,
    val avisosDeTurno: List<String> = emptyList(),
) {
    val cargasConfirmadas get() = cargas.all { it.confirmada }
    val harinaPorContar get() = harinas.filter { it.enBodega > 0 && it.id !in harinaContada }
    val masaG get() = Calculos.produccion(maiz.consumoG ?: 0, maiz.rendimiento)
    private val dejadasHoy get() = dejadas.filter { !it.anterior }
    val cargadaG get() = cargas.sumOf { it.gramos }
    val dejadaG get() = dejadasHoy.sumOf { it.gramos }
    val harinaCargada get() = sumarPorTipo(cargas.map { it.harina })
    val harinaDejada
        get() = sumarPorTipo(dejadasHoy.map { d -> d.harina.associate { it.tipoId to it.bultos } })
    val harinaQueLleva
        get() = harinaCargada.mapValues { it.value - (harinaDejada[it.key] ?: 0) }.filterValues { it > 0 }
    val ventaMasa get() = dejadasHoy.sumOf { it.importeMasa }
    val ventaHarina get() = dejadasHoy.sumOf { it.importeHarina }
    val gananciaHarina
        get() = (dejadasHoy.flatMap { it.harina } + harinaMostrador).sumOf { it.bultos * (it.precio - it.compra) }
    /** Bultos que no cuadran, por tipo; vacío si todo está bien o la ruta sigue abierta. */
    val harinaSinExplicar
        get() = if (cierre == null) emptyMap() else Calculos.cuadrePorTipo(harinaCargada, harinaDejada, harinaDevuelta)

    /** "2 Minsa, 1 Agroinsa". */
    fun nombrar(cantidades: Map<String, Long>) = harinas
        .filter { (cantidades[it.id] ?: 0) != 0L }
        .joinToString { "${cantidades[it.id]} ${it.nombre}" }
        .ifEmpty { "nada" }

    private fun sumarPorTipo(listas: List<Map<String, Long>>): Map<String, Long> =
        listas.flatMap { it.entries }.groupBy({ it.key }, { it.value }).mapValues { it.value.sum() }
    val cobradoEfectivo
        get() = dejadasHoy.filter { it.pago == PagoMasa.EFECTIVO }.sumOf { it.importe } +
            abonos.filter { !it.anterior && !it.transferencia }.sumOf { it.centavos }
    val ventaMostradorHarina get() = harinaMostrador.sumOf { it.bultos * it.precio }
    val gastosDeRuta get() = deHoy(QuienGasta.REPARTIDOR)
    val gastosDeCaja get() = deHoy(QuienGasta.ENCARGADO) + deHoy(QuienGasta.DUENO)

    private fun deHoy(quien: QuienGasta) = gastos
        .filter { !it.anterior && it.deCaja && it.quien == quien }
        .sumOf { it.centavos }

    /** Masa que salió a reparto y ni se dejó ni regresó. Nulo mientras la ruta siga abierta. */
    val masaSinExplicar get() = cierre?.let { Calculos.cuadreRuta(cargadaG, dejadaG, it.devueltoG, it.mermaG) }

    val efectivoSinExplicar
        get() = cierre?.let { Calculos.cuadreEfectivo(cobradoEfectivo, it.efectivoEntregado, gastosDeRuta) }

    fun saldo(cliente: ClienteMolino) = cliente.saldoAnteriorCentavos +
        dejadas.filter { it.clienteId == cliente.id && it.porCobrar }.sumOf { it.importe } -
        abonos.filter { it.clienteId == cliente.id && it.cuenta }.sumOf { it.centavos }
}

/** El servidor del molino: recibe lo que se hizo en este teléfono. */
interface NubeMolino {
    fun enviar(evento: EventoMolino)
}

class MolinoViewModel(app: Application) : AndroidViewModel(app) {
    // Se guardan el maíz, el precio y los gastos; las entregas del prototipo siguen en memoria.
    private val memoria = app.getSharedPreferences("molino", Context.MODE_PRIVATE)

    var estado by mutableStateOf(leer())
        private set

    var nube: NubeMolino? = null
        private set
    val calcomanias = Calcomanias()
    val calcomaniaLocal = Calcomanias()

    init {
        revisarFecha()
    }

    fun conectar(nueva: NubeMolino) {
        nube = nueva
        estado = MolinoEventos.vacio()
    }

    fun recibir(eventos: List<EventoMolino>) {
        estado = MolinoEventos.reconstruir(eventos, hoy())
    }

    /** Al salir no debe quedar en pantalla nada de lo que bajó del servidor. */
    fun desconectar() {
        if (nube == null) return
        nube = null
        calcomanias.quitar()
        calcomaniaLocal.quitar()
        estado = leer()
    }

    /** Con servidor se manda y regresa por la escucha; sin él se aplica aquí mismo. */
    private fun emitir(tipo: String, datos: Map<String, Any> = emptyMap(), clienteId: Int? = null): Int {
        val servidor = nube
        val id = if (servidor != null) Random.nextInt(1, Int.MAX_VALUE) else siguienteId()
        val evento = EventoMolino(
            id, tipo, hoy(), ahora(), clienteId?.toString() ?: "", datos, System.currentTimeMillis(),
        )
        if (servidor != null) servidor.enviar(evento) else cambiar(MolinoEventos.aplicar(estado, evento))
        return id
    }

    private fun siguienteId() = (
        estado.dejadas.map { it.id } + estado.abonos.map { it.id } + estado.cargas.map { it.id }
        ).maxOrNull()?.plus(1) ?: 1

    private fun hoy() = LocalDate.now(ZoneId.of("America/Mexico_City")).toString()

    private fun ahora(): String = LocalTime.now(ZoneId.of("America/Mexico_City"))
        .format(DateTimeFormatter.ofPattern("HH:mm"))

    private fun leer(): EstadoMolino {
        val base = EstadoMolino()
        val v = memoria.getString("maiz", null)?.split(",")
        val maiz = if (v == null) base.maiz else base.maiz.copy(
            existenciaInicialG = v[0].toLong(),
            entradasG = v[1].toLong(),
            existenciaFinalG = v[2].toLongOrNull(),
            rendimiento = v[3].toLong(),
        )
        return base.copy(
            maiz = maiz,
            precioMaizCentavos = memoria.getLong("precioMaiz", base.precioMaizCentavos),
            harinas = memoria.getString("harinas", null)?.let { leerHarinas(it) } ?: base.harinas,
            harinaLlegada = leerCantidades(memoria.getString("llegada", "{}")!!),
            harinaContada = leerCantidades(memoria.getString("contada", "{}")!!),
            harinaMostrador = leerMostrador(memoria.getString("mostrador", "[]")!!),
            clientes = memoria.getString("clientes", null)?.let { leerClientes(it) } ?: base.clientes,
            gastos = gastosDeJson(memoria.getString("gastos", "[]")!!),
        )
    }

    private fun cambiar(nuevo: EstadoMolino) {
        estado = nuevo
        val m = nuevo.maiz
        memoria.edit()
            .putString("maiz", "${m.existenciaInicialG},${m.entradasG},${m.existenciaFinalG ?: ""},${m.rendimiento}")
            .putLong("precioMaiz", nuevo.precioMaizCentavos)
            .putString("harinas", harinasAJson(nuevo.harinas))
            .putString("llegada", JSONObject(nuevo.harinaLlegada).toString())
            .putString("contada", JSONObject(nuevo.harinaContada).toString())
            .putString("mostrador", mostradorAJson(nuevo.harinaMostrador))
            .putString("clientes", clientesAJson(nuevo.clientes))
            .putString("gastos", nuevo.gastos.aJson())
            .apply()
    }

    private fun clientesAJson(clientes: List<ClienteMolino>): String {
        val lista = JSONArray()
        clientes.forEach {
            lista.put(
                JSONObject().put("id", it.id).put("nombre", it.nombre).put("telefono", it.telefono)
                    .put("precio", it.precioBultoCentavos).put("saldo", it.saldoAnteriorCentavos)
                    .put("harinas", JSONObject(it.preciosHarina)),
            )
        }
        return lista.toString()
    }

    private fun leerClientes(texto: String): List<ClienteMolino> {
        val lista = JSONArray(texto)
        return List(lista.length()) { i ->
            val o = lista.getJSONObject(i)
            ClienteMolino(
                o.getInt("id"), o.getString("nombre"), o.getString("telefono"),
                o.getLong("precio"), o.getLong("saldo"),
                o.optJSONObject("harinas")?.let { p -> p.keys().asSequence().associateWith { p.getLong(it) } }
                    ?: emptyMap(),
            )
        }
    }

    private fun harinasAJson(harinas: List<TipoHarina>): String {
        val lista = JSONArray()
        harinas.forEach {
            lista.put(
                JSONObject().put("id", it.id).put("nombre", it.nombre).put("color", it.color)
                    .put("compra", it.compraCentavos).put("venta", it.ventaCentavos).put("bodega", it.enBodega),
            )
        }
        return lista.toString()
    }

    private fun leerHarinas(texto: String): List<TipoHarina> {
        val lista = JSONArray(texto)
        return List(lista.length()) { i ->
            val o = lista.getJSONObject(i)
            TipoHarina(
                o.getString("id"), o.getString("nombre"), o.getLong("color"),
                o.getLong("compra"), o.getLong("venta"), o.getLong("bodega"),
            )
        }
    }

    private fun leerCantidades(texto: String): Map<String, Long> {
        val o = JSONObject(texto)
        return o.keys().asSequence().associateWith { o.getLong(it) }
    }

    private fun mostradorAJson(mostrador: List<HarinaDejada>): String {
        val lista = JSONArray()
        mostrador.forEach {
            lista.put(
                JSONObject().put("tipo", it.tipoId).put("nombre", it.nombre).put("bultos", it.bultos)
                    .put("precio", it.precio).put("compra", it.compra),
            )
        }
        return lista.toString()
    }

    private fun leerMostrador(texto: String): List<HarinaDejada> {
        val lista = JSONArray(texto)
        return List(lista.length()) { i ->
            val o = lista.getJSONObject(i)
            HarinaDejada(
                o.getString("tipo"), o.getString("nombre"), o.getLong("bultos"),
                o.getLong("precio"), o.getLong("compra"),
            )
        }
    }

    fun revisarFecha() {
        if (nube != null) return
        val guardada = memoria.getString("fecha", null)
        if (guardada != null && guardada != hoy()) nuevoDia()
        memoria.edit().putString("fecha", hoy()).apply()
    }

    fun nuevoDia() {
        if (nube == null) cambiar(MolinoEventos.diaSiguiente(estado))
    }

    fun reiniciar() {
        memoria.edit().clear().putString("fecha", hoy()).apply()
        estado = EstadoMolino()
    }

    private fun turno(tipo: String, quien: QuienGasta) {
        emitir(tipo, mapOf("quien" to quien.name))
    }

    fun escanearEntrada(quien: QuienGasta) = turno("entrada", quien)

    fun escanearSalida(quien: QuienGasta) = turno("salida", quien)

    /** Reabre un turno ya cerrado y deja el aviso para el dueño. */
    fun continuarTurno(quien: QuienGasta) = turno("continuar", quien)

    fun sumarMaiz(gramos: Long) {
        emitir("maiz", mapOf("gramos" to gramos))
    }

    private fun hayEnBodega(cantidades: Map<String, Long>) =
        estado.harinas.all { (cantidades[it.id] ?: 0) <= it.enBodega }

    fun sumarHarina(cantidades: Map<String, Long>) {
        emitir("harina", mapOf("harina" to cantidades))
    }

    /** Cada harina se cuenta una vez al día. Lo que falta se vendió en mostrador. */
    fun contarHarina(tipoId: String, sobro: Long) {
        val tipo = estado.harinas.firstOrNull { it.id == tipoId } ?: return
        if (tipoId in estado.harinaContada || !estado.cargasConfirmadas || sobro !in 0..tipo.enBodega) return
        emitir("contarHarina", mapOf("harina" to tipoId, "sobro" to sobro))
    }

    fun abonar(clienteId: Int, centavos: Long, transferencia: Boolean) {
        if (estado.cierre != null) return
        emitir("abonar", mapOf("centavos" to centavos, "transferencia" to transferencia), clienteId)
    }

    fun confirmarEntrega(id: Int, bien: Boolean, nota: String) {
        val dejada = estado.dejadas.firstOrNull { it.id == id } ?: return
        emitir("confirmarEntrega", mapOf("entrega" to id.toLong(), "bien" to bien, "nota" to nota), dejada.clienteId)
    }

    fun confirmarAbono(id: Int, bien: Boolean) {
        val abono = estado.abonos.firstOrNull { it.id == id } ?: return
        emitir("confirmarAbono", mapOf("abono" to id.toLong(), "bien" to bien), abono.clienteId)
    }

    /** El conteo se guarda una sola vez al día. */
    fun contarMaiz(gramos: Long) {
        val m = estado.maiz
        if (m.existenciaFinalG != null || gramos > m.existenciaInicialG + m.entradasG) return
        emitir("contarMaiz", mapOf("gramos" to gramos))
    }

    fun cargar(gramos: Long, harina: Map<String, Long>) {
        if (estado.cierre != null || !hayEnBodega(harina)) return
        emitir("cargar", mapOf("gramos" to gramos, "harina" to harina))
    }

    fun confirmarCarga(id: Int) {
        emitir("confirmarCarga", mapOf("carga" to id.toLong()))
    }

    /** No coincide: se anula, la harina vuelve a la bodega y se avisa al dueño. */
    fun rechazarCarga(id: Int) {
        if (estado.cargas.none { it.id == id && !it.confirmada }) return
        emitir("rechazarCarga", mapOf("carga" to id.toLong()))
    }

    fun dejar(clienteId: Int, gramos: Long, harina: Map<String, Long>, pago: PagoMasa) {
        if (estado.cierre != null || !estado.cargasConfirmadas) return
        val cliente = estado.clientes.firstOrNull { it.id == clienteId } ?: return
        val deHarina = estado.harinas.mapNotNull { tipo ->
            val bultos = harina[tipo.id] ?: return@mapNotNull null
            mapOf(
                "tipo" to tipo.id, "nombre" to tipo.nombre, "bultos" to bultos,
                "precio" to cliente.precioDe(tipo), "compra" to tipo.compraCentavos,
            )
        }
        emitir(
            "dejar",
            mapOf("gramos" to gramos, "precio" to cliente.precioBultoCentavos, "pago" to pago.name, "harina" to deHarina),
            clienteId,
        )
    }

    fun verificarTransferencia(id: Int) {
        emitir("verificar", mapOf("pago" to id.toLong()))
    }

    fun cerrarRuta(devueltoG: Long, harinaDevuelta: Map<String, Long>, efectivo: Long) {
        if (!estado.cargasConfirmadas) return
        emitir("cerrarRuta", mapOf("devueltoG" to devueltoG, "efectivo" to efectivo, "harina" to harinaDevuelta))
    }

    fun hacerCorte(fondo: Long, contado: Long) {
        val e = estado
        val cierre = e.cierre ?: return
        if (e.maiz.existenciaFinalG == null || e.harinaPorContar.isNotEmpty()) return
        val esperado = Calculos.dineroEsperado(fondo, e.ventaMostradorHarina, cierre.efectivoEntregado, e.gastosDeCaja)
        emitir("corte", mapOf("esperado" to esperado, "contado" to contado))
    }

    fun gastar(categoria: CategoriaGasto, centavos: Long, detalle: DetalleGasto, quien: QuienGasta) {
        emitir(
            "gasto",
            mapOf(
                "categoria" to categoria.name, "centavos" to centavos, "nota" to detalle.nota, "quien" to quien.name,
                // Con el corte hecho, lo del dueño ya no sale de la caja de hoy.
                "deCaja" to (quien != QuienGasta.DUENO || estado.corte == null),
                "quienPago" to detalle.quienPago, "aQuien" to detalle.aQuien, "foto" to detalle.foto,
            ),
        )
    }

    /** Devuelve el id de la tortillería nueva. */
    fun altaCliente(nombre: String, telefono: String, precioBultoCentavos: Long): Int {
        val id = if (nube != null) Random.nextInt(1, Int.MAX_VALUE)
        else (estado.clientes.maxOfOrNull { it.id } ?: 0) + 1
        emitir("altaCliente", mapOf("nombre" to nombre, "telefono" to telefono, "precio" to precioBultoCentavos), id)
        return id
    }

    fun editarCliente(id: Int, nombre: String, telefono: String) =
        emitir("editarCliente", mapOf("nombre" to nombre, "telefono" to telefono), id)

    fun cambiarPrecioHarina(clienteId: Int, tipoId: String, centavos: Long) {
        emitir("precioHarinaCliente", mapOf("harina" to tipoId, "precio" to centavos), clienteId)
    }

    fun agregarHarina(nombre: String, compra: Long, venta: Long) {
        val color = COLORES_EXTRA[estado.harinas.size % COLORES_EXTRA.size]
        val id = "otra${if (nube != null) Random.nextInt(1, Int.MAX_VALUE) else estado.harinas.size}"
        emitir(
            "agregarHarina",
            mapOf("harina" to id, "nombre" to nombre, "color" to color, "compra" to compra, "venta" to venta),
        )
    }

    fun cambiarPrecioCliente(id: Int, centavos: Long) {
        emitir("precioCliente", mapOf("precio" to centavos), id)
    }

    fun cambiarPrecioMaiz(centavos: Long) {
        emitir("precioMaiz", mapOf("precio" to centavos))
    }

    fun cambiarPreciosHarina(tipoId: String, compra: Long, venta: Long) {
        emitir("precioHarina", mapOf("harina" to tipoId, "compra" to compra, "venta" to venta))
    }

    fun cambiarRendimiento(masaPorBultoG: Long) {
        emitir("rendimiento", mapOf("rendimiento" to Calculos.rendimientoPorBulto(masaPorBultoG, BULTO_G)))
    }
}
