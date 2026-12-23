package mx.tortilleria.app.feature.branch

import mx.tortilleria.app.core.ui.EstadoVacio
import mx.tortilleria.app.core.ui.SinGastosHoy
import mx.tortilleria.app.core.ui.Opciones
import mx.tortilleria.app.core.datos.Estado
import mx.tortilleria.app.core.ui.Nota
import mx.tortilleria.app.core.ui.CampoConBoton
import mx.tortilleria.app.core.ui.Divisor
import mx.tortilleria.app.core.ui.Tono
import mx.tortilleria.app.core.ui.Pastilla
import mx.tortilleria.app.core.ui.EntradaDeTurno
import mx.tortilleria.app.core.ui.Seccion
import mx.tortilleria.app.core.seguridad.Negocio
import mx.tortilleria.app.core.qr.conQrDelLocal
import mx.tortilleria.app.R
import mx.tortilleria.app.core.ui.TurnoTerminado
import mx.tortilleria.app.core.ui.RenglonGasto
import mx.tortilleria.app.core.ui.FormularioGasto
import mx.tortilleria.app.core.modelo.QuienGasta
import mx.tortilleria.app.core.modelo.CategoriaGasto
import mx.tortilleria.app.core.ui.Cifra
import mx.tortilleria.app.core.ui.BotonMenu
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import mx.tortilleria.app.core.calculo.Calculos
import mx.tortilleria.app.core.datos.PrototipoViewModel
import mx.tortilleria.app.core.modelo.EstadoSolicitud
import mx.tortilleria.app.core.modelo.Insumo
import mx.tortilleria.app.core.modelo.Viaje
import mx.tortilleria.app.core.ui.Aviso
import mx.tortilleria.app.core.ui.BotonGrande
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

@Composable
fun MenuEncargado(vm: PrototipoViewModel, ir: (String) -> Unit, atras: () -> Unit) {
    val conQr = conQrDelLocal(Negocio.TORTILLERIA.name, vm.calcomaniaLocal)
    val e = vm.estado
    Pantalla("Encargado", atras) {
        if (e.entradaEncargado == null) {
            EntradaDeTurno("Primero escanea el QR del local.") { conQr { vm.entradaEncargado() } }
        } else {
            Pastilla("Entrada ${e.entradaEncargado}", Tono.BIEN)
            if (e.salidaEncargado != null) {
                Dato("Salida", e.salidaEncargado)
                TurnoTerminado { conQr { vm.continuarTurno(QuienGasta.ENCARGADO) } }
                return@Pantalla
            }
            BotonMenu(R.drawable.ic_escanear, "Escanear salida") { conQr { vm.salidaEncargado() } }
            ProduccionYCorte(vm)
            Seccion("Operación") {
                BotonMenu(R.drawable.ic_maiz, "Insumos") { ir("insumos") }
                BotonMenu(R.drawable.ic_carga, "Carga a reparto") { ir("carga") }
                BotonMenu(R.drawable.ic_pedidos, "Pedidos (${e.pedidos.count { !it.cancelado }})") { ir("pedidos") }
                BotonMenu(R.drawable.ic_gastos, "Gastos y fondo") { ir("gastos") }
            }
        }
    }
}

/** Producción y corte juntos, en la pantalla principal (RF-08, RF-11 y RF-12). */
@Composable
private fun ProduccionYCorte(vm: PrototipoViewModel) {
    var inicial by rememberSaveable { mutableStateOf(kilos(vm.estado.sobranteAyerG).removeSuffix(" kg")) }
    var sobrante by rememberSaveable { mutableStateOf("") }
    var merma by rememberSaveable { mutableStateOf("") }
    var contado by rememberSaveable { mutableStateOf("") }
    val e = vm.estado
    Tarjeta("Producción y corte de hoy") {
        e.insumosEnUso.forEach { insumo ->
            val uso = insumo.uso
            if (uso == null) {
                Dato(insumo.nombre, "Falta contar")
            } else {
                Dato("${insumo.nombre}: usaste ${kilos(uso.consumoG)}", kilos(uso.tortillaG))
            }
        }
        Cifra("Total de tortilla", kilos(e.producidoG), principal = e.corte == null)

        val corte = e.corte
        if (corte != null) {
            Text("Corte guardado a las ${corte.hora}. Ya se envió al dueño (simulado).")
            Dato("Venta de mostrador", kilos(corte.mostradorG))
            Dato("Dinero esperado", pesos(corte.esperado))
            Dato("Dinero contado", pesos(corte.contado))
            Cifra("Diferencia", pesos(corte.diferencia), alerta = corte.diferencia < 0)
            Text("Mañana empiezas con:")
            e.insumosEnUso.forEach { Dato(it.nombre, kilos(it.diaSiguiente().existenciaInicialG)) }
            if (vm.nube == null) BotonSecundario("Empezar el día siguiente (prueba)") { vm.nuevoDia() }
            return@Tarjeta
        }

        val pendientes = vm.pendientesDeCorte()
        if (pendientes.isNotEmpty()) {
            Aviso("Para hacer el corte falta:")
            pendientes.forEach { Text("• $it") }
            return@Tarjeta
        }
        RutasPorRepartidor(e)
        Dato("Cargado a reparto", kilos(e.cargaG ?: 0))
        Dato("Regresó el repartidor", kilos(e.cierreRuta?.devueltoG ?: 0))
        Dato("Efectivo de reparto en caja", pesos(e.cierreRuta?.efectivoEntregado ?: 0))
        Dato("Gastos", pesos(e.gastosTotal))
        CampoNumero("Sobrante de ayer que se vende (kg)", inicial) { inicial = it }
        CampoNumero("Sobrante de hoy (kg)", sobrante) { sobrante = it }
        CampoNumero("Merma (kg)", merma) { merma = it }
        CampoNumero("Dinero contado en caja ($)", contado) { contado = it }
        val gInicial = aGramos(inicial)
        val gSobrante = aGramos(sobrante)
        val gMerma = aGramos(merma)
        val cContado = aCentavos(contado)
        val completo = gInicial != null && gSobrante != null && gMerma != null && cContado != null
        // Salidas mayores que entradas: hay un dato mal capturado.
        val vendidos = if (completo) {
            Calculos.mostradorGramos(
                gInicial!!, e.producidoG, e.cargaG ?: 0, e.cierreRuta?.devueltoG ?: 0, gSobrante!!, gMerma!!,
            )
        } else {
            null
        }
        if (vendidos != null) {
            if (vendidos < 0) Aviso("Los kilos no alcanzan. Revisa insumos, sobrante y merma.")
            else Dato("Kilos vendidos en mostrador", kilos(vendidos))
        }
        BotonGrande("Cerrar el corte", activo = vendidos != null && vendidos >= 0) {
            vm.hacerCorte(gInicial!!, gSobrante!!, gMerma!!, cContado!!)
        }
    }
}

@Composable
fun Insumos(vm: PrototipoViewModel, atras: () -> Unit) {
    val e = vm.estado
    Pantalla("Insumos", atras) {
        e.insumosEnUso.forEach { insumo ->
            var entrada by rememberSaveable(key = "entrada-${insumo.id}") { mutableStateOf("") }
            var conteo by rememberSaveable(key = "conteo-${insumo.id}") { mutableStateOf("") }
            Tarjeta(insumo.nombre) {
                Dato("Empezaste con", kilos(insumo.existenciaInicialG))
                Dato("Sumaste hoy", kilos(insumo.entradasG))
                Dato("Te sobró", insumo.existenciaFinalG?.let(::kilos) ?: "Falta")
                insumo.existenciaFinalG?.let { Dato("Mañana empiezas con", kilos(it)) }
                if (insumo.existenciaFinalG != null || e.corte == null) Divisor()
                if (insumo.existenciaFinalG != null) {
                    CambioDeSobrante(vm, insumo)
                } else if (e.corte == null) {
                    val gEntrada = aGramos(entrada)
                    CampoConBoton("Cuánto llegó (kg)", entrada, { entrada = it }, "Sumar", gEntrada != null && gEntrada > 0) {
                        vm.entradaInsumo(insumo.id, gEntrada!!)
                        entrada = ""
                    }
                    CampoNumero("Cuánto te sobró (kg)", conteo) { conteo = it }
                    val gConteo = aGramos(conteo)
                    val excede = gConteo != null && gConteo > insumo.existenciaInicialG + insumo.entradasG
                    if (excede) Aviso("Queda más de lo que había. Revisa las entradas.")
                    Nota("Revisa bien: solo se puede guardar una vez al día.")
                    BotonGrande("Guardar lo que sobró", activo = gConteo != null && !excede) {
                        vm.contarInsumo(insumo.id, gConteo!!)
                        conteo = ""
                    }
                }
            }
        }
    }
}

@Composable
private fun CambioDeSobrante(vm: PrototipoViewModel, insumo: Insumo) {
    var pidiendo by rememberSaveable(key = "pide-${insumo.id}") { mutableStateOf(false) }
    var nuevo by rememberSaveable(key = "nuevo-${insumo.id}") { mutableStateOf("") }
    var motivo by rememberSaveable(key = "motivo-${insumo.id}") { mutableStateOf("") }
    val ultima = vm.estado.solicitudes.lastOrNull { it.insumoId == insumo.id }
    Text("🔒 Guardado. Solo el dueño puede autorizar un cambio.")
    if (ultima != null) {
        Dato("Pediste cambiar a ${kilos(ultima.nuevoG)}", ultima.estado.texto)
    }
    if (ultima?.estado == EstadoSolicitud.PENDIENTE) return
    if (!pidiendo) {
        BotonSecundario("Pedir un cambio") { pidiendo = true }
        return
    }
    CampoNumero("Cantidad correcta (kg)", nuevo) { nuevo = it }
    CampoTexto("¿Por qué quieres cambiarlo?", motivo) { motivo = it }
    val gramos = aGramos(nuevo)
    val excede = gramos != null && gramos > insumo.existenciaInicialG + insumo.entradasG
    if (excede) Aviso("Queda más de lo que había.")
    BotonGrande(
        "Enviar al dueño",
        activo = gramos != null && !excede && gramos != insumo.existenciaFinalG && motivo.isNotBlank(),
    ) {
        vm.pedirCambio(insumo.id, gramos!!, motivo.trim())
        pidiendo = false
        nuevo = ""
        motivo = ""
    }
    BotonSecundario("Cancelar") { pidiendo = false }
}

@Composable
fun Carga(vm: PrototipoViewModel, atras: () -> Unit) {
    var texto by rememberSaveable { mutableStateOf("") }
    val e = vm.estado
    Pantalla("Carga a reparto", atras) {
        Cifra("Total que se llevó hoy", kilos(e.cargaG ?: 0))
        // Quien ya cerró su ruta no puede llevarse otra carga.
        val libres = e.repartidores.filter { r -> r.activo && e.cierres.none { it.repartidorId == r.id } }
        val abierta = if (e.repartidores.isEmpty()) e.cierreRuta == null else libres.isNotEmpty()
        var elegido by rememberSaveable { mutableStateOf("") }
        val quien = libres.singleOrNull() ?: libres.firstOrNull { it.id == elegido }
        if (e.corte == null && abierta) {
            Tarjeta(null) {
                if (libres.size > 1) {
                    Text("¿Quién se la lleva?")
                    Opciones(libres, quien, { it.nombre }) { elegido = it.id }
                } else if (quien != null) {
                    Dato("Se la lleva", quien.nombre)
                }
                CampoNumero("Llevaré (kg)", texto) { texto = it }
                val gramos = aGramos(texto)
                Nota("Se guarda con la hora. Para cambiarlo hay que pedir permiso al dueño.")
                val falta = libres.size > 1 && quien == null
                BotonGrande("Anotar carga", activo = gramos != null && gramos > 0 && !falta) {
                    vm.cargar(gramos!!, quien?.id.orEmpty())
                    texto = ""
                    elegido = ""
                }
            }
        } else {
            Text("La ruta o el corte ya se cerraron.")
        }
        if (e.viajes.isEmpty()) {
            EstadoVacio(R.drawable.ic_carga, "Todavía no hay cargas hoy.", "Las que anotes aparecerán aquí.", completo = false)
        }
        e.viajes.asReversed().forEach { ViajeAnotado(vm, it) }
    }
}

@Composable
private fun ViajeAnotado(vm: PrototipoViewModel, viaje: Viaje) {
    Tarjeta("${viaje.hora} · ${kilos(viaje.gramos)}") {
        val e = vm.estado
        val quien = if (viaje.repartidorId.isEmpty()) "El repartidor" else e.nombreRepartidor(viaje.repartidorId)
        Text(if (viaje.confirmado) "$quien confirmó." else "Falta que confirme ${quien.replaceFirst("El ", "el ")}.")
        PedirCambio(vm, viaje, porRepartidor = false)
    }
}

/** Pedirle al dueño que corrija una carga; lo usan el encargado y el repartidor. */
@Composable
fun PedirCambio(vm: PrototipoViewModel, viaje: Viaje, porRepartidor: Boolean) {
    var pidiendo by rememberSaveable(key = "pide-viaje-${viaje.id}") { mutableStateOf(false) }
    var nuevo by rememberSaveable(key = "nuevo-viaje-${viaje.id}") { mutableStateOf("") }
    var motivo by rememberSaveable(key = "motivo-viaje-${viaje.id}") { mutableStateOf("") }
    val ultima = vm.estado.solicitudes.lastOrNull { it.viajeId == viaje.id }
    if (ultima != null) {
        val quien = when {
            ultima.porRepartidor == porRepartidor -> "Pediste"
            ultima.porRepartidor -> "El repartidor pidió"
            else -> "El encargado pidió"
        }
        Dato("$quien cambiar a ${kilos(ultima.nuevoG)}", ultima.estado.texto)
    }
    if (ultima?.estado == EstadoSolicitud.PENDIENTE) return
    if (!pidiendo) {
        BotonSecundario("Pedir un cambio") { pidiendo = true }
        return
    }
    CampoNumero("Cantidad correcta (kg)", nuevo) { nuevo = it }
    CampoTexto("¿Por qué quieres cambiarlo?", motivo) { motivo = it }
    val gramos = aGramos(nuevo)
    BotonGrande("Enviar al dueño", activo = gramos != null && gramos != viaje.gramos && motivo.isNotBlank()) {
        vm.pedirCambioDeCarga(viaje.id, gramos!!, motivo.trim(), porRepartidor)
        pidiendo = false
        nuevo = ""
        motivo = ""
    }
    BotonSecundario("Cancelar") { pidiendo = false }
}

@Composable
fun Gastos(vm: PrototipoViewModel, atras: () -> Unit) {
    var fondo by rememberSaveable { mutableStateOf("") }
    val e = vm.estado
    Pantalla("Gastos y fondo", atras) {
        Tarjeta(null) {
            Dato("Fondo de caja", e.fondo?.let(::pesos) ?: "Falta")
            if (e.corte == null) {
                val cFondo = aCentavos(fondo)
                CampoConBoton("Fondo inicial ($)", fondo, { fondo = it }, "Guardar fondo", cFondo != null) {
                    vm.fijarFondo(cFondo!!)
                    fondo = ""
                }
            }
        }
        Cifra("Salió de la caja hoy", pesos(e.gastosTotal))
        if (e.corte == null) {
            FormularioGasto(CategoriaGasto.entries - listOf(CategoriaGasto.GASOLINA, CategoriaGasto.MOTO)) {
                    categoria, centavos, nota ->
                vm.gastar(categoria, centavos, nota, QuienGasta.ENCARGADO)
            }
        }
        val anotados = e.gastos.filter { !it.anterior && it.quien == QuienGasta.ENCARGADO }.asReversed()
        if (anotados.isEmpty()) SinGastosHoy()
        anotados.forEach { RenglonGasto(it) }
    }
}

/** Con más de un repartidor, las cuentas de cada quien por separado. */
@Composable
fun RutasPorRepartidor(e: Estado) {
    val ids = (e.viajes.map { it.repartidorId } + e.cierres.map { it.repartidorId }).distinct().filter { it.isNotEmpty() }
    if (ids.size < 2) return
    ids.forEach { id ->
        Tarjeta(e.nombreRepartidor(id)) {
            val cargado = e.viajes.filter { it.repartidorId == id }.sumOf { it.gramos }
            val entregado = e.entregas.filter { it.repartidorId == id }.sumOf { it.gramos }
            Dato("Cargado", kilos(cargado))
            Dato("Entregado", kilos(entregado))
            val cierre = e.cierres.firstOrNull { it.repartidorId == id }
            if (cierre == null) {
                Text("Todavía no cierra su ruta.")
            } else {
                Dato("Regresó", kilos(cierre.devueltoG))
                Dato("Efectivo entregado", pesos(cierre.efectivoEntregado))
                val kg = Calculos.cuadreRuta(cargado, entregado, cierre.devueltoG, cierre.mermaG)
                val dinero = Calculos.cuadreEfectivo(cierre.cobrado, cierre.efectivoEntregado, cierre.gastos)
                if (kg != 0L) Aviso(if (kg > 0) "Faltan ${kilos(kg)}" else "Sobran ${kilos(-kg)}")
                if (dinero != 0L) Aviso(
                    if (dinero > 0) "Falta efectivo: ${pesos(dinero)}" else "Sobra efectivo: ${pesos(-dinero)}",
                )
                if (kg == 0L && dinero == 0L) Text("Cuadra.")
            }
        }
    }
}
