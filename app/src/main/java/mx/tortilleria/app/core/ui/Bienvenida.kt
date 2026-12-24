package mx.tortilleria.app.core.ui

import androidx.compose.foundation.layout.navigationBars
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mx.tortilleria.app.BuildConfig
import mx.tortilleria.app.R

/**
 * La primera pantalla: sin barra de título, el emblema sobre un bloque verde con curva
 * y las formas de entrar abajo, al alcance del pulgar.
 */
@Composable
fun PantallaBienvenida(detalle: String, titulo: String = "Tlaxcalli", opciones: @Composable ColumnScope.() -> Unit) {
    val colores = MaterialTheme.colorScheme
    val barra = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val abajo = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    BoxWithConstraints(Modifier.fillMaxSize().background(colores.background)) {
        val alto = maxHeight
        // El verde llega hasta la mitad del emblema y queda detrás de la barra de estado.
        Canvas(Modifier.fillMaxWidth().height(barra + 190.dp)) {
            val curva = size.height * 0.24f
            val forma = Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width, size.height - curva)
                quadraticTo(size.width / 2, size.height + curva, 0f, size.height - curva)
                close()
            }
            drawPath(forma, colores.primary)
        }
        Column(
            Modifier
                .fillMaxSize()
                // Primero se aparta la barra de navegación; lo que sobra es el alto a repartir.
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .heightIn(min = alto - abajo)
                .padding(horizontal = 20.dp),
            // Lo de arriba arriba y las opciones abajo; si no caben, se desliza.
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                Modifier.fillMaxWidth().padding(top = barra + 72.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(shape = CircleShape, color = colores.surface, shadowElevation = 6.dp) {
                    Image(painterResource(R.drawable.emblema), "Tlaxcalli", Modifier.padding(10.dp).size(196.dp))
                }
                Text(
                    titulo,
                    Modifier.padding(top = 28.dp),
                    // Un saludo con nombre largo necesita letra un poco menor.
                    fontSize = if (titulo.length > 12) 30.sp else 40.sp,
                    lineHeight = if (titulo.length > 12) 36.sp else 46.sp,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold,
                    color = colores.onBackground,
                )
                Text(
                    detalle,
                    Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.titleMedium,
                    color = colores.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            Column(
                Modifier.fillMaxWidth().padding(vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                opciones()
                // Para saber qué versión trae un teléfono cuando algo falla.
                Text(
                    "Versión ${BuildConfig.VERSION_NAME}",
                    Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodySmall,
                    color = colores.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** Una forma de entrar. La [principal] va rellena en verde; las demás, en blanco. */
@Composable
fun BotonEntrada(
    texto: String,
    principal: Boolean = false,
    @DrawableRes dibujo: Int? = null,
    icono: ImageVector? = null,
    onClick: () -> Unit,
) {
    val colores = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (principal) colores.primary else colores.surface,
        border = if (principal) null else BorderStroke(1.dp, colores.outlineVariant),
        shadowElevation = if (principal) 4.dp else 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.heightIn(min = 76.dp).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                Modifier.size(52.dp).background(if (principal) colores.background else colores.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                dibujo?.let { Image(painterResource(it), null, Modifier.size(40.dp)) }
                icono?.let { Icon(it, null, Modifier.size(26.dp), tint = colores.secondary) }
            }
            Text(
                texto,
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (principal) colores.onPrimary else colores.onSurface,
            )
            Text("›", fontSize = 28.sp, color = if (principal) colores.onPrimary else colores.secondary)
        }
    }
}
