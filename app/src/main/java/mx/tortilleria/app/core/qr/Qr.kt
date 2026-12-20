package mx.tortilleria.app.core.qr

import com.google.zxing.qrcode.encoder.Encoder
import android.graphics.Path
import mx.tortilleria.app.R
import androidx.core.content.ContextCompat
import android.text.TextUtils
import android.text.TextPaint
import android.graphics.pdf.PdfDocument
import android.graphics.RectF
import android.graphics.BitmapFactory
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.File

/**
 * La estampa: arriba de quién es el QR, abajo de qué tortillería o molino, con el emblema.
 * Mide 7 × 8.5 cm a 300 puntos por pulgada.
 */
fun imagenQr(contexto: Context, texto: String, arriba: String, negocio: String): Bitmap {
    val ancho = 827
    val alto = 1004
    val radio = 56f
    val verde = ContextCompat.getColor(contexto, R.color.verde_jade)
    val ocre = ContextCompat.getColor(contexto, R.color.ocre)
    val imagen = Bitmap.createBitmap(ancho, alto, Bitmap.Config.ARGB_8888)
    val lienzo = Canvas(imagen)
    val pincel = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val tarjeta = RectF(0f, 0f, ancho.toFloat(), alto.toFloat())

    // Fondo blanco y franja verde, recortados a las esquinas redondeadas.
    lienzo.save()
    lienzo.clipPath(Path().apply { addRoundRect(tarjeta, radio, radio, Path.Direction.CW) })
    lienzo.drawColor(Color.WHITE)
    pincel.color = verde
    lienzo.drawRect(0f, 0f, ancho.toFloat(), 156f, pincel)
    pincel.color = ContextCompat.getColor(contexto, R.color.amarillo_maiz)
    lienzo.drawRect(0f, 156f, ancho.toFloat(), 166f, pincel)
    lienzo.restore()

    val letra = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD }
    fun ajusta(que: String, cabe: Float, tamano: Float): String {
        letra.textSize = tamano
        while (letra.measureText(que) > cabe && letra.textSize > 30f) letra.textSize -= 2f
        return TextUtils.ellipsize(que, letra, cabe, TextUtils.TruncateAt.END).toString()
    }
    letra.textAlign = Paint.Align.CENTER
    letra.color = Color.WHITE
    lienzo.drawText(ajusta(arriba, ancho - 90f, 62f), ancho / 2f, 100f, letra)

    dibujaCodigo(lienzo, texto, ancho / 2f, 500f, 600f, verde)

    pincel.color = ContextCompat.getColor(contexto, R.color.borde_sutil)
    lienzo.drawRect(90f, 826f, ancho - 90f, 829f, pincel)

    // Emblema y nombres, juntos al centro.
    val cabe = ancho - 250f
    letra.textAlign = Paint.Align.LEFT
    val nombre = ajusta(negocio, cabe, 48f)
    val tamanoNombre = letra.textSize
    val anchoNombre = letra.measureText(nombre)
    letra.textSize = 34f
    val x = (ancho - (112f + 24f + maxOf(anchoNombre, letra.measureText("Tlaxcalli")))) / 2f
    val emblema = BitmapFactory.decodeResource(contexto.resources, R.drawable.emblema)
    lienzo.drawBitmap(emblema, null, RectF(x, 854f, x + 112f, 966f), pincel)
    letra.textSize = tamanoNombre
    letra.color = ContextCompat.getColor(contexto, R.color.obsidiana)
    lienzo.drawText(nombre, x + 136f, 908f, letra)
    letra.textSize = 34f
    letra.color = ocre
    lienzo.drawText("Tlaxcalli", x + 136f, 952f, letra)

    // El marco sirve también de guía para recortar.
    pincel.style = Paint.Style.STROKE
    pincel.strokeWidth = 4f
    pincel.color = ocre
    tarjeta.inset(2f, 2f)
    lienzo.drawRoundRect(tarjeta, radio - 2f, radio - 2f, pincel)
    return imagen
}

/**
 * El código, con los puntos un poco redondeados y las tres esquinas en los colores de la marca.
 * Alrededor queda blanco para que la cámara lo encuentre.
 */
private fun dibujaCodigo(lienzo: Canvas, texto: String, centroX: Float, centroY: Float, lado: Float, verde: Int) {
    // Aguanta que se ensucie o raye una parte.
    val puntos = Encoder.encode(texto, ErrorCorrectionLevel.Q).matrix
    val n = puntos.width
    val celda = (lado.toInt() / n).toFloat()
    val x0 = (centroX - celda * n / 2).toInt().toFloat()
    val y0 = (centroY - celda * n / 2).toInt().toFloat()
    val oscuro = Color.rgb(0x12, 0x3D, 0x27)
    val pincel = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = oscuro }

    fun cuadro(x: Int, y: Int, cuantos: Int, redondo: Float, tono: Int) {
        pincel.color = tono
        lienzo.drawRoundRect(
            x0 + x * celda, y0 + y * celda, x0 + (x + cuantos) * celda, y0 + (y + cuantos) * celda,
            redondo * celda, redondo * celda, pincel,
        )
    }
    fun enEsquina(x: Int, y: Int) = (x < 7 && y < 7) || (x >= n - 7 && y < 7) || (x < 7 && y >= n - 7)
    fun marcado(x: Int, y: Int) = x in 0 until n && y in 0 until n && !enEsquina(x, y) && puntos.get(x, y).toInt() == 1

    for (y in 0 until n) {
        for (x in 0 until n) {
            if (!marcado(x, y)) continue
            cuadro(x, y, 1, 0.35f, oscuro)
            // Los vecinos se unen, para que la cámara no vea huecos.
            val izquierda = x0 + x * celda
            val arriba = y0 + y * celda
            if (marcado(x + 1, y)) lienzo.drawRect(izquierda + celda / 2, arriba, izquierda + celda * 1.5f, arriba + celda, pincel)
            if (marcado(x, y + 1)) lienzo.drawRect(izquierda, arriba + celda / 2, izquierda + celda, arriba + celda * 1.5f, pincel)
        }
    }
    listOf(0 to 0, n - 7 to 0, 0 to n - 7).forEach { (x, y) ->
        cuadro(x, y, 7, 1.6f, verde)
        cuadro(x + 1, y + 1, 5, 1f, Color.WHITE)
        cuadro(x + 2, y + 2, 3, 0.8f, oscuro)
    }
}

/** Todas las estampas en hojas carta, seis por hoja, listas para la imprenta. */
fun compartirHoja(contexto: Context, estampas: List<Bitmap>) {
    val pdf = PdfDocument()
    val pincel = Paint(Paint.FILTER_BITMAP_FLAG)
    estampas.chunked(6).forEachIndexed { numero, seis ->
        val pagina = pdf.startPage(PdfDocument.PageInfo.Builder(612, 792, numero + 1).create())
        seis.forEachIndexed { i, estampa ->
            // En puntos de 1/72 de pulgada: 198 × 241 son 7 × 8.5 cm.
            val x = 88f + (i % 2) * 238f
            val y = 18f + (i / 2) * 257f
            pagina.canvas.drawBitmap(estampa, null, RectF(x, y, x + 198f, y + 241f), pincel)
        }
        pdf.finishPage(pagina)
    }
    val archivo = File(File(contexto.filesDir, "qr").apply { mkdirs() }, "estampas.pdf")
    archivo.outputStream().use { pdf.writeTo(it) }
    pdf.close()
    enviar(contexto, archivo, "application/pdf", "Estampas Tlaxcalli")
}

private fun enviar(contexto: Context, archivo: File, tipo: String, titulo: String) {
    val uri = FileProvider.getUriForFile(contexto, "${contexto.packageName}.fotos", archivo)
    val envio = Intent(Intent.ACTION_SEND)
        .setType(tipo)
        .putExtra(Intent.EXTRA_STREAM, uri)
        .putExtra(Intent.EXTRA_TITLE, titulo)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    envio.clipData = ClipData.newRawUri(titulo, uri)
    contexto.startActivity(Intent.createChooser(envio, "Compartir o imprimir"))
}

fun compartirQr(contexto: Context, imagen: Bitmap, titulo: String) {
    val carpeta = File(contexto.filesDir, "qr").apply { mkdirs() }
    val archivo = File(carpeta, "qr.png")
    archivo.outputStream().use { imagen.compress(Bitmap.CompressFormat.PNG, 100, it) }
    enviar(contexto, archivo, "image/png", titulo)
}
