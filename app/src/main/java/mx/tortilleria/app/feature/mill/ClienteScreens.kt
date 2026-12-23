package mx.tortilleria.app.feature.mill

import mx.tortilleria.app.R
import mx.tortilleria.app.core.ui.EstadoVacio
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import mx.tortilleria.app.core.datos.MolinoViewModel
import mx.tortilleria.app.core.modelo.Confirmacion
import mx.tortilleria.app.core.ui.BotonGrande
import mx.tortilleria.app.core.ui.BotonSecundario
import mx.tortilleria.app.core.ui.CampoTexto
import mx.tortilleria.app.core.ui.Cifra
import mx.tortilleria.app.core.ui.Dato
import mx.tortilleria.app.core.ui.Pantalla
import mx.tortilleria.app.core.ui.Tarjeta
import mx.tortilleria.app.core.ui.pesos

@Composable
fun MiCuenta(vm: MolinoViewModel, id: Int, atras: () -> Unit) {
    val e = vm.estado
    val cliente = e.clientes.firstOrNull { it.id == id } ?: return
    val entregas = e.dejadas.filter { it.clienteId == id }.asReversed()
    val pagos = e.abonos.filter { it.clienteId == id }.asReversed()
    Pantalla(cliente.nombre, atras) {
        Cifra("Le debes al molino", pesos(e.saldo(cliente)), alerta = e.saldo(cliente) > 0)
        val hoy = entregas.filter { !it.anterior }
        Tarjeta("Hoy te dejaron") {
            val masa = hoy.sumOf { it.gramos }
            Cifra("Bultos de masa", if (masa == 0L) "0" else bultos(masa), principal = false)
            hoy.flatMap { it.harina }.groupBy { it.nombre }.forEach { (nombre, dejadas) ->
                Dato("Harina $nombre", "${dejadas.sumOf { it.bultos }} bultos")
            }
            val sinConfirmar = hoy.count { it.confirmacion == Confirmacion.PENDIENTE }
            if (sinConfirmar > 0) Text("Entregas sin confirmar: $sinConfirmar")
        }
        if (entregas.isEmpty() && pagos.isEmpty()) {
            EstadoVacio(R.drawable.ic_entregas, "Todavía no hay entregas ni pagos.", "Lo que te dejen aparecerá aquí.", completo = false)
        }

        entregas.forEach { dejada ->
            Tarjeta("Entrega de las ${dejada.hora}" + if (dejada.anterior) " (día anterior)" else "") {
                if (dejada.gramos > 0) Dato("Masa", bultos(dejada.gramos))
                dejada.harina.forEach { Dato("Harina ${it.nombre}", "${it.bultos} bultos") }
                Dato("Total", pesos(dejada.importe))
                Dato("Pago", dejada.pago.texto)
                if (dejada.confirmacion != Confirmacion.PENDIENTE) {
                    Dato("Tu respuesta", dejada.nota.ifEmpty { dejada.confirmacion.texto })
                    return@Tarjeta
                }
                var nota by rememberSaveable(key = "nota-${dejada.id}") { mutableStateOf("") }
                BotonGrande("✓ Llegó completo y a tiempo") { vm.confirmarEntrega(dejada.id, true, "") }
                BotonSecundario("Llegó tarde") { vm.confirmarEntrega(dejada.id, false, "Llegó tarde. $nota".trim()) }
                CampoTexto("¿Qué faltó o llegó mal?", nota) { nota = it }
                if (nota.isNotBlank()) {
                    BotonSecundario("Reportar problema") { vm.confirmarEntrega(dejada.id, false, nota.trim()) }
                }
            }
        }

        pagos.forEach { abono ->
            Tarjeta("Pago de las ${abono.hora}" + if (abono.anterior) " (día anterior)" else "") {
                Dato("Se lo llevó el repartidor", pesos(abono.centavos))
                Dato("Forma", abono.forma)
                if (abono.confirmacion != Confirmacion.PENDIENTE) {
                    Dato("Tu respuesta", abono.confirmacion.texto)
                    return@Tarjeta
                }
                BotonGrande("✓ Sí, es lo que mandé") { vm.confirmarAbono(abono.id, true) }
                BotonSecundario("No coincide") { vm.confirmarAbono(abono.id, false) }
            }
        }
    }
}
