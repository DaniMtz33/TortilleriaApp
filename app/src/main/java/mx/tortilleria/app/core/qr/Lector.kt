package mx.tortilleria.app.core.qr

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors
import mx.tortilleria.app.core.ui.BotonSecundario

/** La cámara en pantalla; avisa con cada QR que ve. */
@Composable
fun LectorQr(alLeer: (String) -> Unit) {
    val contexto = LocalContext.current
    var permitido by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(contexto, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permitido = it }
    LaunchedEffect(Unit) { if (!permitido) pedir.launch(Manifest.permission.CAMERA) }
    if (permitido) {
        Camara(alLeer)
    } else {
        Text("Para escanear hace falta la cámara. Si no te pregunta, actívala en los ajustes del teléfono.")
        BotonSecundario("Permitir la cámara") { pedir.launch(Manifest.permission.CAMERA) }
    }
}

@OptIn(ExperimentalGetImage::class)
@Composable
private fun Camara(alLeer: (String) -> Unit) {
    val contexto = LocalContext.current
    val dueno = LocalLifecycleOwner.current
    val avisar by rememberUpdatedState(alLeer)
    val vista = remember { PreviewView(contexto) }
    DisposableEffect(dueno) {
        val hilo = Executors.newSingleThreadExecutor()
        val lector = BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build(),
        )
        val futuro = ProcessCameraProvider.getInstance(contexto)
        var camara: ProcessCameraProvider? = null
        var cerrada = false
        futuro.addListener({
            if (cerrada) return@addListener
            val proveedor = futuro.get().also { camara = it }
            val imagen = Preview.Builder().build().also { it.surfaceProvider = vista.surfaceProvider }
            val analisis = ImageAnalysis.Builder().build()
            analisis.setAnalyzer(hilo) { cuadro ->
                val foto = cuadro.image
                if (foto == null) {
                    cuadro.close()
                } else {
                    lector.process(InputImage.fromMediaImage(foto, cuadro.imageInfo.rotationDegrees))
                        .addOnSuccessListener { codigos -> codigos.firstNotNullOfOrNull { it.rawValue }?.let { avisar(it) } }
                        .addOnCompleteListener { cuadro.close() }
                }
            }
            proveedor.unbindAll()
            // Un teléfono sin cámara trasera no debe tumbar la app.
            runCatching { proveedor.bindToLifecycle(dueno, CameraSelector.DEFAULT_BACK_CAMERA, imagen, analisis) }
        }, ContextCompat.getMainExecutor(contexto))
        onDispose {
            cerrada = true
            camara?.unbindAll()
            lector.close()
            hilo.shutdown()
        }
    }
    AndroidView({ vista }, Modifier.fillMaxWidth().aspectRatio(3f / 4f))
}
