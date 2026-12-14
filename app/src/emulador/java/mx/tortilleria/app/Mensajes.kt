package mx.tortilleria.app

import android.app.Application
import android.os.Handler
import android.os.Looper
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/** Deja Firebase listo aunque la app se abra solo para recibir un aviso. */
class Tlaxcalli : Application() {
    override fun onCreate() {
        super.onCreate()
        Servidor.de(this)
    }
}

/** Avisos con la app cerrada: el servidor dice qué cambió y aquí se lee y se arma el texto. */
class Mensajes : FirebaseMessagingService() {
    override fun onMessageReceived(mensaje: RemoteMessage) {
        val d = mensaje.data
        val texto = Servidor.de(applicationContext).textoDelAviso(
            d["negocio"] ?: return, d["coleccion"] ?: return, d["id"] ?: return, d["nuevo"] == "1",
        ) ?: return
        Handler(Looper.getMainLooper()).post { avisar(applicationContext, texto) }
    }

    override fun onNewToken(token: String) {
        Servidor.de(applicationContext).guardarTelefono(token)
    }
}
