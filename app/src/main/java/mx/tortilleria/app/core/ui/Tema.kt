package mx.tortilleria.app.core.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import mx.tortilleria.app.R

/** Los tonos de la marca que no tienen lugar propio en el esquema de Material. */
object Marca {
    /** Fondo de los datos destacados que no son el principal de la pantalla, y de los avisos suaves. */
    val maizSuave: Color @Composable get() = colorResource(R.color.maiz_suave)

    /** Letra e íconos sobre [maizSuave] en los avisos. */
    val ocreOscuro: Color @Composable get() = colorResource(R.color.ocre_oscuro)

    /** Salir, borrar o dar de baja. */
    val terracota: Color @Composable get() = colorResource(R.color.terracota)
}

/** Identidad de Tlaxcalli: verde jade, amarillo maíz y ocre sobre crema (los valores, en colors.xml). */
@Composable
fun TemaTortilleria(contenido: @Composable () -> Unit) {
    val jade = colorResource(R.color.verde_jade)
    val maiz = colorResource(R.color.amarillo_maiz)
    val ocre = colorResource(R.color.ocre)
    val crema = colorResource(R.color.crema)
    val superficie = colorResource(R.color.superficie)
    val obsidiana = colorResource(R.color.obsidiana)
    val colores = lightColorScheme(
        primary = jade,
        onPrimary = Color.White,
        primaryContainer = colorResource(R.color.jade_suave),
        onPrimaryContainer = obsidiana,
        secondary = ocre,
        onSecondary = obsidiana,
        // Destacados: la cifra importante y lo que está seleccionado.
        secondaryContainer = maiz,
        onSecondaryContainer = obsidiana,
        tertiary = maiz,
        onTertiary = obsidiana,
        background = crema,
        onBackground = obsidiana,
        surface = superficie,
        onSurface = obsidiana,
        surfaceVariant = colorResource(R.color.crema_oscura),
        onSurfaceVariant = colorResource(R.color.texto_secundario),
        surfaceContainerLowest = superficie,
        surfaceContainerLow = superficie,
        surfaceContainer = superficie,
        surfaceContainerHigh = superficie,
        surfaceContainerHighest = superficie,
        // Neutro: el ocre se queda para acentos, así un campo no parece botón.
        outline = colorResource(R.color.borde_campo),
        outlineVariant = colorResource(R.color.borde_sutil),
        error = colorResource(R.color.rojo_error),
        errorContainer = colorResource(R.color.rojo_suave),
        onErrorContainer = colorResource(R.color.rojo_oscuro),
    )
    MaterialTheme(colorScheme = colores, content = contenido)
}
