package mx.tortilleria.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast

private const val CANAL = "avisos"

/**
 * Muestra el aviso como notificación; sin permiso, como mensaje dentro de la app.
 * Con la app cerrada lo dispara [Mensajes].
 */
fun avisar(contexto: Context, mensaje: String) {
    val permitido = Build.VERSION.SDK_INT < 33 ||
        contexto.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    val sistema = contexto.getSystemService(NotificationManager::class.java)
    if (!permitido || !sistema.areNotificationsEnabled()) {
        Toast.makeText(contexto, mensaje, Toast.LENGTH_LONG).show()
        return
    }
    sistema.createNotificationChannel(NotificationChannel(CANAL, "Avisos", NotificationManager.IMPORTANCE_HIGH))
    val abrir = PendingIntent.getActivity(
        contexto, 0,
        Intent(contexto, ServidorActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE,
    )
    val aviso = android.app.Notification.Builder(contexto, CANAL)
        .setSmallIcon(R.drawable.ic_aviso)
        .setColor(contexto.getColor(R.color.verde_jade))
        .setContentTitle("Tlaxcalli")
        .setContentText(mensaje)
        .setStyle(android.app.Notification.BigTextStyle().bigText(mensaje))
        .setContentIntent(abrir)
        .setAutoCancel(true)
        // El mismo aviso puede llegar por la app abierta y por el servidor: que suene una vez.
        .setOnlyAlertOnce(true)
        .build()
    sistema.notify(mensaje.hashCode(), aviso)
}
