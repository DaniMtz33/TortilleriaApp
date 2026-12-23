package mx.tortilleria.app.feature.mill

import mx.tortilleria.app.core.ui.EstadoVacio
import mx.tortilleria.app.core.ui.SinGastosHoy
import mx.tortilleria.app.core.ui.CampoConBoton
import mx.tortilleria.app.core.ui.Nota
import mx.tortilleria.app.core.ui.Tono
import mx.tortilleria.app.core.ui.Pastilla
import mx.tortilleria.app.core.ui.EntradaDeTurno
import mx.tortilleria.app.core.ui.Divisor
import mx.tortilleria.app.core.ui.Opciones
import mx.tortilleria.app.core.ui.Seccion
import mx.tortilleria.app.core.qr.conQrDelLocal
import mx.tortilleria.app.core.seguridad.Negocio
import mx.tortilleria.app.core.qr.EscanearCliente
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import mx.tortilleria.app.R
import mx.tortilleria.app.core.calculo.Calculos
import mx.tortilleria.app.core.datos.BULTO_G
import mx.tortilleria.app.core.datos.MolinoViewModel
import mx.tortilleria.app.core.datos.PagoMasa
import mx.tortilleria.app.core.modelo.CategoriaGasto
import mx.tortilleria.app.core.modelo.Confirmacion
import mx.tortilleria.app.core.modelo.QuienGasta
import mx.tortilleria.app.core.ui.Aviso
import mx.tortilleria.app.core.ui.BotonGrande
import mx.tortilleria.app.core.ui.colorDeCobro
import mx.tortilleria.app.core.ui.BotonMenu
import mx.tortilleria.app.core.ui.BotonSecundario
import mx.tortilleria.app.core.ui.CampoNumero
import mx.tortilleria.app.core.ui.CampoTexto
import mx.tortilleria.app.core.ui.Cifra
import mx.tortilleria.app.core.ui.Dato
import mx.tortilleria.app.core.ui.FormularioGasto
import mx.tortilleria.app.core.ui.Pantalla
import mx.tortilleria.app.core.ui.RenglonGasto
import mx.tortilleria.app.core.ui.Tarjeta
import mx.tortilleria.app.core.ui.TurnoTerminado
import mx.tortilleria.app.core.ui.aCentavos
import mx.tortilleria.app.core.ui.aGramos
import mx.tortilleria.app.core.ui.kilos
import mx.tortilleria.app.core.ui.pesos
import mx.tortilleria.app.feature.owner.ResumenDelMes

/** Lo tecleado en bultos (admite medios) a gramos. Nulo si no es un número. */
private fun bultosAGramos(texto: String): Long? = aGramos(texto)?.let { it * (BULTO_G / 1000) }

internal fun bultos(gramos: Long): String {
    val numero = kilos(gramos / (BULTO_G / 1000)).removeSuffix(" kg")
    return "$numero ${if (numero == "1") "bulto" else "bultos"} (${kilos(gramos)})"
}

fun NavGraphBuilder.rutasMolino(
    vm: MolinoViewModel,
    ir: (String) -> Unit,
    atras: () -> Unit,
    volverA: (String) -> Unit,
) {
    composable("molino/encargado") { Encargado(vm, ir, atras) }
    composable("molino/maiz") { Maiz(vm, atras) }
    composable("molino/harina") { Harina(vm, atras) }
    composable("molino/gastos") {
        val categorias = CategoriaGasto.entries - listOf(CategoriaGasto.GASOLINA, CategoriaGasto.MOTO)
        Gastos(vm, QuienGasta.ENCARGADO, categorias, atras)
    }
    composable("molino/repartidor") { Repartidor(vm, ir, atras) }
    composable("molino/carga") { Carga(vm, atras) }
    composable("molino/tortillerias") { EscanearTortilleria(vm, { ir("molino/dejar/$it") }, atras) }
    composable("molino/dejar/{id}", listOf(navArgument("id") { type = NavType.IntType })) {
        DejarMasa(vm, it.arguments!!.getInt("id"), { volverA("molino/repartidor") }, atras)
    }
    composable("molino/gastosRuta") {
        val categorias = listOf(CategoriaGasto.GASOLINA, CategoriaGasto.MOTO, CategoriaGasto.BOLSAS, CategoriaGasto.OTRO)
        Gastos(vm, QuienGasta.REPARTIDOR, categorias, atras)
    }
    composable("molino/cierre") { Cierre(vm, atras) }
    composable("molino/dueno") { Dueno(vm, ir, atras) }
    composable("molino/gastosDueno") { Gastos(vm, QuienGasta.DUENO, CategoriaGasto.entries, atras) }
    composable("molino/gastosMes") { ResumenDelMes(vm.estado.gastos, atras) }
    composable("molino/alta") { Alta(vm, { ir("molino/cliente/$it") }, atras) }
    composable("molino/cliente/{id}", listOf(navArgument("id") { type = NavType.IntType })) {
        Cliente(vm, it.arguments!!.getInt("id"), atras)
    }
    composable("molino/precio") { PrecioYRendimiento(vm, atras) }
    composable("molino/cuenta/{id}", listOf(navArgument("id") { type = NavType.IntType })) {
        MiCuenta(vm, it.arguments!!.getInt("id"), atras)
    }
}

@Composable
private fun Encargado(vm: MolinoViewModel, ir: (String) -> Unit, atras: () -> Unit) {
    val conQr = conQrDelLocal(Negocio.MOLINO.name, vm.calcomaniaLocal)
    val e = vm.estado
    Pantalla("Encargado del molino", atras) {
        if (e.entradaEncargado == null) {
            EntradaDeTurno("Primero escanea el QR del molino.") { conQr { vm.escanearEntrada(QuienGasta.ENCARGADO) } }
            return@Pantalla
        }
        Pastilla("Entrada ${e.entradaEncargado}", Tono.BIEN)
        if (e.salidaEncargado != null) {
            Dato("Salida", e.salidaEncargado)
            TurnoTerminado { conQr { vm.continuarTurno(QuienGasta.ENCARGADO) } }
            return@Pantalla
        }
        BotonMenu(R.drawable.ic_escanear, "Escanear salida") { conQr { vm.escanearSalida(QuienGasta.ENCARGADO) } }
        e.cargas.filter { !it.confirmada }.forEach { carga ->
            Tarjeta("¿Se lleva esto el repartidor? (${carga.hora})") {
                Dato("Masa", bultos(carga.gramos))
                Dato("Harina", e.nombrar(carga.harina))
                BotonGrande("✓ Sí, se lleva eso") { vm.confirmarCarga(carga.id) }
                BotonSecundario("No coincide") { vm.rechazarCarga(carga.id) }
            }
        }
        ProduccionYCorte(vm)
        Seccion("Insumos y gastos") {
            BotonMenu(R.drawable.ic_maiz, "Maíz") { ir("molino/maiz") }
            BotonMenu(R.drawable.ic_harina, "Harina") { ir("molino/harina") }
            BotonMenu(R.drawable.ic_gastos, "Gastos") { ir("molino/gastos") }
        }
    }
}

@Composable
private fun ProduccionYCorte(vm: MolinoViewModel) {
    var fondo by rememberSaveable { mutableStateOf("0") }
    var contado by rememberSaveable { mutableStateOf("") }
    val e = vm.estado
    Tarjeta("Producción y corte de hoy") {
        val consumo = e.maiz.consumoG
        if (consumo == null) Dato("Maíz", "Falta contar")
        else Dato("Maíz que usaste", bultos(consumo))
        Cifra("Masa producida", kilos(e.masaG), principal = e.corte == null)
        e.cargas.forEach { Dato("Salida de las ${it.hora}", bultos(it.gramos)) }
        Dato("Salió a reparto", bultos(e.cargadaG))
        Dato("Dejada en tortillerías", bultos(e.dejadaG))
        Dato("Harina a reparto", e.nombrar(e.harinaDejada))
        Dato(
            "Harina de mostrador",
            if (e.harinaPorContar.isNotEmpty()) "Falta contar" else pesos(e.ventaMostradorHarina),
        )

        val corte = e.corte
        if (corte != null) {
            Text("Corte guardado a las ${corte.hora}. Ya lo ve el dueño (simulado).")
            Dato("Dinero esperado", pesos(corte.esperado))
            Dato("Dinero contado", pesos(corte.contado))
            Cifra("Diferencia", pesos(corte.diferencia), alerta = corte.diferencia < 0)
            if (vm.nube == null) BotonSecundario("Empezar el día siguiente (prueba)") { vm.nuevoDia() }
            return@Tarjeta
        }
        val cierre = e.cierre
        if (consumo == null || cierre == null || e.harinaPorContar.isNotEmpty()) {
            Aviso("Para hacer el corte falta:")
            if (consumo == null) Text("• Contar el maíz que sobró (en Maíz)")
            if (cierre == null) Text("• Que el repartidor cierre su ruta")
            if (e.harinaPorContar.isNotEmpty()) Text("• Contar la harina que sobró (en Harina)")
            return@Tarjeta
        }
        Dato("Regresó el repartidor", bultos(cierre.devueltoG))
        Dato("Efectivo de reparto", pesos(cierre.efectivoEntregado))
        Dato("Gastos de la caja", pesos(e.gastosDeCaja))
        CampoNumero("Dinero con el que abriste ($)", fondo) { fondo = it }
        CampoNumero("Dinero contado en caja ($)", contado) { contado = it }
        val cFondo = aCentavos(fondo)
        val cContado = aCentavos(contado)
        BotonGrande("Cerrar el corte", activo = cFondo != null && cContado != null) {
            vm.hacerCorte(cFondo!!, cContado!!)
        }
    }
}

@Composable
private fun Maiz(vm: MolinoViewModel, atras: () -> Unit) {
    var llego by rememberSaveable { mutableStateOf("") }
    var sobro by rememberSaveable { mutableStateOf("") }
    val maiz = vm.estado.maiz
    Pantalla("Maíz", atras) {
        Tarjeta("Bulto de maíz") {
            Dato("Empezaste con", bultos(maiz.existenciaInicialG))
            Dato("Sumaste hoy", bultos(maiz.entradasG))
            Dato("Te sobró", maiz.existenciaFinalG?.let { bultos(it) } ?: "Falta")
            if (maiz.existenciaFinalG != null) return@Tarjeta
            val gLlego = bultosAGramos(llego)
            CampoConBoton("Cuántos bultos llegaron", llego, { llego = it }, "Sumar", true) {
                if (gLlego != null && gLlego > 0) {
                    vm.sumarMaiz(gLlego)
                    llego = ""
                }
            }
            CampoNumero("Cuántos bultos te sobraron", sobro) { sobro = it }
            val gSobro = bultosAGramos(sobro)
            val hay = maiz.existenciaInicialG + maiz.entradasG
            if (gSobro != null && gSobro > hay) Aviso("No puede sobrar más de lo que había.")
            Nota("Revisa bien: solo se puede guardar una vez al día.")
            BotonGrande("Guardar lo que sobró", activo = gSobro != null && gSobro <= hay) {
                vm.contarMaiz(gSobro!!)
            }
        }
    }
}

/** Igual que el maíz: cuánto llegó y cuánto sobró, de la harina que se marque. */
@Composable
private fun Harina(vm: MolinoViewModel, atras: () -> Unit) {
    var elegida by rememberSaveable { mutableStateOf<String?>(null) }
    var llego by rememberSaveable { mutableStateOf("") }
    var sobro by rememberSaveable { mutableStateOf("") }
    val e = vm.estado
    Pantalla("Harina", atras) {
        Text("Marca la harina.")
        SelectorHarina(
            e.harinas, elegida,
            detalle = { tipo -> e.harinaContada[tipo.id]?.let { "✓ sobraron $it" } ?: "hay ${tipo.enBodega}" },
        ) {
            elegida = it
            llego = ""
            sobro = ""
        }
        e.harinas.firstOrNull { it.id == elegida }?.let { tipo ->
            val contado = e.harinaContada[tipo.id]
            val llegoHoy = e.harinaLlegada[tipo.id] ?: 0
            Tarjeta(tipo.nombre) {
                Dato("Precio del bulto (lo pone el dueño)", pesos(tipo.ventaCentavos))
                Dato("Llegó hoy", "$llegoHoy bultos")
                Dato("Salió a reparto", "${e.harinaCargada[tipo.id] ?: 0} bultos")
                val cuantos = llego.trim().toLongOrNull()?.takeIf { it in 1..100_000 }
                CampoConBoton("Cuántos bultos llegaron", llego, { llego = it }, "Sumar", true) {
                    if (cuantos != null) {
                        vm.sumarHarina(mapOf(tipo.id to cuantos))
                        llego = ""
                    }
                }
                if (contado != null) {
                    Cifra("Te sobró", "$contado bultos", principal = e.harinaMostrador.isEmpty())
                    Text("Ya lo guardaste hoy. El sobrante solo se guarda una vez al día.")
                    return@Tarjeta
                }
                if (!e.cargasConfirmadas) {
                    Aviso("Primero confirma la salida del repartidor.")
                    return@Tarjeta
                }
                CampoNumero("Cuántos bultos te sobraron", sobro) { sobro = it }
                val restante = sobro.trim().toLongOrNull()?.takeIf { it >= 0 }
                if (restante != null && restante > tipo.enBodega) Aviso("No puede sobrar más de lo que había.")
                Nota("Revisa bien: solo se puede guardar una vez al día.")
                BotonGrande("Guardar lo que sobró", activo = restante != null && restante <= tipo.enBodega) {
                    vm.contarHarina(tipo.id, restante!!)
                    sobro = ""
                }
            }
        }
        if (e.harinaMostrador.isNotEmpty()) {
            Tarjeta("Lo que se te cobra") {
                e.harinaMostrador.forEach {
                    Dato("${it.bultos} de ${it.nombre} a ${pesos(it.precio)}", pesos(it.bultos * it.precio))
                }
                Cifra("Total de harina", pesos(e.ventaMostradorHarina))
            }
        }
        val falta = e.harinaPorContar
        if (falta.isNotEmpty()) Text("Falta contar: ${falta.joinToString { it.nombre }}.")
    }
}

@Composable
private fun Gastos(vm: MolinoViewModel, quien: QuienGasta, categorias: List<CategoriaGasto>, atras: () -> Unit) {
    Pantalla("Gastos", atras) {
        FormularioGasto(categorias) { categoria, centavos, detalle -> vm.gastar(categoria, centavos, detalle, quien) }
        val anotados = vm.estado.gastos.filter { !it.anterior && it.quien == quien }.asReversed()
        if (anotados.isEmpty()) SinGastosHoy()
        anotados.forEach { RenglonGasto(it) }
    }
}

@Composable
private fun Repartidor(vm: MolinoViewModel, ir: (String) -> Unit, atras: () -> Unit) {
    val conQr = conQrDelLocal(Negocio.MOLINO.name, vm.calcomaniaLocal)
    val e = vm.estado
    Pantalla("Repartidor de masa", atras) {
        if (e.entradaRepartidor == null) {
            EntradaDeTurno("Primero escanea el QR del molino.") { conQr { vm.escanearEntrada(QuienGasta.REPARTIDOR) } }
            return@Pantalla
        }
        Pastilla("Entrada ${e.entradaRepartidor}", Tono.BIEN)
        if (e.salidaRepartidor != null) {
            Dato("Salida", e.salidaRepartidor)
            TurnoTerminado { conQr { vm.continuarTurno(QuienGasta.REPARTIDOR) } }
            return@Pantalla
        }
        BotonMenu(R.drawable.ic_escanear, "Escanear salida") { conQr { vm.escanearSalida(QuienGasta.REPARTIDOR) } }
        Dato("Llevas cargado", bultos(e.cargadaG))
        Dato("Has dejado", bultos(e.dejadaG))
        Dato("Harina que llevas", e.nombrar(e.harinaQueLleva))
        val abierta = e.cierre == null
        val lista = e.cargas.isNotEmpty() && e.cargasConfirmadas
        if (!e.cargasConfirmadas) Aviso("Falta que el encargado confirme tu carga.")
        Seccion("Tu ruta") {
            BotonMenu(R.drawable.ic_carga, "Escanear carga", activo = abierta) { ir("molino/carga") }
            BotonMenu(R.drawable.ic_tortilleria, "Escanear tortillería", activo = abierta && lista) {
                ir("molino/tortillerias")
            }
            BotonMenu(R.drawable.ic_gastos, "Gastos", activo = abierta) { ir("molino/gastosRuta") }
            BotonMenu(R.drawable.ic_cierre_ruta, "Cierre de ruta", activo = lista) { ir("molino/cierre") }
        }
    }
}

@Composable
private fun Carga(vm: MolinoViewModel, atras: () -> Unit) {
    var cuantos by rememberSaveable { mutableStateOf("") }
    val harina = rememberCuentas()
    val e = vm.estado
    Pantalla("Salida con carga", atras) {
        Text("QR del molino escaneado (simulado). ¿Qué llevas?")
        CampoNumero("Bultos de masa", cuantos) { cuantos = it }
        Text("Harina (si llevas): márcala y escribe los bultos.")
        CamposHarina(e.harinas, harina) { "${it.enBodega} en bodega" }
        val gramos = if (cuantos.isBlank()) 0 else bultosAGramos(cuantos)
        val leidas = cantidades(harina)
        val alcanza = leidas != null && e.harinas.all { (leidas[it.id] ?: 0) <= it.enBodega }
        if (leidas != null && !alcanza) Aviso("No hay tantos bultos en bodega.")
        val listo = gramos != null && alcanza && (gramos > 0 || leidas!!.isNotEmpty())
        BotonGrande("Registrar salida", activo = listo) {
            vm.cargar(gramos!!, leidas!!)
            atras()
        }
        if (e.cargas.isEmpty()) {
            EstadoVacio(R.drawable.ic_carga, "Todavía no hay salidas hoy.", "Las que registres aparecerán aquí.", completo = false)
        }
        e.cargas.asReversed().forEach {
            Dato("Salida de las ${it.hora}", "${bultos(it.gramos)} · harina: ${e.nombrar(it.harina)}")
        }
    }
}

@Composable
private fun EscanearTortilleria(vm: MolinoViewModel, elegir: (Int) -> Unit, atras: () -> Unit) {
    if (vm.calcomanias.enServidor) {
        EscanearCliente("Escanear tortillería", Negocio.MOLINO.name, "tortilleria", vm.calcomanias, elegir, atras)
        return
    }
    Pantalla("Escanear tortillería", atras) {
        if (vm.estado.clientes.isEmpty()) {
            EstadoVacio(R.drawable.ic_tortilleria, "Todavía no hay tortillerías.", "El dueño las da de alta.")
        } else {
            Text("En la app real se escanea el QR. Aquí, toca la tortillería.")
        }
        vm.estado.clientes.forEach { cliente -> BotonMenu(R.drawable.ic_tortilleria, cliente.nombre) { elegir(cliente.id) } }
    }
}

@Composable
private fun DejarMasa(vm: MolinoViewModel, id: Int, terminar: () -> Unit, atras: () -> Unit) {
    var cuantos by rememberSaveable { mutableStateOf("") }
    val harina = rememberCuentas()
    var pago by rememberSaveable { mutableStateOf(PagoMasa.EFECTIVO) }
    var abono by rememberSaveable { mutableStateOf("") }
    val e = vm.estado
    val cliente = e.clientes.firstOrNull { it.id == id } ?: return
    Pantalla(cliente.nombre, atras) {
        Dato("Debe", pesos(e.saldo(cliente)))
        Dato("Su precio por bulto de masa", pesos(cliente.precioBultoCentavos))
        CampoNumero("¿Cuántos bultos de masa dejas?", cuantos) { cuantos = it }
        val lleva = e.harinaQueLleva
        Text("¿Qué harina dejas? Márcala y escribe los bultos.")
        CamposHarina(e.harinas, harina) { "llevas ${lleva[it.id] ?: 0} · ${pesos(cliente.precioDe(it))}" }
        val gramos = if (cuantos.isBlank()) 0 else bultosAGramos(cuantos)
        val leidas = cantidades(harina)
        val hayAlgo = gramos != null && leidas != null && (gramos > 0 || leidas.isNotEmpty())
        if (hayAlgo) {
            val total = Calculos.importeBultos(gramos!!, cliente.precioBultoCentavos) +
                e.harinas.sumOf { (leidas!![it.id] ?: 0) * cliente.precioDe(it) }
            Cifra("Total", pesos(total))
        }
        Opciones(PagoMasa.entries, pago, { it.texto }) { pago = it }
        val alcanza = hayAlgo && gramos!! <= e.cargadaG - e.dejadaG &&
            leidas!!.all { it.value <= (lleva[it.key] ?: 0) }
        if (hayAlgo && !alcanza) Aviso("Es más de lo que llevas. Registra la salida con carga.")
        BotonGrande("✓ Guardar entrega", activo = alcanza, color = colorDeCobro) {
            vm.dejar(id, gramos!!, leidas!!, pago)
            terminar()
        }
        Tarjeta("¿Te mandan un pago de lo que deben?") {
            CampoNumero("Importe del pago ($)", abono) { abono = it }
            val centavos = aCentavos(abono)?.takeIf { it > 0 }
            if (centavos != null) {
                BotonSecundario("Lo recibí en efectivo") {
                    vm.abonar(id, centavos, false)
                    abono = ""
                }
                BotonSecundario("Hicieron transferencia") {
                    vm.abonar(id, centavos, true)
                    abono = ""
                }
            }
            e.abonos.filter { it.clienteId == id && !it.anterior }.forEach {
                Dato("${it.hora} · ${it.forma}", pesos(it.centavos))
            }
        }
    }
}

@Composable
private fun Cierre(vm: MolinoViewModel, atras: () -> Unit) {
    var regresa by rememberSaveable { mutableStateOf("") }
    val regresaHarina = rememberCuentas()
    var efectivo by rememberSaveable { mutableStateOf("") }
    val e = vm.estado
    Pantalla("Cierre de ruta", atras) {
        Dato("Cargado", bultos(e.cargadaG))
        Dato("Dejado", bultos(e.dejadaG))
        Dato("Harina cargada", e.nombrar(e.harinaCargada))
        Dato("Harina dejada", e.nombrar(e.harinaDejada))
        Dato("Cobrado en efectivo", pesos(e.cobradoEfectivo))
        Dato("Gastos de ruta", pesos(e.gastosDeRuta))
        val cierre = e.cierre
        if (cierre != null) {
            Dato("Regresó", bultos(cierre.devueltoG))
            Dato("Entregaste", pesos(cierre.efectivoEntregado))
            val masa = e.masaSinExplicar ?: 0
            val dinero = e.efectivoSinExplicar ?: 0
            val deHarina = e.harinaSinExplicar
            if (masa == 0L && dinero == 0L && deHarina.isEmpty()) Text("Todo cuadra.")
            if (deHarina.isNotEmpty()) Aviso("No cuadra la harina: ${e.nombrar(deHarina)}. Se avisa al dueño.")
            if (masa != 0L) Aviso("No cuadra la masa: ${kilos(masa)}. Se avisa al dueño.")
            if (dinero != 0L) Aviso("No cuadra el efectivo: ${pesos(dinero)}. Se avisa al dueño.")
            return@Pantalla
        }
        CampoNumero("Bultos que regresan", regresa) { regresa = it }
        val sobra = e.harinaQueLleva
        Text("Harina que regresa: márcala y escribe los bultos.")
        CamposHarina(e.harinas, regresaHarina) { "llevas ${sobra[it.id] ?: 0}" }
        CampoNumero("Efectivo que entregas ($)", efectivo) { efectivo = it }
        val deHarina = cantidades(regresaHarina)
        val gramos = bultosAGramos(regresa)
        val centavos = aCentavos(efectivo)
        BotonGrande("Cerrar ruta", activo = gramos != null && centavos != null && deHarina != null) {
            vm.cerrarRuta(gramos!!, deHarina!!, centavos!!)
        }
    }
}

@Composable
private fun Dueno(vm: MolinoViewModel, ir: (String) -> Unit, atras: () -> Unit) {
    val e = vm.estado
    Pantalla("Resumen del molino", atras) {
        e.avisosDeTurno.forEach { Aviso(it) }
        fun nombreDe(id: Int) = e.clientes.firstOrNull { it.id == id }?.nombre ?: "Tortillería"
        e.dejadas.filter { it.confirmacion == Confirmacion.CON_DIFERENCIA }.forEach {
            Aviso("${nombreDe(it.clienteId)} reporta: ${it.nota}")
        }
        e.abonos.filter { it.confirmacion == Confirmacion.CON_DIFERENCIA }.forEach {
            Aviso("${nombreDe(it.clienteId)}: el pago de ${pesos(it.centavos)} no coincide.")
        }
        e.masaSinExplicar?.takeIf { it != 0L }?.let { Aviso("No cuadra la masa de reparto: ${kilos(it)}.") }
        e.efectivoSinExplicar?.takeIf { it != 0L }?.let { Aviso("No cuadra el efectivo de ruta: ${pesos(it)}.") }
        if (e.harinaSinExplicar.isNotEmpty()) Aviso("No cuadra la harina de reparto: ${e.nombrar(e.harinaSinExplicar)}.")
        e.corte?.diferencia?.takeIf { it < 0 }?.let { Aviso("Falta dinero en caja: ${pesos(it)}.") }
        Tarjeta("Hoy") {
            Dato("Masa producida", if (e.maiz.consumoG == null) "Falta contar el maíz" else kilos(e.masaG))
            Divisor()
            Dato("Salió a reparto", bultos(e.cargadaG))
            Divisor()
            Dato("Dejada en tortillerías", bultos(e.dejadaG))
            Divisor()
            Dato("Regresó", e.cierre?.let { bultos(it.devueltoG) } ?: "Ruta abierta")
            Dato("Cobrado en efectivo", pesos(e.cobradoEfectivo))
            Dato("Diferencia de caja", e.corte?.let { pesos(it.diferencia) } ?: "Sin corte")
        }
        Tarjeta("Ventas y compras de hoy") {
            Dato("Venta de masa", pesos(e.ventaMasa))
            Dato("Harina a tortillerías", pesos(e.ventaHarina))
            Dato("Harina de mostrador", pesos(e.ventaMostradorHarina))
            e.harinaMostrador.forEach { Text("${it.bultos} de ${it.nombre}") }
            Dato("Ganancia de la harina", pesos(e.gananciaHarina))
            val compras = e.gastos.filter {
                !it.anterior && (it.categoria == CategoriaGasto.MAIZ || it.categoria == CategoriaGasto.HARINA)
            }
            Dato("Compra de insumos", pesos(compras.sumOf { it.centavos }))
            e.harinas.forEach { Dato("Bodega · ${it.nombre}", "${it.enBodega} bultos") }
        }
        Tarjeta("Personal") {
            Dato("Encargado", "${e.entradaEncargado ?: "Sin entrada"} a ${e.salidaEncargado ?: "—"}")
            Dato("Repartidor", "${e.entradaRepartidor ?: "Sin entrada"} a ${e.salidaRepartidor ?: "—"}")
        }
        Tarjeta("Salidas y entregas de hoy") {
            val hoy = e.dejadas.filter { !it.anterior }
            if (e.cargas.isEmpty() && hoy.isEmpty()) Text("Todavía no hay movimientos.")
            e.cargas.forEach {
                Dato("${it.hora} · Salió del molino", "${bultos(it.gramos)} · harina: ${e.nombrar(it.harina)}")
            }
            hoy.forEach { dejada ->
                val cliente = e.clientes.firstOrNull { it.id == dejada.clienteId } ?: return@forEach
                Dato("${dejada.hora} · ${cliente.nombre}", bultos(dejada.gramos))
                dejada.harina.forEach { Text("${it.bultos} de ${it.nombre} a ${pesos(it.precio)}") }
                Text("${pesos(dejada.importe)} · ${dejada.pago.texto}")
                Text("Tortillería: ${dejada.confirmacion.texto}")
            }
        }
        val pagos = e.abonos.filter { !it.anterior }
        if (pagos.isNotEmpty()) {
            Tarjeta("Pagos que mandaron las tortillerías") {
                pagos.forEach {
                    Dato("${it.hora} · ${nombreDe(it.clienteId)}", pesos(it.centavos))
                    Text("${it.forma} · Tortillería: ${it.confirmacion.texto}")
                }
            }
        }
        val transferencias = e.dejadas.filter { it.pago == PagoMasa.TRANSFERENCIA && !it.verificada }
            .map { Triple(it.id, it.clienteId, it.importe) } +
            e.abonos.filter { it.transferencia && !it.verificada }.map { Triple(it.id, it.clienteId, it.centavos) }
        if (transferencias.isNotEmpty()) {
            Tarjeta("Transferencias por verificar") {
                transferencias.forEach { (idPago, idCliente, centavos) ->
                    Dato(nombreDe(idCliente), pesos(centavos))
                    BotonSecundario("Ya llegó") { vm.verificarTransferencia(idPago) }
                }
            }
        }
        Tarjeta("Adeudos") {
            e.clientes.forEach { Dato(it.nombre, pesos(e.saldo(it))) }
        }
        Seccion("Operación y caja") {
            BotonMenu(R.drawable.ic_gastos, "Registrar gasto") { ir("molino/gastosDueno") }
            BotonMenu(R.drawable.ic_gastos_mes, "Gastos del mes") { ir("molino/gastosMes") }
        }
        Seccion("Configuración") {
            BotonMenu(R.drawable.ic_tortilleria, "Tortillerías y sus precios") { ir("molino/alta") }
            BotonMenu(R.drawable.ic_precios, "Maíz, harina y rendimiento") { ir("molino/precio") }
            BotonMenu(R.drawable.ic_qr, "Códigos QR") { ir("qr/MOLINO") }
            BotonMenu(R.drawable.ic_personal, "Personal y accesos") { ir("personal/MOLINO") }
        }
    }
}

@Composable
private fun Alta(vm: MolinoViewModel, abrir: (Int) -> Unit, atras: () -> Unit) {
    var nombre by rememberSaveable { mutableStateOf("") }
    var telefono by rememberSaveable { mutableStateOf("") }
    var precio by rememberSaveable { mutableStateOf("") }
    Pantalla("Tortillerías", atras) {
        if (vm.estado.clientes.isEmpty()) {
            EstadoVacio(R.drawable.ic_tortilleria, "Todavía no hay tortillerías.", "Da de alta la primera aquí abajo.", completo = false)
        } else {
            Text("Toca una tortillería para cambiar sus precios.")
        }
        vm.estado.clientes.forEach { cliente -> BotonMenu(R.drawable.ic_tortilleria, cliente.nombre) { abrir(cliente.id) } }
        Tarjeta("Dar de alta") {
            CampoTexto("Nombre", nombre) { nombre = it }
            CampoNumero("Teléfono (10 dígitos)", telefono) { telefono = it }
            CampoNumero("Precio por bulto de masa ($)", precio) { precio = it }
            val centavos = aCentavos(precio)
            val listo = nombre.isNotBlank() && telefono.length == 10 && centavos != null && centavos > 0
            BotonGrande("Guardar y poner precios de harina", activo = listo) {
                val id = vm.altaCliente(nombre.trim(), telefono, centavos!!)
                nombre = ""
                telefono = ""
                precio = ""
                abrir(id)
            }
        }
    }
}

@Composable
private fun Cliente(vm: MolinoViewModel, id: Int, atras: () -> Unit) {
    var masa by rememberSaveable { mutableStateOf("") }
    var harina by rememberSaveable { mutableStateOf("") }
    var elegida by rememberSaveable { mutableStateOf<String?>(null) }
    val e = vm.estado
    val cliente = e.clientes.firstOrNull { it.id == id } ?: return
    Pantalla(cliente.nombre, atras) {
        Tarjeta("Masa") {
            Dato("Precio por bulto", pesos(cliente.precioBultoCentavos))
            CampoNumero("Precio nuevo de la masa ($)", masa) { masa = it }
            val centavos = aCentavos(masa)
            BotonGrande("Guardar precio de masa", activo = centavos != null && centavos > 0) {
                vm.cambiarPrecioCliente(id, centavos!!)
                masa = ""
            }
        }
        Text("Harina: marca una para ponerle su precio.")
        SelectorHarina(e.harinas, elegida, detalle = { pesos(cliente.precioDe(it)) }) {
            elegida = it
            harina = ""
        }
        e.harinas.firstOrNull { it.id == elegida }?.let { tipo ->
            CampoNumero("Precio de ${tipo.nombre} ($)", harina) { harina = it }
            val centavos = aCentavos(harina)
            BotonGrande("Guardar precio de harina", activo = centavos != null && centavos > 0) {
                vm.cambiarPrecioHarina(id, tipo.id, centavos!!)
                harina = ""
            }
        }
    }
}

@Composable
private fun PrecioYRendimiento(vm: MolinoViewModel, atras: () -> Unit) {
    var maiz by rememberSaveable { mutableStateOf("") }
    var masa by rememberSaveable { mutableStateOf("") }
    var compra by rememberSaveable { mutableStateOf("") }
    var venta by rememberSaveable { mutableStateOf("") }
    var elegida by rememberSaveable { mutableStateOf<String?>(null) }
    var otra by rememberSaveable { mutableStateOf("") }
    var otraCompra by rememberSaveable { mutableStateOf("") }
    var otraVenta by rememberSaveable { mutableStateOf("") }
    val e = vm.estado
    Pantalla("Maíz, harina y rendimiento", atras) {
        Tarjeta("Maíz") {
            Dato("Te cuesta el bulto de 50 kg", pesos(e.precioMaizCentavos))
            CampoNumero("Precio nuevo del maíz ($)", maiz) { maiz = it }
            val centavos = aCentavos(maiz)
            BotonGrande("Guardar precio del maíz", activo = centavos != null && centavos > 0) {
                vm.cambiarPrecioMaiz(centavos!!)
                maiz = ""
            }
        }
        Tarjeta("Rendimiento del molino") {
            Dato("1 bulto de maíz (50 kg) da", kilos(Calculos.produccion(BULTO_G, e.maiz.rendimiento)) + " de masa")
            Text("Lo normal: 85 a 97.5 kg de masa")
            CampoNumero("Kilos de masa por bulto", masa) { masa = it }
            val gramos = aGramos(masa)
            BotonGrande("Guardar rendimiento", activo = gramos != null && gramos in 1_000..200_000) {
                vm.cambiarRendimiento(gramos!!)
                masa = ""
            }
        }
        Text("Harinas: marca una para cambiar sus precios generales.")
        SelectorHarina(e.harinas, elegida, detalle = { pesos(it.ventaCentavos) }) {
            elegida = it
            compra = ""
            venta = ""
        }
        e.harinas.firstOrNull { it.id == elegida }?.let { tipo ->
            Tarjeta(tipo.nombre) {
                Dato("La compras en", pesos(tipo.compraCentavos))
                Dato("La vendes en", pesos(tipo.ventaCentavos))
                CampoNumero("Precio de compra del bulto ($)", compra) { compra = it }
                CampoNumero("Precio de venta del bulto ($)", venta) { venta = it }
                val cCompra = if (compra.isBlank()) tipo.compraCentavos else aCentavos(compra)
                val cVenta = if (venta.isBlank()) tipo.ventaCentavos else aCentavos(venta)
                val listo = (compra.isNotBlank() || venta.isNotBlank()) &&
                    cCompra != null && cCompra > 0 && cVenta != null && cVenta > 0
                BotonGrande("Guardar precios de harina", activo = listo) {
                    vm.cambiarPreciosHarina(tipo.id, cCompra!!, cVenta!!)
                    compra = ""
                    venta = ""
                }
            }
        }
        Tarjeta("Agregar otra harina") {
            CampoTexto("Nombre de la harina", otra) { otra = it }
            CampoNumero("En cuánto la compras ($)", otraCompra) { otraCompra = it }
            CampoNumero("En cuánto la vendes ($)", otraVenta) { otraVenta = it }
            val cCompra = aCentavos(otraCompra)
            val cVenta = aCentavos(otraVenta)
            val listo = otra.isNotBlank() && cCompra != null && cCompra > 0 && cVenta != null && cVenta > 0
            BotonGrande("Agregar harina", activo = listo) {
                vm.agregarHarina(otra.trim(), cCompra!!, cVenta!!)
                otra = ""
                otraCompra = ""
                otraVenta = ""
            }
        }
    }
}
