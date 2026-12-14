package mx.tortilleria.app.core.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Colores de comal, maíz y masa. */
private val Colores = lightColorScheme(
    primary = Color(0xFF9C4221),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE3A3),
    onPrimaryContainer = Color(0xFF3A2500),
    secondary = Color(0xFF7A5900),
    secondaryContainer = Color(0xFFFFE9B8),
    onSecondaryContainer = Color(0xFF3A2A00),
    background = Color(0xFFFBF5EA),
    onBackground = Color(0xFF231A14),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF231A14),
    surfaceVariant = Color(0xFFF3E9DA),
    onSurfaceVariant = Color(0xFF5E5047),
    outline = Color(0xFF8C7B6E),
    error = Color(0xFFB3261E),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

@Composable
fun TemaTortilleria(contenido: @Composable () -> Unit) =
    MaterialTheme(colorScheme = Colores, content = contenido)
