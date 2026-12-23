package mx.tortilleria.app.core.ui

import mx.tortilleria.app.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.size
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import mx.tortilleria.app.core.modelo.Gasto
import mx.tortilleria.app.core.modelo.DetalleGasto
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import mx.tortilleria.app.core.modelo.CategoriaGasto

/** Elegir el dibujo, poner el importe y guardar. */
@Composable
fun FormularioGasto(
    categorias: List<CategoriaGasto>,
    guardar: (CategoriaGasto, Long, DetalleGasto) -> Unit,
) {
    var elegida by rememberSaveable { mutableStateOf<CategoriaGasto?>(null) }
    var monto by rememberSaveable { mutableStateOf("") }
    var nota by rememberSaveable { mutableStateOf("") }
    var conDetalles by rememberSaveable { mutableStateOf(false) }
    var quienPago by rememberSaveable { mutableStateOf("") }
    var aQuien by rememberSaveable { mutableStateOf("") }
    var foto by rememberSaveable { mutableStateOf("") }

    Text("¿En qué se gastó?", style = MaterialTheme.typography.titleMedium)
    val visibles = categorias - setOf(CategoriaGasto.MAIZ, CategoriaGasto.HARINA)
    // Con cuatro opciones van en cuadro de 2×2, para que no quede una sola abajo.
    val porFila = if (visibles.size == 4) 2 else 3
    visibles.chunked(porFila).forEach { fila ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            fila.forEach { categoria ->
                val marcada = categoria == elegida
                Card(
                    onClick = { elegida = categoria },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (marcada) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surface,
                    ),
                    border = BorderStroke(
                        if (marcada) 2.dp else 1.dp,
                        if (marcada) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier.weight(1f),
                ) {
                    Column(
                        Modifier.fillMaxWidth().height(112.dp).padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Image(painterResource(categoria.dibujo), null, Modifier.size(44.dp))
                        Text(
                            categoria.texto,
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (marcada) FontWeight.Bold else FontWeight.Normal,
                            minLines = 2,
                            maxLines = 2,
                        )
                    }
                }
            }
            repeat(porFila - fila.size) { Spacer(Modifier.weight(1f)) }
        }
    }
    CampoNumero("Importe ($)", monto) { monto = it }
    if (elegida == CategoriaGasto.OTRO) CampoTexto("¿Qué fue?", nota) { nota = it }
    if (conDetalles) {
        CampoTexto("¿Quién pagó?", quienPago) { quienPago = it }
        CampoTexto("¿A quién se le pagó?", aQuien) { aQuien = it }
        if (elegida != CategoriaGasto.OTRO) CampoTexto("¿Por qué se pagó?", nota) { nota = it }
        BotonFotoNota(foto) { foto = it }
    } else {
        BotonSecundario("Agregar detalles o foto (opcional)") { conDetalles = true }
    }
    val centavos = aCentavos(monto)
    val listo = elegida != null && centavos != null && centavos > 0 &&
        (elegida != CategoriaGasto.OTRO || nota.isNotBlank())
    BotonGrande("Guardar gasto", activo = listo) {
        guardar(elegida!!, centavos!!, DetalleGasto(nota.trim(), quienPago.trim(), aQuien.trim(), foto))
        conDetalles = false
        quienPago = ""
        aQuien = ""
        foto = ""
        elegida = null
        monto = ""
        nota = ""
    }
}

@Composable
fun SinGastosHoy() =
    EstadoVacio(R.drawable.ic_gastos, "Sin gastos anotados hoy.", "Los que guardes aparecerán aquí.", completo = false)

/** Un gasto con lo que se le haya anexado. */
@Composable
fun RenglonGasto(gasto: Gasto, conOrigen: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Dato(gasto.categoria.texto, pesos(gasto.centavos), gasto.categoria.dibujo)
        val detalles = listOfNotNull(
            "${gasto.fecha} · lo anotó: ${gasto.quien.texto}".takeIf { conOrigen },
            gasto.quienPago.takeIf { it.isNotEmpty() }?.let { "Pagó: $it" },
            gasto.aQuien.takeIf { it.isNotEmpty() }?.let { "Se le pagó a: $it" },
            gasto.nota.takeIf { it.isNotEmpty() }?.let { "Motivo: $it" },
        )
        detalles.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        if (gasto.foto.isNotEmpty()) FotoNota(gasto.foto)
    }
}

/** Barras de un solo color, de mayor a menor, con su importe escrito. */
@Composable
fun GraficaBarras(barras: List<Pair<String, Long>>, dibujos: List<Int> = emptyList()) {
    val mayor = barras.maxOfOrNull { it.second } ?: return
    barras.forEachIndexed { i, (nombre, centavos) ->
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Dato(nombre, pesos(centavos), dibujos.getOrNull(i))
            Box(
                Modifier
                    .fillMaxWidth((centavos.toFloat() / mayor).coerceAtLeast(0.01f))
                    .height(14.dp)
                    .background(
                        MaterialTheme.colorScheme.primary,
                        RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp),
                    ),
            )
        }
    }
}
