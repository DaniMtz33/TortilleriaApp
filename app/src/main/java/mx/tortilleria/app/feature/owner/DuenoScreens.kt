package mx.tortilleria.app.feature.owner

import mx.tortilleria.app.core.ui.SinGastosHoy
import mx.tortilleria.app.core.ui.coloresDeChip
import mx.tortilleria.app.feature.branch.RutasPorRepartidor
import mx.tortilleria.app.core.ui.CampoConBoton
import mx.tortilleria.app.core.ui.Opciones
import mx.tortilleria.app.core.ui.EstadoVacio
import mx.tortilleria.app.core.ui.Seccion
import mx.tortilleria.app.core.ui.Divisor
import mx.tortilleria.app.R
import mx.tortilleria.app.core.modelo.Gasto
import mx.tortilleria.app.core.ui.RenglonGasto
import androidx.compose.ui.unit.dp
import mx.tortilleria.app.core.ui.GraficaBarras
import mx.tortilleria.app.core.ui.FormularioGasto
import mx.tortilleria.app.core.modelo.porCategoria
import mx.tortilleria.app.core.modelo.QuienGasta
import mx.tortilleria.app.core.modelo.CategoriaGasto
import java.util.Locale
import java.time.format.DateTimeFormatter
import java.time.ZoneId
import java.time.LocalDate
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import mx.tortilleria.app.core.ui.Cifra
import mx.tortilleria.app.core.ui.BotonMenu
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.toMutableStateList
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import mx.tortilleria.app.core.calculo.Calculos
import mx.tortilleria.app.core.datos.PrototipoViewModel
import mx.tortilleria.app.core.modelo.Confirmacion
import mx.tortilleria.app.core.modelo.EstadoSolicitud
import mx.tortilleria.app.core.modelo.EstadoPago
import mx.tortilleria.app.core.modelo.FormaPago
import mx.tortilleria.app.core.ui.Aviso
import mx.tortilleria.app.core.ui.BotonGrande
import mx.tortilleria.app.core.ui.BotonSecundario
import mx.tortilleria.app.core.ui.CampoNumero
import mx.tortilleria.app.core.ui.Dato
import mx.tortilleria.app.core.ui.InsumosOcupados
import mx.tortilleria.app.core.ui.Pantalla
import mx.tortilleria.app.core.ui.Tarjeta
import mx.tortilleria.app.core.ui.aCentavos
import mx.tortilleria.app.core.ui.aGramos
import mx.tortilleria.app.core.ui.kilos
import mx.tortilleria.app.core.ui.pesos

@Composable
fun ResumenDueno(vm: PrototipoViewModel, ir: (String) -> Unit, atras: () -> Unit) {
    val e = vm.estado
    if (!e.rendimientosListos) {
        PrimerosRendimientos(vm, atras)
        return
    }
    Pantalla("Resumen del día", atras) {
        Tarjeta("Hoy") {
            Dato("Producido", if (e.insumosContados) kilos(e.producidoG) else "Falta contar insumos")
            Divisor()
            Dato("Entregado a tiendas", kilos(e.entregadoG))
            Divisor()
            Dato("Vendido en mostrador", e.corte?.let { kilos(it.mostradorG) } ?: "Sin corte")
            Divisor()
            Dato("Diferencia de caja", e.corte?.let { pesos(it.diferencia) } ?: "Sin corte")
        }
        RutasPorRepartidor(e)
        Tarjeta("Personal") {
            Dato("Encargado", "${e.entradaEncargado ?: "Sin entrada"} a ${e.salidaEncargado ?: "—"}")
            Divisor()
            Dato("Repartidor", "${e.entradaRepartidor ?: "Sin entrada"} a ${e.salidaRepartidor ?: "—"}")
        }
        e.avisosDeTurno.forEach { Aviso(it) }
        if (e.corte?.faltaDinero == true) Aviso("Falta dinero en el corte.")
        val porVerificar = e.pagos.count { it.estado == EstadoPago.POR_VERIFICAR }
        val diferencias = e.entregas.count { it.confirmacion == Confirmacion.CON_DIFERENCIA }
        if (diferencias > 0) Aviso("Tiendas que reportan diferencia: $diferencias")
        val solicitudes = e.solicitudes.count { it.estado == EstadoSolicitud.PENDIENTE }
        Seccion("Operación y caja") {
            BotonMenu(R.drawable.ic_solicitudes, "Solicitudes de cambio ($solicitudes)") { ir("solicitudes") }
            BotonMenu(R.drawable.ic_gastos, "Registrar gasto") { ir("gastosDueno") }
            BotonMenu(R.drawable.ic_gastos_mes, "Gastos del mes") { ir("gastosMes") }
            BotonMenu(R.drawable.ic_corte, "Detalle del corte", activo = e.corte != null) { ir("detalleCorte") }
        }
        Seccion("Tiendas y entregas") {
            BotonMenu(R.drawable.ic_entregas, "Entregas por tienda") { ir("entregas") }
            BotonMenu(R.drawable.ic_pagos, "Pagos por verificar ($porVerificar)") { ir("pagos") }
            BotonMenu(R.drawable.ic_adeudos, "Adeudos por tienda") { ir("adeudos") }
            BotonMenu(R.drawable.ic_alta_tienda, "Alta de tienda") { ir("altaTienda") }
            BotonMenu(R.drawable.ic_pedidos, "Pedidos (${e.pedidos.count { !it.cancelado }})") { ir("pedidos") }
        }
        Seccion("Configuración") {
            BotonMenu(R.drawable.ic_precios, "Precios y rendimientos") { ir("catalogo") }
            BotonMenu(R.drawable.ic_qr, "Códigos QR") { ir("qr/TORTILLERIA") }
            BotonMenu(R.drawable.ic_personal, "Personal y accesos") { ir("personal/TORTILLERIA") }
        }
    }
}

@Composable
fun DetalleCorte(vm: PrototipoViewModel, atras: () -> Unit) {
    Pantalla("Detalle del corte", atras) {
        val c = vm.estado.corte ?: return@Pantalla
        InsumosOcupados(c.usos.map { it.nombre to it })
        Tarjeta("Kilos") {
            Dato("Sobrante de ayer", kilos(c.sobranteInicialG))
            Dato("+ Producido", kilos(c.producidoG))
            Dato("− Cargado a reparto", kilos(c.cargadoG))
            Dato("+ Regresado", kilos(c.devueltoG))
            Dato("− Sobrante de hoy", kilos(c.sobranteFinalG))
            Dato("− Merma", kilos(c.mermaG))
            Dato("= Mostrador", kilos(c.mostradorG))
        }
        Tarjeta("Dinero") {
            Dato("Fondo", pesos(c.fondo))
            Dato("+ Mostrador a ${pesos(c.precioCentavos)}", pesos(c.venta))
            Dato("+ Efectivo de reparto", pesos(c.cobros))
            Dato("− Gastos", pesos(c.gastos))
            Dato("= Esperado", pesos(c.esperado))
            Dato("Contado", pesos(c.contado))
            Cifra("Diferencia", pesos(c.diferencia), alerta = c.diferencia < 0)
        }
    }
}

@Composable
fun PagosPorVerificar(vm: PrototipoViewModel, atras: () -> Unit) {
    val e = vm.estado
    Pantalla("Pagos por revisar", atras) {
        val pagos = e.pagos.filter { it.forma != FormaPago.EFECTIVO || it.porTienda }
        if (pagos.isEmpty()) EstadoVacio(R.drawable.ic_pagos, "No hay pagos que revisar.", "Las transferencias y depósitos aparecerán aquí.")
        pagos.forEach { pago ->
            Tarjeta(e.tienda(pago.tiendaId).nombre) {
                Dato(pago.forma.texto, pesos(pago.centavos))
                Dato(
                    "Lo reportó",
                    listOfNotNull(
                        "Repartidor".takeIf { pago.porRepartidor },
                        "Tienda".takeIf { pago.porTienda },
                    ).joinToString(" y "),
                )
                if (pago.forma != FormaPago.EFECTIVO) {
                    Dato("Comprobante", if (pago.conComprobante) "Adjunto (simulado)" else "Sin comprobante")
                }
                Dato("Estado", pago.estado.texto)
                if (pago.estado == EstadoPago.POR_VERIFICAR) {
                    BotonGrande("Confirmar que llegó") { vm.revisarPago(pago.id, EstadoPago.CONFIRMADO) }
                    BotonSecundario("Rechazar") { vm.revisarPago(pago.id, EstadoPago.RECHAZADO) }
                }
            }
        }
    }
}

@Composable
private fun PreguntaNixtamal(vm: PrototipoViewModel) {
    val si = vm.estado.nixtamaliza
    Tarjeta("¿Haces nixtamal?") {
        Text(
            if (si) "Sí, muelo mi maíz. Se cuenta el bulto de maíz."
            else "No, me traen la masa. No se usa el bulto de maíz.",
        )
        Opciones(listOf(true, false), si, { if (it) "Nixtamalizo" else "No nixtamalizo" }) { vm.cambiarNixtamal(it) }
    }
}

/** Se pregunta una sola vez; después se cambia en "Precios y rendimientos". */
@Composable
private fun PrimerosRendimientos(vm: PrototipoViewModel, atras: () -> Unit) {
    val textos = rememberSaveable(saver = listSaver(save = { it.toList() }, restore = { it.toMutableStateList() })) {
        mutableStateListOf("", "", "")
    }
    val normales = mapOf("harina" to "38 a 42", "masa" to "39 a 42", "maiz" to "66 a 82")
    Pantalla("Tus rendimientos", atras) {
        Text("Antes de empezar: ¿cuántos kilos de tortilla esperas de cada bulto? Con esto la app calcula lo que se produjo.")
        PreguntaNixtamal(vm)
        val insumos = vm.estado.insumosEnUso
        insumos.forEachIndexed { i, insumo ->
            Tarjeta("${insumo.nombre} (${kilos(insumo.pesoBultoG)})") {
                normales[insumo.id]?.let { Text("Lo normal: $it kg de tortilla") }
                CampoNumero("Tortilla de ${insumo.nombre.lowercase()} (kg)", textos[i]) { textos[i] = it }
            }
        }
        val valores = textos.take(insumos.size).map { aGramos(it) }
        val listo = valores.size == insumos.size && valores.all { it != null && it > 0 && it <= 500_000 }
        BotonGrande("Guardar mis rendimientos", activo = listo) {
            vm.fijarRendimientos(insumos.indices.associate { insumos[it].id to valores[it]!! })
        }
    }
}

@Composable
fun GastosDelDueno(vm: PrototipoViewModel, atras: () -> Unit) {
    var deCaja by rememberSaveable { mutableStateOf(false) }
    val e = vm.estado
    Pantalla("Registrar gasto", atras) {
        Text("¿De dónde salió el dinero?")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !deCaja,
                onClick = { deCaja = false },
                label = { Text("Aparte") },
                colors = coloresDeChip(),
            )
            FilterChip(
                selected = deCaja,
                enabled = e.corte == null,
                onClick = { deCaja = true },
                label = { Text("De la caja de hoy") },
                colors = coloresDeChip(),
            )
        }
        FormularioGasto(CategoriaGasto.entries) { categoria, centavos, nota ->
            vm.gastar(categoria, centavos, nota, QuienGasta.DUENO, deCaja && e.corte == null)
        }
        val anotados = e.gastos.filter { !it.anterior && it.quien == QuienGasta.DUENO }.asReversed()
        if (anotados.isEmpty()) SinGastosHoy()
        anotados.forEach { RenglonGasto(it) }
    }
}

@Composable
fun GastosDelMes(vm: PrototipoViewModel, atras: () -> Unit) = ResumenDelMes(vm.estado.gastos, atras)

/** Sirve igual para la tortillería y para el molino. */
@Composable
fun ResumenDelMes(gastos: List<Gasto>, atras: () -> Unit) {
    val hoy = LocalDate.now(ZoneId.of("America/Mexico_City"))
    val mes = hoy.toString().take(7)
    val categorias = gastos.porCategoria(mes)
    val retiros = gastos.filter { it.fecha.startsWith(mes) && it.categoria == CategoriaGasto.RETIRO }
        .sumOf { it.centavos }
    val nombre = hoy.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale("es", "MX")))
    Pantalla("Gastos del mes", atras) {
        Cifra("Gastos de $nombre", pesos(categorias.sumOf { it.second }))
        if (categorias.isEmpty()) {
            EstadoVacio(
                R.drawable.ic_gastos_mes,
                "Todavía no hay gastos este mes.",
                "Aquí verás en qué se fue el dinero.",
                completo = false,
            )
        } else {
            Tarjeta("En qué se fue") {
                GraficaBarras(categorias.map { (c, total) -> c.texto to total }, categorias.map { (c, _) -> c.dibujo })
            }
        }
        if (retiros > 0) Dato("💸 Retiros de efectivo (aparte)", pesos(retiros))
        val delMes = gastos.filter { it.fecha.startsWith(mes) }
        if (delMes.isNotEmpty()) {
            Tarjeta("Cada gasto") { delMes.asReversed().forEach { RenglonGasto(it, conOrigen = true) } }
        }
    }
}

@Composable
fun Solicitudes(vm: PrototipoViewModel, atras: () -> Unit) {
    val e = vm.estado
    Pantalla("Solicitudes de cambio", atras) {
        if (e.solicitudes.isEmpty()) EstadoVacio(R.drawable.ic_solicitudes, "No hay solicitudes.", "Cuando alguien pida un cambio, lo verás aquí.")
        e.solicitudes.asReversed().forEach { s ->
            val titulo = if (s.viajeId == null) {
                "Sobrante de " + e.insumos.first { it.id == s.insumoId }.nombre
            } else {
                "Carga de reparto " + (e.viajes.firstOrNull { it.id == s.viajeId }?.hora ?: "")
            }
            Tarjeta(titulo) {
                Dato("Día", s.fecha)
                if (s.viajeId != null) Dato("La pidió", if (s.porRepartidor) "Repartidor" else "Encargado")
                Dato("Se había guardado", kilos(s.anteriorG))
                Dato("Quiere cambiarlo a", kilos(s.nuevoG))
                Text("Motivo: ${s.motivo}")
                if (s.estado == EstadoSolicitud.PENDIENTE) {
                    BotonGrande("Autorizar el cambio") { vm.resolverSolicitud(s.id, true) }
                    BotonSecundario("Rechazar") { vm.resolverSolicitud(s.id, false) }
                } else {
                    Dato("Estado", s.estado.texto)
                }
            }
        }
    }
}

@Composable
fun EntregasPorTienda(vm: PrototipoViewModel, atras: () -> Unit) {
    val e = vm.estado
    Pantalla("Entregas por tienda", atras) {
        if (e.tiendas.isEmpty()) EstadoVacio(R.drawable.ic_entregas, "Todavía no hay tiendas.", "Da de alta una tienda para ver sus entregas.")
        e.tiendas.forEach { tienda ->
            Tarjeta(tienda.nombre) {
                val entregas = e.entregas.filter { it.tiendaId == tienda.id }
                if (!tienda.tieneApp) Text("Sin app: no recibe avisos.")
                if (entregas.isEmpty()) Text("Sin entregas hoy.")
                entregas.forEach {
                    Dato("${it.hora} · ${kilos(it.gramos)}", it.confirmacion.texto)
                    if (it.devueltoG > 0) Dato("Regresó", kilos(it.devueltoG))
                    it.recibidoG?.let { recibido -> Aviso("La tienda dice que recibió ${kilos(recibido)}") }
                    if (it.nota.isNotBlank()) Text("Nota: ${it.nota}")
                }
            }
        }
    }
}

@Composable
fun Adeudos(vm: PrototipoViewModel, atras: () -> Unit) {
    val e = vm.estado
    Pantalla("Adeudos por tienda", atras) {
        if (e.tiendas.isEmpty()) EstadoVacio(R.drawable.ic_adeudos, "Todavía no hay tiendas.", "Aquí verás cuánto debe cada una.")
        e.tiendas.forEach { tienda ->
            Tarjeta(tienda.nombre) {
                Dato("Saldo", pesos(e.saldo(tienda)))
                Dato(
                    "Entregado hoy",
                    kilos(e.entregas.filter { it.tiendaId == tienda.id }.sumOf { it.gramos }),
                )
                if (!tienda.tieneApp) Text("Sin app: no recibe avisos.")
            }
        }
    }
}

@Composable
fun Catalogo(vm: PrototipoViewModel, atras: () -> Unit) {
    var precio by rememberSaveable { mutableStateOf("") }
    val e = vm.estado
    Pantalla("Precios y rendimientos", atras) {
        Tarjeta("Mostrador") {
            Dato("Precio actual", pesos(e.precioMostrador) + " por kg")
            val centavos = aCentavos(precio)
            CampoConBoton("Precio nuevo ($)", precio, { precio = it }, "Guardar precio", centavos != null && centavos > 0) {
                vm.cambiarPrecioMostrador(centavos!!)
                precio = ""
            }
        }
        PreguntaNixtamal(vm)
        e.insumosEnUso.forEach { insumo ->
            var rendimiento by rememberSaveable(key = "rend-${insumo.id}") { mutableStateOf("") }
            Tarjeta(insumo.nombre) {
                Dato("1 kg da", kilos(insumo.rendimiento) + " de tortilla")
                Dato(
                    "1 bulto de ${kilos(insumo.pesoBultoG)} da",
                    kilos(Calculos.produccion(insumo.pesoBultoG, insumo.rendimiento)),
                )
                val nuevoRend = if (rendimiento.isBlank()) insumo.rendimiento else {
                    aGramos(rendimiento)?.let { Calculos.rendimientoPorBulto(it, insumo.pesoBultoG) }
                }
                val sirve = rendimiento.isNotBlank() && nuevoRend != null && nuevoRend in 1..10_000
                CampoConBoton("Kilos de tortilla por bulto", rendimiento, { rendimiento = it }, "Guardar", sirve) {
                    vm.configurarInsumo(insumo.id, nuevoRend!!)
                    rendimiento = ""
                }
            }
        }
    }
}
