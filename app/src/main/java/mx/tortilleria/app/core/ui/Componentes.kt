package mx.tortilleria.app.core.ui

import mx.tortilleria.app.core.seguridad.Rol
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.border
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.Surface
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.ui.res.painterResource
import mx.tortilleria.app.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale
import mx.tortilleria.app.core.modelo.Uso

fun kilos(gramos: Long): String =
    BigDecimal.valueOf(gramos, 3).stripTrailingZeros().toPlainString() + " kg"

fun pesos(centavos: Long): String {
    val signo = if (centavos < 0) "−" else ""
    return signo + "$" + String.format(Locale("es", "MX"), "%,.2f", BigDecimal.valueOf(centavos, 2).abs())
}

/** Convierte lo tecleado a un entero con [decimales] posiciones. Nulo si no es un número válido. */
private fun aEntero(texto: String, decimales: Int): Long? =
    texto.trim().replace(',', '.').toBigDecimalOrNull()
        ?.takeIf { it.signum() >= 0 && it < BigDecimal(10_000_000) }
        ?.movePointRight(decimales)
        ?.setScale(0, RoundingMode.HALF_UP)
        ?.toLong()

fun aGramos(texto: String) = aEntero(texto, 3)
fun aCentavos(texto: String) = aEntero(texto, 2)

private val Redondeado = RoundedCornerShape(16.dp)
val FormaDeCampo = RoundedCornerShape(14.dp)

/** El dibujo que representa a cada rol. */
@DrawableRes
fun dibujoDeRol(rol: Rol): Int = when (rol) {
    Rol.DUENO -> R.drawable.ic_dueno
    Rol.CLIENTE -> R.drawable.ic_tienda
    Rol.REPARTIDOR -> R.drawable.ic_carga
    else -> R.drawable.ic_persona
}

/** Color de los botones con los que se cobra. */
val colorDeCobro: Color @Composable get() = MaterialTheme.colorScheme.tertiary

@Composable
private fun bordeSutil() = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)

/** Los campos son blancos con borde delgado; el que se está llenando se marca en verde. */
@Composable
fun coloresDeCampo() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surface,
    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    focusedLabelColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
)

private fun trazo(nombre: String, relleno: Boolean, dibujar: PathBuilder.() -> Unit) =
    ImageVector.Builder(nombre, 24.dp, 24.dp, 24f, 24f, autoMirror = relleno).apply {
        path(
            fill = if (relleno) SolidColor(Color.Black) else null,
            stroke = if (relleno) null else SolidColor(Color.Black),
            strokeLineWidth = 1.6f,
            strokeLineCap = StrokeCap.Round,
            pathBuilder = dibujar,
        )
    }.build()

private val FlechaAtras = trazo("atras", relleno = true) {
    moveTo(20f, 11f); horizontalLineTo(7.83f); lineToRelative(5.59f, -5.59f); lineTo(12f, 4f)
    lineToRelative(-8f, 8f); lineToRelative(8f, 8f); lineToRelative(1.41f, -1.41f); lineTo(7.83f, 13f)
    horizontalLineTo(20f); close()
}

private val IconoQr = trazo("qr", relleno = false) {
    for ((x, y) in listOf(4f to 4f, 14f to 4f, 4f to 14f)) {
        moveTo(x, y); horizontalLineToRelative(6f); verticalLineToRelative(6f); horizontalLineToRelative(-6f); close()
    }
    moveTo(14f, 14f); horizontalLineToRelative(2.5f); verticalLineToRelative(2.5f)
    moveTo(20f, 14f); verticalLineToRelative(1f)
    moveTo(14f, 20f); horizontalLineToRelative(1f)
    moveTo(19f, 18f); verticalLineToRelative(2f); horizontalLineToRelative(1f)
}

private val IconoAlerta = trazo("alerta", relleno = false) {
    moveTo(12f, 4f); lineTo(21f, 19.5f); horizontalLineTo(3f); close()
    moveTo(12f, 10f); verticalLineToRelative(4f)
    moveTo(12f, 16.8f); verticalLineToRelative(0.2f)
}

private val IconoInfo = trazo("info", relleno = false) {
    moveTo(12f, 3f); curveTo(0f, 3f, 0f, 21f, 12f, 21f); curveTo(24f, 21f, 24f, 3f, 12f, 3f)
    moveTo(12f, 11f); verticalLineToRelative(5f)
    moveTo(12f, 7.8f); verticalLineToRelative(0.2f)
}

val IconoCompartir = trazo("compartir", relleno = false) {
    moveTo(12f, 15f); verticalLineTo(4f)
    moveTo(8f, 8f); lineTo(12f, 4f); lineTo(16f, 8f)
    moveTo(8f, 11f); horizontalLineTo(5f); verticalLineTo(20f); horizontalLineTo(19f); verticalLineTo(11f); horizontalLineTo(16f)
}

val IconoLlave = trazo("llave", relleno = false) {
    moveTo(12f, 8f); curveTo(12f, 2.5f, 4f, 2.5f, 4f, 8f); curveTo(4f, 13.5f, 12f, 13.5f, 12f, 8f)
    moveTo(10.8f, 11f); lineTo(20f, 20f)
    moveTo(16.5f, 16.5f); lineTo(19f, 14f)
    moveTo(18.5f, 18.5f); lineTo(21f, 16f)
}

val IconoVer = trazo("ver", relleno = false) {
    moveTo(2.5f, 12f); curveTo(7f, 4.5f, 17f, 4.5f, 21.5f, 12f); curveTo(17f, 19.5f, 7f, 19.5f, 2.5f, 12f); close()
    moveTo(12f, 9f); curveTo(8f, 9f, 8f, 15f, 12f, 15f); curveTo(16f, 15f, 16f, 9f, 12f, 9f)
}

val IconoOcultar = trazo("ocultar", relleno = false) {
    moveTo(2.5f, 12f); curveTo(7f, 4.5f, 17f, 4.5f, 21.5f, 12f); curveTo(17f, 19.5f, 7f, 19.5f, 2.5f, 12f); close()
    moveTo(12f, 9f); curveTo(8f, 9f, 8f, 15f, 12f, 15f); curveTo(16f, 15f, 16f, 9f, 12f, 9f)
    moveTo(4f, 4f); lineTo(20f, 20f)
}

val IconoHuella = trazo("huella", relleno = false) {
    moveTo(5f, 7.5f); curveTo(8f, 3f, 16f, 3f, 19f, 7.5f)
    moveTo(4f, 14f); curveTo(3f, 4.5f, 21f, 4.5f, 20f, 13f)
    moveTo(7f, 18f); curveTo(5f, 6f, 19f, 6f, 17f, 13.5f); curveTo(16.5f, 16f, 13.5f, 15.5f, 14f, 13f)
    moveTo(9.5f, 20.5f); curveTo(7.5f, 15f, 8f, 10.5f, 12f, 10.5f); curveTo(15f, 10.5f, 14f, 16f, 17.5f, 17.5f)
    moveTo(12f, 13.5f); curveTo(12f, 17f, 13.5f, 19.5f, 15.5f, 20.5f)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Pantalla(titulo: String, atras: (() -> Unit)? = null, contenido: @Composable ColumnScope.() -> Unit) {
    val colores = MaterialTheme.colorScheme
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(titulo, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    if (atras != null) {
                        IconButton(onClick = atras) { Icon(FlechaAtras, "Atrás", tint = colores.onPrimary) }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colores.primary,
                    titleContentColor = colores.onPrimary,
                ),
            )
        },
    ) { margen ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(margen).imePadding()) {
            // Lo que se ve sin deslizar, para quien quiera centrarse en la pantalla.
            CompositionLocalProvider(AltoVisible provides maxHeight - 32.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    content = contenido,
                )
            }
        }
    }
}

private val AltoVisible = compositionLocalOf { 0.dp }

/** Un dibujo dentro de un círculo suave, al centro de una pantalla sin nada más. */
@Composable
private fun Insignia(fondo: Color, contenido: @Composable () -> Unit) =
    Box(Modifier.size(148.dp).background(fondo, CircleShape), contentAlignment = Alignment.Center) { contenido() }

/** Antes de empezar el turno (RF-04): lo único que se puede hacer es escanear la entrada. */
@Composable
fun EntradaDeTurno(detalle: String, escanear: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().heightIn(min = AltoVisible.current),
        horizontalAlignment = Alignment.CenterHorizontally,
        // El saludo al centro y el botón abajo, al alcance del pulgar.
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Spacer(Modifier.height(1.dp))
        Column(
            Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Insignia(MaterialTheme.colorScheme.primaryContainer) {
                Image(painterResource(R.drawable.ic_escanear), null, Modifier.size(88.dp))
            }
            Text(
                "Registra tu entrada",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                detalle,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        Button(
            onClick = escanear,
            shape = FormaDeCampo,
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Icon(IconoQr, null, Modifier.padding(end = 10.dp).size(22.dp))
            Text("Escanear entrada", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Algo falta y aquí no se puede resolver: se explica al centro y se ofrece regresar. */
@Composable
fun AvisoCentrado(texto: String, regresar: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().heightIn(min = AltoVisible.current).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Insignia(Marca.maizSuave) { Icon(IconoAlerta, null, Modifier.size(72.dp), tint = Marca.ocreOscuro) }
        Text(texto, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        BotonSecundario("Regresar", onClick = regresar)
    }
}

/** Dentro de una [Seccion] las opciones son renglones; sueltas, son tarjetas. */
private val EnSeccion = compositionLocalOf { false }

/** Varias opciones del menú juntas, con su subtítulo y una línea entre cada una. */
@Composable
fun Seccion(titulo: String? = null, contenido: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        titulo?.let {
            Text(
                it,
                Modifier.padding(start = 4.dp, top = 4.dp),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Surface(shape = Redondeado, color = MaterialTheme.colorScheme.outlineVariant, border = bordeSutil(), shadowElevation = 1.dp) {
            // El hueco de 1 dp deja ver el fondo: es la línea divisora.
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                val renglones = this
                CompositionLocalProvider(EnSeccion provides true) { renglones.contenido() }
            }
        }
    }
}

/** Un contador al final del texto, como "Pedidos (3)", se enseña aparte en una pastilla. */
private val Contador = Regex("""^(.*) \((\d+)\)$""")

@Composable
fun BotonMenu(@DrawableRes dibujo: Int, texto: String, activo: Boolean = true, onClick: () -> Unit) {
    val enSeccion = EnSeccion.current
    val partes = Contador.find(texto)?.destructured
    val nombre = partes?.component1() ?: texto
    val cuantos = partes?.component2()
    val contenido: @Composable () -> Unit = {
        Row(
            Modifier
                .fillMaxWidth()
                .alpha(if (activo) 1f else 0.6f)
                .heightIn(min = if (enSeccion) 60.dp else 72.dp)
                .padding(horizontal = 12.dp, vertical = if (enSeccion) 8.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier
                    .size(if (enSeccion) 44.dp else 56.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Image(painterResource(dibujo), null, Modifier.size(if (enSeccion) 34.dp else 42.dp))
            }
            Text(nombre, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            cuantos?.let { Pastilla(it, if (it == "0") Tono.NEUTRO else Tono.ACTIVO) }
            Text("›", fontSize = 26.sp, color = MaterialTheme.colorScheme.secondary)
        }
    }
    if (enSeccion) {
        Surface(onClick = onClick, enabled = activo, color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
            contenido()
        }
    } else {
        Card(
            onClick = onClick,
            enabled = activo,
            shape = Redondeado,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.surface,
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp, disabledElevation = 0.dp),
            border = bordeSutil(),
            modifier = Modifier.fillMaxWidth(),
        ) { contenido() }
    }
}

enum class Tono { NEUTRO, BIEN, ATENCION, MAL, ACTIVO }

/** Una etiqueta redondeada con color suave para un estado o un contador. */
@Composable
fun Pastilla(texto: String, tono: Tono) {
    val colores = MaterialTheme.colorScheme
    val (fondo, letra) = when (tono) {
        Tono.NEUTRO -> colores.surfaceVariant to colores.onSurfaceVariant
        Tono.BIEN -> colores.primaryContainer to colores.primary
        Tono.ATENCION -> Marca.maizSuave to Marca.ocreOscuro
        Tono.ACTIVO -> colores.tertiary to colores.onTertiary
        Tono.MAL -> colores.errorContainer to colores.onErrorContainer
    }
    Text(
        texto,
        Modifier
            .background(fondo, RoundedCornerShape(50))
            .border(1.dp, if (tono == Tono.ATENCION) bordeDeMaiz() else Color.Transparent, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 3.dp),
        color = letra,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
fun Portada(titulo: String, detalle: String) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Logo()
        Text(titulo, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(detalle, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** El emblema de Tlaxcalli, el mismo del icono. */
@Composable
private fun Logo() = Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, shadowElevation = 4.dp) {
    Image(painterResource(R.drawable.emblema), "Tlaxcalli", Modifier.padding(6.dp).size(160.dp))
}

@Composable
private fun bordeDeMaiz() = MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)

/**
 * Un número destacado. Solo uno por pantalla es [principal] (amarillo maíz);
 * los demás van en el tono suave.
 */
@Composable
fun Cifra(nombre: String, valor: String, alerta: Boolean = false, principal: Boolean = true) {
    val colores = MaterialTheme.colorScheme
    val letra = if (alerta) colores.onErrorContainer else colores.onSecondaryContainer
    Surface(
        shape = Redondeado,
        color = when {
            alerta -> colores.errorContainer
            principal -> colores.secondaryContainer
            else -> Marca.maizSuave
        },
        border = if (alerta || principal) null else BorderStroke(1.dp, bordeDeMaiz()),
        shadowElevation = if (principal) 2.dp else 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(nombre, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium, color = letra)
            Text(valor, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = letra, textAlign = TextAlign.Center)
        }
    }
}

/** Algo que conviene saber antes de tocar un botón, sin alarmar. */
@Composable
fun Nota(texto: String) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(IconoInfo, null, Modifier.size(18.dp), tint = color)
        Text(texto, style = MaterialTheme.typography.bodyMedium, color = color)
    }
}

/** Algo que falta hacer; no es un error, así que va en ámbar. */
@Composable
fun AvisoSuave(texto: String) {
    val letra = Marca.ocreOscuro
    Row(
        Modifier
            .fillMaxWidth()
            .background(Marca.maizSuave, Redondeado)
            .border(1.dp, letra.copy(alpha = 0.2f), Redondeado)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(IconoInfo, null, Modifier.size(22.dp), tint = letra)
        Text(texto, color = letra, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun BotonGrande(
    texto: String,
    activo: Boolean = true,
    color: Color? = null,
    icono: ImageVector? = null,
    onClick: () -> Unit,
) {
    val colores = MaterialTheme.colorScheme
    val sobreColor = if ((color?.luminance() ?: 0f) > 0.4f) colores.onTertiary else colores.onPrimary
    Button(
        onClick = onClick,
        enabled = activo,
        colors = ButtonDefaults.buttonColors(
            containerColor = color ?: colores.primary,
            contentColor = if (color == null) colores.onPrimary else sobreColor,
            // Apagado sigue legible: fondo arena y letra gris.
            disabledContainerColor = colores.outlineVariant,
            disabledContentColor = colores.onSurfaceVariant,
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
        shape = Redondeado,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
    ) {
        icono?.let { Icon(it, null, Modifier.padding(end = 10.dp).size(22.dp)) }
        Text(texto, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

@Composable
fun BotonSecundario(
    texto: String,
    @DrawableRes dibujo: Int? = null,
    icono: ImageVector? = null,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        shape = Redondeado,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        dibujo?.let { Image(painterResource(it), null, Modifier.padding(end = 10.dp).size(24.dp)) }
        icono?.let { Icon(it, null, Modifier.padding(end = 10.dp).size(22.dp), tint = MaterialTheme.colorScheme.secondary) }
        Text(texto, textAlign = TextAlign.Center)
    }
}

/** Para salir, borrar o dar de baja: discreto, para que no se toque sin querer. */
@Composable
fun BotonSalida(texto: String, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        TextButton(onClick = onClick) {
            Text(texto, color = Marca.terracota, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        }
    }
}

/** Una acción secundaria de poco peso, que no ocupa todo el ancho. */
@Composable
fun BotonCompacto(texto: String, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        TextButton(onClick = onClick) {
            Text(texto, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
        }
    }
}

/** Los chips marcados van en verde suave, con letra verde. */
@Composable
fun coloresDeChip() = FilterChipDefaults.filterChipColors(
    containerColor = MaterialTheme.colorScheme.surface,
    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
    selectedLabelColor = MaterialTheme.colorScheme.primary,
)

/** Elegir una entre pocas opciones. Tocar la que ya está marcada no hace nada. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> Opciones(opciones: List<T>, elegida: T?, texto: (T) -> String, elegir: (T) -> Unit) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        opciones.forEach { opcion ->
            val marcada = opcion == elegida
            FilterChip(
                selected = marcada,
                onClick = { if (!marcada) elegir(opcion) },
                label = { Text(if (marcada) "✓ ${texto(opcion)}" else texto(opcion), Modifier.padding(vertical = 8.dp)) },
                shape = RoundedCornerShape(12.dp),
                colors = coloresDeChip(),
                border = BorderStroke(
                    if (marcada) 1.5.dp else 1.dp,
                    if (marcada) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                ),
            )
        }
    }
}

/** Un campo con su botón al lado, para guardar un solo dato sin alargar la pantalla. */
@Composable
fun CampoConBoton(
    etiqueta: String,
    valor: String,
    onCambio: (String) -> Unit,
    boton: String,
    activo: Boolean,
    onClick: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f)) { CampoNumero(etiqueta, valor, onCambio) }
        Button(
            onClick = onClick,
            enabled = activo,
            shape = FormaDeCampo,
            colors = ButtonDefaults.buttonColors(
                disabledContainerColor = MaterialTheme.colorScheme.outlineVariant,
                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
            modifier = Modifier.padding(top = 6.dp).heightIn(min = 54.dp),
        ) {
            Text(boton, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Para una lista sin nada. [completo] la centra en la pantalla. */
@Composable
fun EstadoVacio(@DrawableRes dibujo: Int, titulo: String, detalle: String, completo: Boolean = true) {
    val alto = if (completo) (LocalConfiguration.current.screenHeightDp - 200).coerceAtLeast(240) else 0
    Column(
        Modifier.fillMaxWidth().heightIn(min = alto.dp).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
    ) {
        Box(
            Modifier.size(120.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Image(painterResource(dibujo), null, Modifier.size(76.dp).alpha(0.7f))
        }
        Text(titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(detalle, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Línea muy tenue entre renglones de una tarjeta. */
@Composable
fun Divisor() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

@Composable
fun CampoNumero(etiqueta: String, valor: String, onCambio: (String) -> Unit) {
    OutlinedTextField(
        value = valor,
        onValueChange = onCambio,
        label = { Text(etiqueta) },
        singleLine = true,
        shape = FormaDeCampo,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        colors = coloresDeCampo(),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
fun CampoTexto(etiqueta: String, valor: String, onCambio: (String) -> Unit) {
    OutlinedTextField(
        value = valor,
        onValueChange = onCambio,
        label = { Text(etiqueta) },
        singleLine = true,
        shape = FormaDeCampo,
        colors = coloresDeCampo(),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
fun Dato(nombre: String, valor: String, @DrawableRes dibujo: Int? = null) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        dibujo?.let { Image(painterResource(it), null, Modifier.padding(end = 8.dp).size(24.dp)) }
        Text(nombre, Modifier.weight(1f).padding(end = 8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        val tono = tonoDe(valor)
        if (tono == null) Text(valor, fontWeight = FontWeight.Bold) else Pastilla(valor, tono)
    }
}

/** Los valores que son un estado se enseñan como pastilla. */
private fun tonoDe(valor: String): Tono? = when {
    valor.startsWith("Sin entrada") || valor.startsWith("Falta contar") -> Tono.ATENCION
    valor in setOf("Sin corte", "Falta", "Ruta abierta", "Sin confirmar", "Por verificar", "Esperando al dueño", "Pendiente", "Sin comprobante") ->
        Tono.ATENCION
    valor in setOf("Confirmada", "Confirmado", "Aprobada", "Autorizada") -> Tono.BIEN
    valor in setOf("Con diferencia", "Rechazado", "Rechazada", "No aceptada") -> Tono.MAL
    else -> null
}

@Composable
fun Tarjeta(titulo: String?, contenido: @Composable ColumnScope.() -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        shape = Redondeado,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = bordeSutil(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            titulo?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            contenido()
        }
    }
}

/** Lo que se ve después de marcar la salida: todo queda bloqueado. */
@Composable
fun TurnoTerminado(continuar: () -> Unit) {
    Aviso("Tu turno terminó. Ya no se puede capturar.")
    Text("Si marcaste la salida por error, puedes continuar. Se le avisará al dueño.")
    BotonSecundario("Fue un error, continuar", onClick = continuar)
}

/** Cuánto se ocupó de cada insumo; nulo si todavía no se cuenta. */
@Composable
fun InsumosOcupados(usos: List<Pair<String, Uso?>>) {
    Tarjeta("Insumos ocupados") {
        usos.forEach { (nombre, uso) ->
            Dato(nombre, uso?.let { kilos(it.consumoG) } ?: "Falta contar")
            if (uso != null) Text("Salieron ${kilos(uso.tortillaG)} de tortilla", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun Aviso(texto: String) {
    val letra = MaterialTheme.colorScheme.onErrorContainer
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.errorContainer, Redondeado)
            .border(1.dp, letra.copy(alpha = 0.18f), Redondeado)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(IconoAlerta, "Aviso", Modifier.size(24.dp), tint = letra)
        Text(texto, color = letra, fontWeight = FontWeight.SemiBold)
    }
}
