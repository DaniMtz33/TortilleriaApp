package mx.tortilleria.app

import mx.tortilleria.app.feature.delivery.EntregaSinQr
import mx.tortilleria.app.core.seguridad.fichaQr
import mx.tortilleria.app.core.calculo.textoQr
import mx.tortilleria.app.core.datos.NombreNegocio
import mx.tortilleria.app.core.ui.ConHuella
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import mx.tortilleria.app.feature.store.PedidosRecibidos
import mx.tortilleria.app.core.datos.AccesoViewModel
import mx.tortilleria.app.core.datos.MolinoViewModel
import mx.tortilleria.app.core.datos.PrototipoViewModel
import mx.tortilleria.app.core.seguridad.Cuenta
import mx.tortilleria.app.core.seguridad.Negocio
import mx.tortilleria.app.core.seguridad.Rol
import mx.tortilleria.app.core.ui.TemaTortilleria
import mx.tortilleria.app.feature.auth.EntrarNegocio
import mx.tortilleria.app.feature.auth.Inicio
import mx.tortilleria.app.feature.auth.ListaQr
import mx.tortilleria.app.feature.auth.Personal
import mx.tortilleria.app.feature.auth.PonerPin
import mx.tortilleria.app.feature.auth.PuntoQr
import mx.tortilleria.app.feature.auth.UsarCodigo
import mx.tortilleria.app.feature.auth.VerQr
import mx.tortilleria.app.feature.branch.Carga
import mx.tortilleria.app.feature.branch.Gastos
import mx.tortilleria.app.feature.branch.Insumos
import mx.tortilleria.app.feature.branch.MenuEncargado
import mx.tortilleria.app.feature.delivery.AltaTienda
import mx.tortilleria.app.feature.delivery.CierreDeRuta
import mx.tortilleria.app.feature.delivery.EntregaYCobro
import mx.tortilleria.app.feature.delivery.EscanearTienda
import mx.tortilleria.app.feature.delivery.GastosDeRuta
import mx.tortilleria.app.feature.delivery.MenuRepartidor
import mx.tortilleria.app.feature.delivery.MiCarga
import mx.tortilleria.app.feature.mill.rutasMolino
import mx.tortilleria.app.feature.owner.Adeudos
import mx.tortilleria.app.feature.owner.Catalogo
import mx.tortilleria.app.feature.owner.DetalleCorte
import mx.tortilleria.app.feature.owner.EntregasPorTienda
import mx.tortilleria.app.feature.owner.GastosDelDueno
import mx.tortilleria.app.feature.owner.GastosDelMes
import mx.tortilleria.app.feature.owner.PagosPorVerificar
import mx.tortilleria.app.feature.owner.ResumenDueno
import mx.tortilleria.app.feature.owner.Solicitudes
import mx.tortilleria.app.feature.store.rutasTienda

open class MainActivity : ComponentActivity() {
    /** Las dos pantallas que cambian cuando el acceso lo valida un servidor. */
    @Composable
    open fun PantallaAcceso(
        acceso: AccesoViewModel,
        ir: (String) -> Unit,
        abrir: (Cuenta) -> Unit,
        entro: (Cuenta) -> Unit,
        borrarTodo: () -> Unit,
    ) {
        Inicio(acceso, ir, abrir, borrarTodo)
    }

    @Composable
    open fun PantallaPersonal(
        acceso: AccesoViewModel,
        negocio: Negocio,
        clientes: List<Pair<Int, String>>,
        atras: () -> Unit,
    ) {
        Personal(acceso, negocio, clientes, atras)
    }

    /** Sale de la cuenta desde la pantalla de la huella. */
    open fun cerrarSesionCompleta() {
        ViewModelProvider(this)[AccesoViewModel::class.java].cerrarSesion()
    }

    /** Sin servidor se queda en el teléfono. */
    open fun guardarNombreNegocio(negocio: Negocio, nombre: String) = NombreNegocio.guardar(this, negocio, nombre)

    override fun onResume() {
        super.onResume()
        ViewModelProvider(this)[PrototipoViewModel::class.java].revisarFecha()
        ViewModelProvider(this)[MolinoViewModel::class.java].revisarFecha()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Iconos claros sobre la barra de color.
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        setContent {
            TemaTortilleria {
                val acceso: AccesoViewModel = viewModel()
                ConHuella(acceso.sesion != null, ::cerrarSesionCompleta) { App(this) }
            }
        }
    }
}

/** La única pantalla a la que lleva cada cuenta; de ahí salen las demás de su rol. */
private fun pantallaDe(cuenta: Cuenta) = when (cuenta.negocio) {
    Negocio.TORTILLERIA -> when (cuenta.rol) {
        Rol.DUENO -> "dueno"
        Rol.ENCARGADO -> "encargado"
        Rol.REPARTIDOR -> "repartidor"
        Rol.CLIENTE -> "menuTienda/${cuenta.vinculoId}"
    }
    Negocio.MOLINO -> when (cuenta.rol) {
        Rol.DUENO -> "molino/dueno"
        Rol.ENCARGADO -> "molino/encargado"
        Rol.REPARTIDOR -> "molino/repartidor"
        Rol.CLIENTE -> "molino/cuenta/${cuenta.vinculoId}"
    }
}

@Composable
private fun App(actividad: MainActivity) {
    val acceso: AccesoViewModel = viewModel()
    val vm: PrototipoViewModel = viewModel()
    val molino: MolinoViewModel = viewModel()
    val nav = rememberNavController()
    val ir: (String) -> Unit = { nav.navigate(it) { launchSingleTop = true } }
    val atras: () -> Unit = { nav.popBackStack() }
    // Entrar deja la pantalla del rol encima del inicio.
    val entro: (Cuenta) -> Unit = { cuenta ->
        nav.popBackStack("inicio", inclusive = false)
        nav.navigate(pantallaDe(cuenta))
    }

    // Sin sesión no se puede estar dentro.
    val sesion = acceso.sesion
    LaunchedEffect(sesion == null) {
        val ruta = nav.currentBackStackEntry?.destination?.route
        val publica = ruta == null || ruta == "inicio" || ruta == "codigo" ||
            ruta.startsWith("entrar/") || ruta.startsWith("pin/")
        if (sesion == null && !publica) nav.popBackStack("inicio", inclusive = false)
    }

    fun negocioDe(texto: String?) = Negocio.valueOf(texto!!)

    fun puntosQr(negocio: Negocio): List<PuntoQr> =
        listOf(PuntoQr("Entrada y salida del local", "local")) + when (negocio) {
            Negocio.TORTILLERIA ->
                vm.estado.tiendas.filter { it.conQr }.map { PuntoQr(it.nombre, "tienda", it.id, it.telefono) }
            Negocio.MOLINO -> molino.estado.clientes.map { PuntoQr(it.nombre, "tortilleria", it.id, it.telefono) }
        }

    NavHost(nav, startDestination = "inicio") {
        composable("inicio") {
            actividad.PantallaAcceso(acceso, ir, { ir(pantallaDe(it)) }, entro) {
                vm.reiniciar()
                molino.reiniciar()
                acceso.borrarTodo()
            }
        }
        composable("entrar/{negocio}") {
            val negocio = negocioDe(it.arguments?.getString("negocio"))
            EntrarNegocio(acceso, negocio, { id -> ir("pin/$id") }, entro, atras)
        }
        composable("pin/{id}", listOf(navArgument("id") { type = NavType.IntType })) {
            PonerPin(acceso, it.arguments!!.getInt("id"), entro, atras)
        }
        composable("codigo") { UsarCodigo(acceso, entro, atras) }

        composable("personal/{negocio}") {
            val negocio = negocioDe(it.arguments?.getString("negocio"))
            if (acceso.sesion?.rol != Rol.DUENO || acceso.sesion?.negocio != negocio) return@composable
            val clientes = when (negocio) {
                Negocio.TORTILLERIA -> vm.estado.tiendas.map { t -> t.id to t.nombre }
                Negocio.MOLINO -> molino.estado.clientes.map { c -> c.id to c.nombre }
            }
            actividad.PantallaPersonal(acceso, negocio, clientes, atras)
        }
        composable("qr/{negocio}") {
            val negocio = negocioDe(it.arguments?.getString("negocio"))
            if (acceso.sesion?.rol != Rol.DUENO || acceso.sesion?.negocio != negocio) return@composable
            fun calcomaniasDe(p: PuntoQr) = when {
                negocio == Negocio.MOLINO -> if (p.tipo == "local") molino.calcomaniaLocal else molino.calcomanias
                else -> if (p.tipo == "local") vm.calcomaniaLocal else vm.calcomanias
            }
            ListaQr(
                negocio,
                puntosQr(negocio),
                textoDe = { p ->
                    val c = calcomaniasDe(p)
                    if (c.enServidor) c.fichas[p.id]?.let { ficha -> textoQr(negocio.name, p.tipo, p.id, ficha) }
                    else acceso.textoQr(negocio, p.tipo, p.id)
                },
                // Antes de que conteste el servidor no se crea ninguna, para no anular una ya impresa.
                preparar = { p ->
                    val c = calcomaniasDe(p)
                    if (c.alDia && c.fichas[p.id] == null) c.guardar?.invoke(p.id, fichaQr())
                },
                guardarNombre = { actividad.guardarNombreNegocio(negocio, it) },
                abrir = { p -> ir("verQr/${negocio.name}/${p.tipo}/${p.id}") },
                sinQr = if (negocio == Negocio.MOLINO) emptyList()
                else vm.estado.tiendas.filterNot { it.conQr }.map { it.id to it.nombre },
                darQr = { vm.ponerQr(it) },
                atras = atras,
            )
        }
        composable("verQr/{negocio}/{tipo}/{id}", listOf(navArgument("id") { type = NavType.IntType })) {
            val negocio = negocioDe(it.arguments?.getString("negocio"))
            if (acceso.sesion?.rol != Rol.DUENO || acceso.sesion?.negocio != negocio) return@composable
            val tipo = it.arguments!!.getString("tipo")
            val id = it.arguments!!.getInt("id")
            val punto = puntosQr(negocio).firstOrNull { p -> p.tipo == tipo && p.id == id } ?: return@composable
            val esLocal = punto.tipo == "local"
            val calcomanias = if (negocio == Negocio.MOLINO) {
                if (esLocal) molino.calcomaniaLocal else molino.calcomanias
            } else {
                if (esLocal) vm.calcomaniaLocal else vm.calcomanias
            }
            VerQr(
                acceso, negocio, punto, calcomanias,
                editar = { nombre, telefono ->
                    if (negocio == Negocio.MOLINO) molino.editarCliente(id, nombre, telefono)
                    else vm.editarTienda(id, nombre, telefono)
                },
                atras = atras,
            )
        }

        rutasMolino(molino, ir, atras) { nav.popBackStack(it, inclusive = false) }
        composable("encargado") { MenuEncargado(vm, ir, atras) }
        composable("insumos") { Insumos(vm, atras) }
        composable("carga") { Carga(vm, atras) }
        composable("gastos") { Gastos(vm, atras) }
        composable("repartidor") { MenuRepartidor(vm, ir, atras) }
        composable("miCarga") { MiCarga(vm, atras) }
        composable("escanear") { EscanearTienda(vm, { ir("entrega/$it") }, atras) }
        composable("sinQr") { EntregaSinQr(vm, { ir("entrega/$it") }, atras) }
        composable("entrega/{id}", listOf(navArgument("id") { type = NavType.IntType })) { entrada ->
            EntregaYCobro(
                vm,
                tiendaId = entrada.arguments!!.getInt("id"),
                terminar = { nav.popBackStack("repartidor", inclusive = false) },
                atras = atras,
            )
        }
        composable("altaTienda") { AltaTienda(vm, atras) }
        composable("cierreRuta") { CierreDeRuta(vm, atras) }
        composable("dueno") { ResumenDueno(vm, ir, atras) }
        composable("detalleCorte") { DetalleCorte(vm, atras) }
        composable("pagos") { PagosPorVerificar(vm, atras) }
        composable("adeudos") { Adeudos(vm, atras) }
        composable("gastosRuta") { GastosDeRuta(vm, atras) }
        composable("gastosDueno") { GastosDelDueno(vm, atras) }
        composable("gastosMes") { GastosDelMes(vm, atras) }
        composable("solicitudes") { Solicitudes(vm, atras) }
        composable("entregas") { EntregasPorTienda(vm, atras) }
        rutasTienda(vm, ir, atras)
        composable("catalogo") { Catalogo(vm, atras) }
        composable("pedidos") { PedidosRecibidos(vm, atras) }
    }

    // Con la sesión guardada se entra directo; el inicio queda atrás para poder cerrarla.
    var yaAbrio by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!yaAbrio) {
            yaAbrio = true
            acceso.sesion?.let { nav.navigate(pantallaDe(it)) }
        }
    }
}
