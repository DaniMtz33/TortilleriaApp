package mx.tortilleria.app.core.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File

/** Las fotos se quedan en la carpeta privada de la app. */
private fun archivoNota(contexto: Context, nombre: String) =
    File(File(contexto.filesDir, "notas").apply { mkdirs() }, nombre)

private fun miniatura(archivo: File): Bitmap? = runCatching {
    if (Build.VERSION.SDK_INT >= 28) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(archivo)) { lector, info, _ ->
            lector.setTargetSampleSize(maxOf(1, info.size.width / 800))
        }
    } else {
        BitmapFactory.decodeFile(archivo.path, BitmapFactory.Options().apply { inSampleSize = 4 })
    }
}.getOrNull()

@Composable
fun FotoNota(nombre: String) {
    val contexto = LocalContext.current
    val imagen = remember(nombre) { miniatura(archivoNota(contexto, nombre))?.asImageBitmap() }
    if (imagen == null) Text("No se pudo abrir la foto.")
    else Image(imagen, contentDescription = "Foto de la nota", Modifier.fillMaxWidth().heightIn(max = 220.dp))
}

@Composable
fun BotonFotoNota(foto: String, cambiar: (String) -> Unit) {
    val contexto = LocalContext.current
    var pendiente by rememberSaveable { mutableStateOf("") }
    var sinCamara by rememberSaveable { mutableStateOf(false) }
    val camara = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { tomada ->
        if (tomada) cambiar(pendiente)
    }
    if (foto.isNotEmpty()) FotoNota(foto)
    BotonSecundario(if (foto.isEmpty()) "📷 Tomar foto de la nota" else "📷 Tomar otra foto") {
        pendiente = "nota-${System.currentTimeMillis()}.jpg"
        val destino = FileProvider.getUriForFile(
            contexto, "${contexto.packageName}.fotos", archivoNota(contexto, pendiente),
        )
        try {
            camara.launch(destino)
        } catch (_: ActivityNotFoundException) {
            sinCamara = true
        }
    }
    if (sinCamara) Aviso("Este teléfono no tiene una app de cámara.")
}
