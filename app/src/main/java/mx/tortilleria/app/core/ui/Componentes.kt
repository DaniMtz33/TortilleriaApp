package mx.tortilleria.app.core.ui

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

/** Color de los botones con los que se cobra. */
val colorDeCobro: Color @Composable get() = MaterialTheme.colorScheme.tertiary

@Composable
private fun bordeSutil() = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)

/** El campo donde se está escribiendo se marca en amarillo maíz. */
@Composable
private fun coloresDeCampo() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.tertiary,
    focusedLabelColor = MaterialTheme.colorScheme.onSurface,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
)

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
                        TextButton(onClick = atras) { Text("‹ Atrás", color = colores.onPrimary, fontSize = 16.sp) }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colores.primary,
                    titleContentColor = colores.onPrimary,
                ),
            )
        },
    ) { margen ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(margen)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = contenido,
        )
    }
}

/** Opción de menú: dibujo grande y texto, fácil de reconocer y de tocar. */
@Composable
fun BotonMenu(dibujo: String, texto: String, activo: Boolean = true, onClick: () -> Unit) =
    OpcionDeMenu(texto, activo, onClick) { Circulo(dibujo, 48) }

/** Igual, pero con un dibujo propio en lugar de un emoji. */
@Composable
fun BotonMenu(@DrawableRes dibujo: Int, texto: String, onClick: () -> Unit) =
    OpcionDeMenu(texto, true, onClick) {
        Box(
            Modifier.size(56.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Image(painterResource(dibujo), null, Modifier.size(46.dp))
        }
    }

@Composable
private fun OpcionDeMenu(texto: String, activo: Boolean, onClick: () -> Unit, dibujo: @Composable () -> Unit) {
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
        modifier = Modifier.fillMaxWidth().alpha(if (activo) 1f else 0.45f),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            dibujo()
            Text(texto, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text("›", fontSize = 28.sp, color = MaterialTheme.colorScheme.secondary)
        }
    }
}

@Composable
private fun Circulo(dibujo: String, medida: Int) {
    Box(
        Modifier.size(medida.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(dibujo, fontSize = (medida / 2).sp)
    }
}

@Composable
fun Portada(titulo: String, detalle: String) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Logo()
        Text(titulo, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(detalle, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** El emblema de Tlaxcalli, el mismo del icono. */
@Composable
private fun Logo() = Image(painterResource(R.drawable.emblema), "Tlaxcalli", Modifier.size(168.dp))

/** El número más importante de la pantalla. */
@Composable
fun Cifra(nombre: String, valor: String, alerta: Boolean = false) {
    val colores = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .background(if (alerta) colores.errorContainer else colores.secondaryContainer, Redondeado)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(nombre, color = if (alerta) colores.onErrorContainer else colores.onSecondaryContainer)
        Text(
            valor,
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            color = if (alerta) colores.onErrorContainer else colores.onSecondaryContainer,
        )
    }
}

@Composable
fun BotonGrande(texto: String, activo: Boolean = true, color: Color? = null, onClick: () -> Unit) {
    val sobreColor = if ((color?.luminance() ?: 0f) > 0.4f) MaterialTheme.colorScheme.onTertiary else Color.White
    Button(
        onClick = onClick,
        enabled = activo,
        colors = if (color == null) ButtonDefaults.buttonColors() else ButtonDefaults.buttonColors(
            containerColor = color,
            contentColor = sobreColor,
            // Aun apagado se reconoce dónde está.
            disabledContainerColor = color.copy(alpha = 0.35f),
            disabledContentColor = sobreColor.copy(alpha = 0.7f),
        ),
        shape = Redondeado,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
    ) {
        Text(texto, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
}

@Composable
fun BotonSecundario(texto: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = Redondeado,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
    ) {
        Text(texto, textAlign = TextAlign.Center)
    }
}

@Composable
fun CampoNumero(etiqueta: String, valor: String, onCambio: (String) -> Unit) {
    OutlinedTextField(
        value = valor,
        onValueChange = onCambio,
        label = { Text(etiqueta) },
        singleLine = true,
        shape = Redondeado,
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
        shape = Redondeado,
        colors = coloresDeCampo(),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
fun Dato(nombre: String, valor: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(nombre, Modifier.weight(1f).padding(end = 8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(valor, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun Tarjeta(titulo: String, contenido: @Composable ColumnScope.() -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        shape = Redondeado,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = bordeSutil(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                titulo,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            contenido()
        }
    }
}

/** Lo que se ve después de marcar la salida: todo queda bloqueado. */
@Composable
fun TurnoTerminado(continuar: () -> Unit) {
    Aviso("Tu turno terminó. Ya no se puede capturar.")
    Text("Si marcaste la salida por error, puedes continuar. Se le avisará al dueño.")
    BotonSecundario("Fue un error, continuar", continuar)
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
    Text(
        "⚠️ $texto",
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.errorContainer, Redondeado)
            .padding(12.dp),
        color = MaterialTheme.colorScheme.onErrorContainer,
        fontWeight = FontWeight.Bold,
    )
}
