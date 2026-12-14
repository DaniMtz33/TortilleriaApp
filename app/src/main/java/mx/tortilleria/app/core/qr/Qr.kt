package mx.tortilleria.app.core.qr

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.File

/** El QR con su nombre abajo, listo para imprimir y pegar. */
fun imagenQr(texto: String, titulo: String): Bitmap {
    val lado = 800
    val puntos = QRCodeWriter().encode(
        texto, BarcodeFormat.QR_CODE, lado, lado,
        // Aguanta que se ensucie o raye una parte.
        mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.Q, EncodeHintType.MARGIN to 3),
    )
    val pixeles = IntArray(lado * lado) { if (puntos.get(it % lado, it / lado)) Color.BLACK else Color.WHITE }
    val imagen = Bitmap.createBitmap(lado, lado + 90, Bitmap.Config.ARGB_8888)
    val lienzo = Canvas(imagen)
    lienzo.drawColor(Color.WHITE)
    imagen.setPixels(pixeles, 0, lado, 0, 0, lado, lado)
    val letra = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 44f
        typeface = Typeface.DEFAULT_BOLD
    }
    while (letra.measureText(titulo) > lado - 40 && letra.textSize > 20f) letra.textSize -= 2f
    lienzo.drawText(titulo, lado / 2f, lado + 50f, letra)
    return imagen
}

fun compartirQr(contexto: Context, imagen: Bitmap, titulo: String) {
    val carpeta = File(contexto.filesDir, "qr").apply { mkdirs() }
    val archivo = File(carpeta, "qr.png")
    archivo.outputStream().use { imagen.compress(Bitmap.CompressFormat.PNG, 100, it) }
    val uri = FileProvider.getUriForFile(contexto, "${contexto.packageName}.fotos", archivo)
    val enviar = Intent(Intent.ACTION_SEND)
        .setType("image/png")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .putExtra(Intent.EXTRA_TITLE, titulo)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    enviar.clipData = ClipData.newRawUri(titulo, uri)
    contexto.startActivity(Intent.createChooser(enviar, "Compartir o imprimir"))
}
