package mx.tortilleria.app.feature.delivery

import mx.tortilleria.app.core.ui.SinGastosHoy
import mx.tortilleria.app.core.ui.Nota
import mx.tortilleria.app.core.ui.AvisoSuave
import mx.tortilleria.app.core.ui.Tono
import mx.tortilleria.app.core.ui.Pastilla
import mx.tortilleria.app.core.ui.EntradaDeTurno
import mx.tortilleria.app.core.ui.Opciones
import mx.tortilleria.app.core.ui.EstadoVacio
import mx.tortilleria.app.core.ui.Seccion
import mx.tortilleria.app.core.qr.conQrDelLocal
import mx.tortilleria.app.core.seguridad.Negocio
import mx.tortilleria.app.core.qr.EscanearCliente
import mx.tortilleria.app.R
import mx.tortilleria.app.feature.branch.PedirCambio
import mx.tortilleria.app.core.ui.TurnoTerminado
import mx.tortilleria.app.core.ui.RenglonGasto
import mx.tortilleria.app.core.ui.FormularioGasto
import mx.tortilleria.app.core.modelo.QuienGasta
import mx.tortilleria.app.core.modelo.CategoriaGasto
import mx.tortilleria.app.core.ui.Cifra
import mx.tortilleria.app.core.ui.BotonMenu
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import mx.tortilleria.app.core.calculo.Calculos
import mx.tortilleria.app.core.datos.PrototipoViewModel
import mx.tortilleria.app.core.modelo.FormaPago
import mx.tortilleria.app.core.ui.Aviso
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

private enum class Pago(val texto: String) { PAGADO("Pagado"), DEBE("A deber"), PARCIAL("Parcial") }

@Composable
fun MenuRepartidor(vm: PrototipoViewModel, ir: (String) -> Unit, atras: () -> Unit) {
    val conQr = conQrDelLocal(Negocio.TORTILLERIA.name, vm.calcomaniaLocal)
    val e = vm.estado
    Pantalla("Repartidor", atras) {
        if (e.entradaRepartidor == null) {
            EntradaDeTurno("Primero escanea el QR del local.") { conQr { vm.entradaRepartidor() } }
        } else {
            Pastilla("Entrada ${e.entradaRepartidor}", Tono.BIEN)
            if (e.salidaRepartidor != null) {
                Dato("Salida", e.salidaRepartidor)
                TurnoTerminado { conQr { vm.continuarTurno(QuienGasta.REPARTIDOR) } }
                return@Pantalla
            }
            BotonMenu(R.drawable.ic_escanear, "Escanear salida") { conQr { vm.salidaRepartidor() } }
            if (!e.cargaConfirmada) AvisoSuave("Te falta confirmar carga en Mi carga.")
            Seccion("Tu ruta") {
                BotonMenu(R.drawable.ic_carga, "Mi carga") { ir("miCarga") }
                BotonMenu(R.drawable.ic_pedidos, "Pedidos (${e.pedidos.count { !it.cancelado }})") { ir("pedidos") }
                BotonMenu(R.drawable.ic_escanear, "Escanear tienda", activo = e.viajes.any { it.confirmado } && e.cierreRuta == null) { ir("escanear") }
                BotonMenu(R.drawable.ic_tienda, "Entrega sin QR", activo = e.viajes.any { it.confirmado } && e.cierreRuta == null) { ir("sinQr") }
                BotonMenu(R.drawable.ic_gastos, "Gastos") { ir("gastosRuta") }
                BotonMenu(R.drawable.ic_cierre_ruta, "Cierre de ruta", activo = e.cargaConfirmada) { ir("cierreRuta") }
            }
        }
    }
}

@Composable
fun MiCarga(vm: PrototipoViewModel, atras: () -> Unit) {
    val e = vm.estado
    Pantalla("Mi carga", atras) {
        if (e.viajes.isEmpty()) {
            EstadoVacio(R.drawable.ic_carga, "El encargado todavía no anota tu carga.", "Cuando la anote, la confirmas aquí.")
        } else {
            Cifra("Total de hoy", kilos(e.cargaG ?: 0))
            e.viajes.asReversed().forEach { viaje ->
                Tarjeta("${viaje.hora} · ${kilos(viaje.gramos)}") {
                    if (viaje.confirmado) Text("Confirmada.")
                    else BotonGrande("Sí, recibí ${kilos(viaje.gramos)}") { vm.confirmarViaje(viaje.id) }
                    if (e.corte == null && e.cierreRuta == null) PedirCambio(vm, viaje, porRepartidor = true)
                }
            }
        }
    }
}

@Composable
fun EscanearTienda(vm: PrototipoViewModel, elegir: (Int) -> Unit, atras: () -> Unit) {
    if (vm.calcomanias.enServidor) {
        EscanearCliente("Escanear tienda", Negocio.TORTILLERIA.name, "tienda", vm.calcomanias, elegir, atras)
        return
    }
    Pantalla("Escanear tienda", atras) {
        if (vm.estado.tiendas.isEmpty()) {
            EstadoVacio(R.drawable.ic_tienda, "Todavía no hay tiendas.", "El dueño las da de alta.")
        } else {
            Text("Simulado: toca la tienda como si escanearas su calcomanía.")
        }
        vm.estado.tiendas.forEach { tienda -> BotonMenu(R.drawable.ic_tienda, tienda.nombre) { elegir(tienda.id) } }
    }
}

/** Para cuando la calcomanía no está o la cámara no la lee. */
@Composable
fun EntregaSinQr(vm: PrototipoViewModel, elegir: (Int) -> Unit, atras: () -> Unit) {
    Pantalla("Entrega sin QR", atras) {
        if (vm.estado.tiendas.isEmpty()) {
            EstadoVacio(R.drawable.ic_tienda, "Todavía no hay tiendas.", "El dueño las da de alta.")
        } else {
            Text("Elige la tienda donde estás dejando la tortilla.")
            vm.estado.tiendas.forEach { tienda -> BotonMenu(R.drawable.ic_tienda, tienda.nombre) { elegir(tienda.id) } }
        }
    }
}

@Composable
fun EntregaYCobro(vm: PrototipoViewModel, tiendaId: Int, terminar: () -> Unit, atras: () -> Unit) {
    var kilosTexto by rememberSaveable { mutableStateOf("") }
    var devueltoTexto by rememberSaveable { mutableStateOf("") }
    var pago by rememberSaveable { mutableStateOf(Pago.PAGADO) }
    var forma by rememberSaveable { mutableStateOf(FormaPago.EFECTIVO) }
    var montoTexto by rememberSaveable { mutableStateOf("") }
    var comprobante by rememberSaveable { mutableStateOf(false) }

    val e = vm.estado
    val tienda = e.tienda(tiendaId)
    Pantalla(tienda.nombre, atras) {
        Dato("Saldo actual", pesos(e.saldo(tienda)))
        Dato("Precio", pesos(tienda.precioCentavos) + " por kg")
        CampoNumero("Kilos que entregas", kilosTexto) { kilosTexto = it }
        CampoNumero("Kilos que regresa la tienda (opcional)", devueltoTexto) { devueltoTexto = it }

        val gramos = aGramos(kilosTexto)
        val devuelto = if (devueltoTexto.isBlank()) 0L else aGramos(devueltoTexto)
        val importe = if (gramos != null && devuelto != null) {
            (Calculos.importe(gramos, tienda.precioCentavos) -
                Calculos.importe(devuelto, tienda.precioCentavos)).coerceAtLeast(0)
        } else {
            0L
        }
        Cifra("Total de esta entrega", pesos(importe))

        Opciones(Pago.entries, pago, { it.texto }) { pago = it }
        if (pago != Pago.DEBE) {
            Opciones(FormaPago.entries, forma, { it.texto }) { forma = it }
            if (forma != FormaPago.EFECTIVO) {
                BotonSecundario(if (comprobante) "Comprobante adjunto ✓ (quitar)" else "Adjuntar comprobante (simulado)") {
                    comprobante = !comprobante
                }
                Text("El saldo baja cuando el dueño confirme el pago.")
            }
        }
        if (pago == Pago.PARCIAL) CampoNumero("Cuánto paga ($)", montoTexto) { montoTexto = it }

        val pagado = when (pago) {
            Pago.PAGADO -> importe
            Pago.DEBE -> 0L
            Pago.PARCIAL -> aCentavos(montoTexto)
        }
        val listo = gramos != null && gramos > 0 && devuelto != null && pagado != null &&
            (pago != Pago.PARCIAL || pagado > 0)
        BotonGrande("Confirmar entrega", activo = listo, color = colorDeCobro) {
            vm.entregar(tiendaId, gramos!!, devuelto!!, pagado!!, forma, comprobante)
            terminar()
        }
    }
}

@Composable
fun AltaTienda(vm: PrototipoViewModel, atras: () -> Unit) {
    var nombre by rememberSaveable { mutableStateOf("") }
    var telefono by rememberSaveable { mutableStateOf("") }
    var precio by rememberSaveable { mutableStateOf("") }
    var conQr by rememberSaveable { mutableStateOf(true) }
    Pantalla("Alta de tienda", atras) {
        CampoTexto("Nombre de la tienda", nombre) { nombre = it }
        CampoNumero("Teléfono", telefono) { telefono = it }
        CampoNumero("Precio por kilo ($)", precio) { precio = it }
        Text("¿Generar código QR para esta tienda?")
        Opciones(listOf(true, false), conQr, { if (it) "Con QR" else "Sin QR" }) { conQr = it }
        Nota(
            if (conQr) "Su estampa queda en Códigos QR para imprimirla."
            else "Las entregas se anotan con \"Entrega sin QR\".",
        )
        val centavos = aCentavos(precio)
        BotonGrande("Guardar tienda", activo = nombre.isNotBlank() && centavos != null && centavos > 0) {
            vm.altaTienda(nombre.trim(), telefono.trim(), centavos!!, conQr)
            atras()
        }
    }
}

@Composable
fun GastosDeRuta(vm: PrototipoViewModel, atras: () -> Unit) {
    val e = vm.estado
    Pantalla("Gastos de ruta", atras) {
        Cifra("Gastaste hoy", pesos(e.gastosDeRuta))
        Text("Se descuenta de lo que cobraste en la ruta.")
        if (e.cierreRuta == null) {
            FormularioGasto(
                listOf(CategoriaGasto.GASOLINA, CategoriaGasto.MOTO, CategoriaGasto.BOLSAS, CategoriaGasto.OTRO),
            ) { categoria, centavos, nota -> vm.gastar(categoria, centavos, nota, QuienGasta.REPARTIDOR) }
        } else {
            Text("La ruta ya se cerró.")
        }
        val anotados = e.gastos.filter { !it.anterior && it.quien == QuienGasta.REPARTIDOR }.asReversed()
        if (anotados.isEmpty()) SinGastosHoy()
        anotados.forEach { RenglonGasto(it) }
    }
}

@Composable
fun CierreDeRuta(vm: PrototipoViewModel, atras: () -> Unit) {
    var devuelto by rememberSaveable { mutableStateOf("") }
    var merma by rememberSaveable { mutableStateOf("") }
    var efectivo by rememberSaveable { mutableStateOf("") }
    val e = vm.estado
    Pantalla("Cierre de ruta", atras) {
        Tarjeta("Hoy") {
            Dato("Cargado", kilos(e.cargaG ?: 0))
            Dato("Entregado", kilos(e.entregadoG))
            Dato("Efectivo cobrado", pesos(e.efectivoCobrado))
            Dato("Gastos de ruta", pesos(e.gastosDeRuta))
        }
        val otros = e.pagos.filter { it.forma != FormaPago.EFECTIVO && it.porRepartidor && !it.anterior }
        if (otros.isNotEmpty()) {
            Tarjeta("Transferencias y depósitos") {
                otros.forEach {
                    Dato(
                        "${e.tienda(it.tiendaId).nombre} · ${it.forma.texto}" +
                            if (it.conComprobante) "" else " · sin comprobante",
                        pesos(it.centavos),
                    )
                }
            }
        }
        val cierre = e.cierreRuta
        if (cierre != null) {
            val kg = Calculos.cuadreRuta(e.cargaG ?: 0, e.entregadoG, cierre.devueltoG, cierre.mermaG)
            val dinero = Calculos.cuadreEfectivo(e.efectivoCobrado, cierre.efectivoEntregado, e.gastosDeRuta)
            Dato("Regresaste", kilos(cierre.devueltoG))
            Dato("Merma de ruta", kilos(cierre.mermaG))
            Dato("Efectivo entregado", pesos(cierre.efectivoEntregado))
            if (kg == 0L) Text("Los kilos cuadran.") else Aviso(
                if (kg > 0) "Faltan ${kilos(kg)}" else "Sobran ${kilos(-kg)}",
            )
            if (dinero == 0L) Text("El efectivo cuadra.") else Aviso(
                if (dinero > 0) "Falta efectivo: ${pesos(dinero)}" else "Sobra efectivo: ${pesos(-dinero)}",
            )
        } else {
            CampoNumero("Kilos que regresas a la tortillería", devuelto) { devuelto = it }
            CampoNumero("Merma de ruta (kg)", merma) { merma = it }
            CampoNumero("Efectivo que entregas en caja ($)", efectivo) { efectivo = it }
            val gDevuelto = aGramos(devuelto)
            val gMerma = aGramos(merma)
            val cEfectivo = aCentavos(efectivo)
            BotonGrande("Cerrar ruta", activo = gDevuelto != null && gMerma != null && cEfectivo != null) {
                vm.cerrarRuta(gDevuelto!!, gMerma!!, cEfectivo!!)
            }
        }
    }
}
