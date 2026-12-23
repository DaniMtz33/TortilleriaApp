package mx.tortilleria.app.feature.mill

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import mx.tortilleria.app.core.datos.TipoHarina
import mx.tortilleria.app.core.ui.CampoNumero

/** Lo tecleado por cada tipo de harina. */
@Composable
fun rememberCuentas(): SnapshotStateMap<String, String> = rememberSaveable(
    saver = listSaver(
        save = { mapa -> mapa.entries.flatMap { listOf(it.key, it.value) } },
        restore = { lista ->
            mutableStateMapOf<String, String>().apply { lista.chunked(2).forEach { put(it[0], it[1]) } }
        },
    ),
) { mutableStateMapOf() }

/** Bultos completos por tipo; los vacíos no cuentan. Nulo si algo está mal escrito. */
fun cantidades(cuentas: Map<String, String>): Map<String, Long>? {
    val leidas = cuentas.filterValues { it.isNotBlank() }.mapValues { it.value.trim().toLongOrNull() }
    if (leidas.values.any { it == null || it < 0 || it > 100_000 }) return null
    return leidas.mapValues { it.value!! }.filterValues { it > 0 }
}

/** Símbolo propio de cada harina: un círculo de su color con sus iniciales. */
@Composable
private fun Simbolo(tipo: TipoHarina) {
    Box(Modifier.size(44.dp).background(Color(tipo.color), CircleShape), contentAlignment = Alignment.Center) {
        val palabras = tipo.nombre.split(" ").filter { it.isNotBlank() }
        val iniciales = if (palabras.size > 1) "${palabras[0].first()}${palabras[1].first()}" else tipo.nombre.take(2)
        Text(iniciales.uppercase(), color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
    }
}

/** Cuadros para marcar de qué harina se trata. */
@Composable
fun SelectorHarina(
    tipos: List<TipoHarina>,
    elegida: String?,
    detalle: (TipoHarina) -> String,
    marcar: (String) -> Unit,
) {
    tipos.chunked(3).forEach { fila ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            fila.forEach { tipo ->
                val marcada = tipo.id == elegida
                Card(
                    onClick = { marcar(tipo.id) },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (marcada) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surface,
                    ),
                    border = BorderStroke(
                        if (marcada) 2.dp else 1.dp,
                        if (marcada) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier.weight(1f),
                ) {
                    Column(
                        Modifier.fillMaxWidth().heightIn(min = 112.dp).padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Simbolo(tipo)
                        Text(tipo.nombre, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
                        Text(
                            detalle(tipo),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            repeat(3 - fila.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/** Marcar la harina y escribir cuántos bultos; se pueden capturar varios tipos. */
@Composable
fun CamposHarina(tipos: List<TipoHarina>, cuentas: SnapshotStateMap<String, String>, detalle: (TipoHarina) -> String) {
    var elegida by rememberSaveable { mutableStateOf<String?>(null) }
    SelectorHarina(
        tipos, elegida,
        detalle = { tipo -> cuentas[tipo.id]?.takeIf { it.isNotBlank() }?.let { "✓ $it" } ?: detalle(tipo) },
    ) { elegida = it }
    tipos.firstOrNull { it.id == elegida }?.let { tipo ->
        CampoNumero("Bultos de ${tipo.nombre}", cuentas[tipo.id].orEmpty()) { cuentas[tipo.id] = it }
    }
}
