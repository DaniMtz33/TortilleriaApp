package mx.tortilleria.app.feature.store

import mx.tortilleria.app.core.ui.Opciones
import mx.tortilleria.app.core.ui.BotonSalida
import mx.tortilleria.app.core.ui.EstadoVacio
import mx.tortilleria.app.core.ui.Seccion
import androidx.compose.material3.MaterialTheme
import java.time.temporal.ChronoUnit
import mx.tortilleria.app.core.modelo.Pedido
import mx.tortilleria.app.core.calculo.Pedidos
import mx.tortilleria.app.R
import mx.tortilleria.app.core.ui.Cifra
import mx.tortilleria.app.core.ui.BotonMenu
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import mx.tortilleria.app.core.datos.PrototipoViewModel
import mx.tortilleria.app.core.modelo.Confirmacion
import mx.tortilleria.app.core.modelo.Entrega
import mx.tortilleria.app.core.modelo.EstadoPago
import mx.tortilleria.app.core.modelo.FormaPago
import mx.tortilleria.app.core.ui.BotonGrande
import mx.tortilleria.app.core.ui.colorDeCobro
import mx.tortilleria.app.core.ui.BotonSecundario
import mx.tortilleria.app.core.ui.CampoNumero
import mx.tortilleria.app.core.ui.CampoTexto
import mx.tortilleria.app.core.ui.Dato
import mx.tortilleria.app.core.ui.Pantalla
import mx.tortilleria.app.core.ui.Tarjeta
import mx.tortilleria.app.core.ui.aCentavos
import mx.tortilleria.app.core.ui.aGramos
import mx.tortilleria.app.core.ui.kilos
import mx.tortilleria.app.core.ui.pesos

/** Cada pantalla recibe el id de la tienda: la tienda solo ve lo suyo (RF-02). */
fun NavGraphBuilder.rutasTienda(vm: PrototipoViewModel, ir: (String) -> Unit, atras: () -> Unit) {
    composable("tienda") { ElegirTienda(vm, ir, atras) }
    fun conId(ruta: String, pantalla: @Composable (Int) -> Unit) =
        composable("$ruta/{id}", listOf(navArgument("id") { type = NavType.IntType })) {
            pantalla(it.arguments!!.getInt("id"))
        }
    conId("menuTienda") { MenuTienda(vm, it, ir, atras) }
    conId("porConfirmar") { PorConfirmar(vm, it, atras) }
    conId("historial") { Historial(vm, it, atras) }
    conId("saldo") { Saldo(vm, it, atras) }
    conId("pedido") { NuevoPedido(vm, it, atras) }
}

@Composable
private fun ElegirTienda(vm: PrototipoViewModel, ir: (String) -> Unit, atras: () -> Unit) {
    Pantalla("Tienda", atras) {
        if (vm.estado.tiendas.isEmpty()) {
            EstadoVacio(R.drawable.ic_tienda, "Todavía no hay tiendas.", "El dueño las da de alta.")
        } else {
            Text("Simulado: en la app real se entra con código de invitación y PIN.")
        }
        vm.estado.tiendas.forEach { tienda ->
            BotonMenu(R.drawable.ic_tienda, tienda.nombre) {
                vm.tiendaEntro(tienda.id)
                ir("menuTienda/${tienda.id}")
            }
        }
    }
}

@Composable
private fun MenuTienda(vm: PrototipoViewModel, id: Int, ir: (String) -> Unit, atras: () -> Unit) {
    val e = vm.estado
    val pendientes = e.entregas.count { it.tiendaId == id && it.confirmacion == Confirmacion.PENDIENTE }
    Pantalla(e.tienda(id).nombre, atras) {
        Seccion("Tus entregas y pagos") {
            BotonMenu(R.drawable.ic_por_confirmar, "Entregas por confirmar ($pendientes)") { ir("porConfirmar/$id") }
            BotonMenu(R.drawable.ic_historial, "Historial") { ir("historial/$id") }
            BotonMenu(R.drawable.ic_saldo, "Saldo") { ir("saldo/$id") }
        }
        Seccion("Pedidos") {
            BotonMenu(R.drawable.ic_nuevo_pedido, "Nuevo pedido") { ir("pedido/$id") }
        }
    }
}

@Composable
private fun PorConfirmar(vm: PrototipoViewModel, id: Int, atras: () -> Unit) {
    val pendientes = vm.estado.entregas
        .filter { it.tiendaId == id && it.confirmacion == Confirmacion.PENDIENTE }
    Pantalla("Entregas por confirmar", atras) {
        if (pendientes.isEmpty()) EstadoVacio(R.drawable.ic_por_confirmar, "No tienes entregas por confirmar.", "Cuando te dejen tortillas, aparecerán aquí.")
        pendientes.forEach { TarjetaPorConfirmar(vm, it) }
    }
}

@Composable
private fun TarjetaPorConfirmar(vm: PrototipoViewModel, entrega: Entrega) {
    var reportando by rememberSaveable(key = "rep-${entrega.id}") { mutableStateOf(false) }
    var recibido by rememberSaveable(key = "rec-${entrega.id}") { mutableStateOf("") }
    var nota by rememberSaveable(key = "nota-${entrega.id}") { mutableStateOf("") }
    Tarjeta("Entrega de las ${entrega.hora}") {
        Dato("Kilos", kilos(entrega.gramos))
        if (entrega.devueltoG > 0) Dato("Regresaste", kilos(entrega.devueltoG))
        Dato("Importe", pesos(entrega.importe - entrega.importeDevuelto))
        if (!reportando) {
            BotonGrande("Sí, recibí ${kilos(entrega.gramos)}") { vm.responderEntrega(entrega.id, null) }
            BotonSecundario("Hay una diferencia") { reportando = true }
        } else {
            CampoNumero("Kilos que sí recibiste", recibido) { recibido = it }
            CampoTexto("Nota (opcional)", nota) { nota = it }
            val gramos = aGramos(recibido)
            BotonGrande("Enviar diferencia", activo = gramos != null && gramos != entrega.gramos) {
                vm.responderEntrega(entrega.id, gramos!!, nota.trim())
            }
            BotonSecundario("Cancelar") { reportando = false }
        }
    }
}

@Composable
private fun Historial(vm: PrototipoViewModel, id: Int, atras: () -> Unit) {
    val e = vm.estado
    val tienda = e.tienda(id)
    val entregas = e.entregas.filter { it.tiendaId == id }
    val pagos = e.pagos.filter { it.tiendaId == id }
    Pantalla("Historial", atras) {
        if (entregas.isEmpty() && pagos.isEmpty()) {
            EstadoVacio(
                R.drawable.ic_historial,
                "Sin movimientos hoy",
                "Tus entregas y pagos aparecerán aquí.",
                completo = tienda.anteriores.isEmpty(),
            )
        } else Tarjeta("Hoy") {
            entregas.forEach {
                Dato("Entrega ${it.hora} · ${kilos(it.gramos)}", pesos(it.importe))
                if (it.devueltoG > 0) Dato("Devolución · ${kilos(it.devueltoG)}", "−" + pesos(it.importeDevuelto))
                Text(it.confirmacion.texto)
            }
            pagos.forEach { Dato("Pago en ${it.forma.texto.lowercase()} · ${it.estado.texto}", pesos(it.centavos)) }
        }
        if (tienda.anteriores.isNotEmpty()) {
            Tarjeta("Días anteriores") {
                tienda.anteriores.forEach { Text("${it.fecha}: ${it.detalle}") }
            }
        }
    }
}

@Composable
private fun Saldo(vm: PrototipoViewModel, id: Int, atras: () -> Unit) {
    var monto by rememberSaveable { mutableStateOf("") }
    var forma by rememberSaveable { mutableStateOf(FormaPago.TRANSFERENCIA) }
    var comprobante by rememberSaveable { mutableStateOf(false) }
    var enviado by rememberSaveable { mutableStateOf(false) }
    val e = vm.estado
    val tienda = e.tienda(id)
    Pantalla("Saldo", atras) {
        Cifra("Saldo actual", pesos(e.saldo(tienda)))
        val porVerificar = e.pagos.filter { it.tiendaId == id && it.estado == EstadoPago.POR_VERIFICAR }
        if (porVerificar.isNotEmpty()) {
            Tarjeta("Pagos por verificar") {
                Text("Se descuentan cuando el dueño los confirme.")
                porVerificar.forEach { pago ->
                    Dato(pago.forma.texto, pesos(pago.centavos))
                    if (pago.forma != FormaPago.EFECTIVO) {
                        if (pago.conComprobante) Text("Comprobante adjunto (simulado).")
                        else BotonSecundario("Adjuntar comprobante (simulado)") { vm.tiendaAdjunta(pago.id) }
                    }
                }
            }
        }
        Tarjeta("Avisar un pago") {
            CampoNumero("Cuánto pagaste ($)", monto) {
                monto = it
                enviado = false
            }
            Opciones(FormaPago.entries, forma, { it.texto }) { forma = it }
            if (forma != FormaPago.EFECTIVO) {
                BotonSecundario(if (comprobante) "Comprobante adjunto ✓ (quitar)" else "Adjuntar comprobante (simulado)") {
                    comprobante = !comprobante
                }
            }
            val centavos = aCentavos(monto)
            BotonGrande("Enviar aviso de pago", activo = centavos != null && centavos > 0, color = colorDeCobro) {
                vm.tiendaReportaPago(id, centavos!!, forma, comprobante)
                monto = ""
                comprobante = false
                enviado = true
            }
            if (enviado) Text("Aviso de pago enviado.")
        }
    }
}

@Composable
private fun NuevoPedido(vm: PrototipoViewModel, id: Int, atras: () -> Unit) {
    var texto by rememberSaveable { mutableStateOf("") }
    var hora by rememberSaveable { mutableStateOf("") }
    var dias by rememberSaveable { mutableStateOf(1) }
    val hoy = LocalDate.now(ZoneId.of("America/Mexico_City"))
    Pantalla("Nuevo pedido", atras) {
        Tarjeta(null) {
            CampoNumero("Kilos", texto) { texto = it }
            ElegirDia(hoy, hoy.plusDays(dias.toLong()).toString()) {
                dias = ChronoUnit.DAYS.between(hoy, LocalDate.parse(it)).toInt()
            }
            CampoNumero("Hora (0 a 23, ejemplo 9)", hora) { hora = it }
            val gramos = aGramos(texto)
            val h = hora.toIntOrNull()?.takeIf { it in 0..23 }
            BotonGrande("Enviar pedido", activo = gramos != null && gramos > 0 && h != null) {
                vm.pedir(id, gramos!!, hoy.plusDays(dias.toLong()).toString(), "$h:00")
                texto = ""
                hora = ""
            }
        }
        val mios = vm.estado.pedidos.filter { it.tiendaId == id }
        if (mios.isEmpty()) {
            EstadoVacio(R.drawable.ic_pedidos, "Todavía no tienes pedidos.", "Los que envíes aparecerán aquí.", completo = false)
        } else {
            Text("Mis pedidos", style = MaterialTheme.typography.titleMedium)
            mios.forEach { TarjetaPedido(vm, it, "${Pedidos.dia(it.fecha)}, ${it.hora}") }
        }
    }
}

/** Un pedido con sus botones para cambiarlo o cancelarlo (RF-41). */
@Composable
private fun TarjetaPedido(vm: PrototipoViewModel, pedido: Pedido, titulo: String) {
    val hoy = LocalDate.now(ZoneId.of("America/Mexico_City"))
    var cambiando by rememberSaveable(pedido.id) { mutableStateOf(false) }
    var cancelando by rememberSaveable(pedido.id) { mutableStateOf(false) }
    Tarjeta(titulo) {
        Dato(if (pedido.cancelado) "Cancelado" else "Nuevo", kilos(pedido.gramos))
        if (cambiando && Pedidos.sePuedeCambiar(pedido, hoy.toString())) {
            var texto by rememberSaveable(pedido.id) { mutableStateOf("") }
            var hora by rememberSaveable(pedido.id) { mutableStateOf(pedido.hora.substringBefore(':')) }
            var dia by rememberSaveable(pedido.id) { mutableStateOf(pedido.fecha) }
            CampoNumero("Kilos (antes ${kilos(pedido.gramos)})", texto) { texto = it }
            ElegirDia(hoy, dia) { dia = it }
            CampoNumero("Hora (0 a 23)", hora) { hora = it }
            // Sin escribir kilos se quedan los de antes.
            val gramos = if (texto.isBlank()) pedido.gramos else aGramos(texto)
            val h = hora.toIntOrNull()?.takeIf { it in 0..23 }
            BotonGrande("Guardar cambio", activo = gramos != null && gramos > 0 && h != null) {
                vm.cambiarPedido(pedido.copy(gramos = gramos!!, fecha = dia, hora = "$h:00"))
                cambiando = false
            }
            BotonSecundario("Dejarlo como estaba") { cambiando = false }
        } else if (cancelando) {
            Text("¿Cancelar este pedido?")
            BotonGrande("Sí, cancelarlo") {
                vm.cambiarPedido(pedido.copy(cancelado = true))
                cancelando = false
            }
            BotonSecundario("No") { cancelando = false }
        } else {
            if (Pedidos.sePuedeCambiar(pedido, hoy.toString())) BotonSecundario("Cambiar") { cambiando = true }
            if (Pedidos.sePuedeCancelar(pedido, hoy.toString())) {
                BotonSalida("Cancelar pedido") { cancelando = true }
            }
        }
    }
}

/** Mañana o después (RF-40). */
@Composable
private fun ElegirDia(hoy: LocalDate, elegido: String, elegir: (String) -> Unit) {
    val formato = DateTimeFormatter.ofPattern("EEE d MMM", Locale("es", "MX"))
    Text("Día de entrega")
    // En varias filas: así ningún día queda cortado en la orilla.
    Opciones(
        (1..7).map { hoy.plusDays(it.toLong()).toString() },
        elegido,
        { dia ->
            val fecha = LocalDate.parse(dia)
            if (fecha == hoy.plusDays(1)) "Mañana" else fecha.format(formato)
        },
        elegir,
    )
}

/** Los pedidos de hoy en adelante, para el dueño, el encargado y el repartidor. */
@Composable
fun PedidosRecibidos(vm: PrototipoViewModel, atras: () -> Unit) {
    val e = vm.estado
    Pantalla("Pedidos", atras) {
        if (e.pedidos.isEmpty()) EstadoVacio(R.drawable.ic_pedidos, "No hay pedidos.", "Los pedidos de las tiendas aparecerán aquí.")
        e.pedidos.forEach {
            TarjetaPedido(vm, it, "${e.tienda(it.tiendaId).nombre} · ${Pedidos.dia(it.fecha)}, ${it.hora}")
        }
    }
}
