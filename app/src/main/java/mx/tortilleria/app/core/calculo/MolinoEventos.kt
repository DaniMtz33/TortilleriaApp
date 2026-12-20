package mx.tortilleria.app.core.calculo

import mx.tortilleria.app.core.datos.AbonoMasa
import mx.tortilleria.app.core.datos.CargaMolino
import mx.tortilleria.app.core.datos.ClienteMolino
import mx.tortilleria.app.core.datos.CorteMolino
import mx.tortilleria.app.core.datos.DejadaMasa
import mx.tortilleria.app.core.datos.EstadoMolino
import mx.tortilleria.app.core.datos.HARINAS_COMUNES
import mx.tortilleria.app.core.datos.HarinaDejada
import mx.tortilleria.app.core.datos.PagoMasa
import mx.tortilleria.app.core.datos.TipoHarina
import mx.tortilleria.app.core.modelo.CategoriaGasto
import mx.tortilleria.app.core.modelo.CierreRuta
import mx.tortilleria.app.core.modelo.Confirmacion
import mx.tortilleria.app.core.modelo.Gasto
import mx.tortilleria.app.core.modelo.Insumo
import mx.tortilleria.app.core.modelo.QuienGasta

/**
 * Algo que alguien hizo en el molino. No se cambia ni se borra: el día se arma aplicando
 * los eventos en orden, así todos los teléfonos llegan al mismo resultado.
 */
data class EventoMolino(
    val id: Int,
    val tipo: String,
    val fecha: String,
    val hora: String,
    /** La tortillería a la que le toca verlo; vacío si no es de ninguna. */
    val clienteId: String = "",
    val datos: Map<String, Any> = emptyMap(),
    /** Para ordenar los de un mismo día. */
    val orden: Long = 0,
)

object MolinoEventos {
    /** Con servidor se empieza en ceros: sin tortillerías ni existencias de mentira. */
    fun vacio(): EstadoMolino {
        val base = EstadoMolino()
        return base.copy(
            maiz = base.maiz.copy(existenciaInicialG = 0),
            harinas = HARINAS_COMUNES.map { it.copy(enBodega = 0) },
            clientes = emptyList(),
        )
    }

    fun reconstruir(eventos: List<EventoMolino>, hoy: String): EstadoMolino {
        var estado = vacio()
        var fecha: String? = null
        eventos.sortedWith(compareBy<EventoMolino> { it.fecha }.thenBy { it.orden }).forEach {
            if (fecha != null && it.fecha != fecha) estado = diaSiguiente(estado)
            fecha = it.fecha
            estado = aplicar(estado, it)
        }
        return if (fecha != null && fecha!! < hoy) diaSiguiente(estado) else estado
    }

    /** Conserva maíz, precio, tortillerías y adeudos; limpia lo del día. */
    fun diaSiguiente(e: EstadoMolino) = EstadoMolino(
        maiz = e.maiz.diaSiguiente(),
        precioMaizCentavos = e.precioMaizCentavos,
        harinas = e.harinas,
        clientes = e.clientes.map { c ->
            val pagado = e.abonos.filter { it.clienteId == c.id && it.cuenta }.sumOf { it.centavos }
            c.copy(saldoAnteriorCentavos = c.saldoAnteriorCentavos - pagado)
        },
        abonos = e.abonos.filter { !it.cuenta }.map { it.copy(anterior = true) },
        dejadas = e.dejadas.filter { it.porCobrar }.map { it.copy(anterior = true) },
        gastos = e.gastos.map { it.copy(anterior = true) },
    )

    fun aplicar(e: EstadoMolino, ev: EventoMolino): EstadoMolino {
        fun n(campo: String) = (ev.datos[campo] as? Number)?.toLong() ?: 0
        fun texto(campo: String) = ev.datos[campo] as? String ?: ""
        fun si(campo: String) = ev.datos[campo] == true
        fun cantidades(campo: String) = (ev.datos[campo] as? Map<*, *>).orEmpty()
            .entries.associate { it.key as String to (it.value as Number).toLong() }
        fun bodega(cambios: Map<String, Long>, signo: Int) =
            e.harinas.map { it.copy(enBodega = it.enBodega + signo * (cambios[it.id] ?: 0)) }
        fun compra(categoria: CategoriaGasto, centavos: Long, detalle: String) =
            Gasto(categoria, centavos, detalle, ev.fecha, QuienGasta.ENCARGADO, deCaja = false)
        fun conCliente(id: Int, cambio: (ClienteMolino) -> ClienteMolino) =
            e.copy(clientes = e.clientes.map { if (it.id == id) cambio(it) else it })
        val cliente = ev.clienteId.toIntOrNull() ?: 0
        val quien = QuienGasta.entries.firstOrNull { it.name == texto("quien") } ?: QuienGasta.ENCARGADO
        val encargado = quien == QuienGasta.ENCARGADO

        return when (ev.tipo) {
            "altaCliente" -> if (e.clientes.any { it.id == cliente }) e else e.copy(
                clientes = e.clientes + ClienteMolino(cliente, texto("nombre"), texto("telefono"), n("precio")),
            )
            "editarCliente" -> conCliente(cliente) { it.copy(nombre = texto("nombre"), telefono = texto("telefono")) }
            "precioCliente" -> conCliente(cliente) { it.copy(precioBultoCentavos = n("precio")) }
            "precioHarinaCliente" ->
                conCliente(cliente) { it.copy(preciosHarina = it.preciosHarina + (texto("harina") to n("precio"))) }
            "precioHarina" -> e.copy(
                harinas = e.harinas.map {
                    if (it.id == texto("harina")) it.copy(compraCentavos = n("compra"), ventaCentavos = n("venta")) else it
                },
            )
            "agregarHarina" -> e.copy(
                harinas = e.harinas + TipoHarina(texto("harina"), texto("nombre"), n("color"), n("compra"), n("venta")),
            )
            "precioMaiz" -> e.copy(precioMaizCentavos = n("precio"))
            "rendimiento" -> e.copy(maiz = e.maiz.copy(rendimiento = n("rendimiento")))
            "maiz" -> e.copy(
                maiz = e.maiz.copy(entradasG = e.maiz.entradasG + n("gramos")),
                gastos = e.gastos + compra(
                    CategoriaGasto.MAIZ, Calculos.importeBultos(n("gramos"), e.precioMaizCentavos),
                    "${n("gramos") / 1000} kg",
                ),
            )
            "harina" -> {
                val llego = cantidades("harina")
                e.copy(
                    harinas = bodega(llego, 1),
                    harinaLlegada = e.harinas.associate { it.id to (e.harinaLlegada[it.id] ?: 0) + (llego[it.id] ?: 0) },
                    gastos = e.gastos + e.harinas.mapNotNull { tipo ->
                        val bultos = llego[tipo.id] ?: return@mapNotNull null
                        compra(CategoriaGasto.HARINA, bultos * tipo.compraCentavos, "$bultos bultos de ${tipo.nombre}")
                    },
                )
            }
            "contarHarina" -> {
                val tipo = e.harinas.firstOrNull { it.id == texto("harina") }
                val sobro = n("sobro")
                if (tipo == null || tipo.id in e.harinaContada || sobro !in 0..tipo.enBodega) return e
                val salio =
                    Calculos.harinaMostrador(mapOf(tipo.id to tipo.enBodega), mapOf(tipo.id to sobro))[tipo.id]
                e.copy(
                    harinas = e.harinas.map { if (it.id == tipo.id) it.copy(enBodega = sobro) else it },
                    harinaContada = e.harinaContada + (tipo.id to sobro),
                    harinaMostrador = if (salio == null) e.harinaMostrador else e.harinaMostrador +
                        HarinaDejada(tipo.id, tipo.nombre, salio, tipo.ventaCentavos, tipo.compraCentavos),
                )
            }
            "contarMaiz" -> if (e.maiz.existenciaFinalG != null) e
            else e.copy(maiz = e.maiz.copy(existenciaFinalG = n("gramos")))
            "cargar" -> if (e.cierre != null) e else e.copy(
                cargas = e.cargas + CargaMolino(ev.id, ev.hora, n("gramos"), cantidades("harina")),
                harinas = bodega(cantidades("harina"), -1),
            )
            "confirmarCarga" ->
                e.copy(cargas = e.cargas.map { if (it.id.toLong() == n("carga")) it.copy(confirmada = true) else it })
            "rechazarCarga" -> {
                val carga = e.cargas.firstOrNull { it.id.toLong() == n("carga") && !it.confirmada } ?: return e
                e.copy(
                    cargas = e.cargas - carga,
                    harinas = bodega(carga.harina, 1),
                    avisosDeTurno = e.avisosDeTurno +
                        "La salida de las ${carga.hora} no coincidió; el encargado la rechazó.",
                )
            }
            "dejar" -> if (e.dejadas.any { it.id == ev.id }) e else e.copy(
                dejadas = e.dejadas + DejadaMasa(
                    ev.id, cliente, n("gramos"), n("precio"), ev.hora,
                    PagoMasa.entries.first { it.name == texto("pago") },
                    harina = (ev.datos["harina"] as? List<*>).orEmpty().map { it as Map<*, *> }.map {
                        HarinaDejada(
                            it["tipo"] as String, it["nombre"] as String, (it["bultos"] as Number).toLong(),
                            (it["precio"] as Number).toLong(), (it["compra"] as Number).toLong(),
                        )
                    },
                ),
            )
            "abonar" -> if (e.abonos.any { it.id == ev.id }) e else e.copy(
                abonos = e.abonos + AbonoMasa(ev.id, cliente, n("centavos"), si("transferencia"), ev.hora),
            )
            // La tortillería solo contesta lo suyo y una vez.
            "confirmarEntrega" -> e.copy(
                dejadas = e.dejadas.map {
                    if (it.id.toLong() == n("entrega") && it.clienteId == cliente &&
                        it.confirmacion == Confirmacion.PENDIENTE
                    ) {
                        it.copy(
                            confirmacion = if (si("bien")) Confirmacion.CONFIRMADA else Confirmacion.CON_DIFERENCIA,
                            nota = texto("nota"),
                        )
                    } else it
                },
            )
            "confirmarAbono" -> e.copy(
                abonos = e.abonos.map {
                    if (it.id.toLong() == n("abono") && it.clienteId == cliente &&
                        it.confirmacion == Confirmacion.PENDIENTE
                    ) {
                        it.copy(confirmacion = if (si("bien")) Confirmacion.CONFIRMADA else Confirmacion.CON_DIFERENCIA)
                    } else it
                },
            )
            "verificar" -> e.copy(
                dejadas = e.dejadas.map { if (it.id.toLong() == n("pago")) it.copy(verificada = true) else it },
                abonos = e.abonos.map { if (it.id.toLong() == n("pago")) it.copy(verificada = true) else it },
            )
            "cerrarRuta" -> if (e.cierre != null) e else e.copy(
                cierre = CierreRuta(n("devueltoG"), 0, n("efectivo")),
                harinaDevuelta = cantidades("harina"),
                harinas = bodega(cantidades("harina"), 1),
            )
            "corte" -> if (e.corte != null) e
            else e.copy(corte = CorteMolino(ev.hora, n("esperado"), n("contado")))
            "gasto" -> e.copy(
                gastos = e.gastos + Gasto(
                    CategoriaGasto.valueOf(texto("categoria")), n("centavos"), texto("nota"), ev.fecha, quien,
                    deCaja = si("deCaja"), quienPago = texto("quienPago"), aQuien = texto("aQuien"),
                    foto = texto("foto"),
                ),
            )
            "entrada" -> if (encargado) e.copy(entradaEncargado = ev.hora) else e.copy(entradaRepartidor = ev.hora)
            "salida" -> if (encargado) e.copy(salidaEncargado = ev.hora) else e.copy(salidaRepartidor = ev.hora)
            "continuar" -> {
                val salida = (if (encargado) e.salidaEncargado else e.salidaRepartidor) ?: return e
                val base = e.copy(
                    avisosDeTurno = e.avisosDeTurno +
                        "${quien.texto}: marcó salida por error a las $salida y continuó a las ${ev.hora}.",
                )
                if (encargado) base.copy(salidaEncargado = null) else base.copy(salidaRepartidor = null)
            }
            else -> e
        }
    }
}
