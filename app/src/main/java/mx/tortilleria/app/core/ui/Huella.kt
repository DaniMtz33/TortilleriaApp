package mx.tortilleria.app.core.ui

import android.app.Activity
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import mx.tortilleria.app.core.seguridad.Bloqueo

/**
 * La huella protege la sesión que ya está abierta en este teléfono; no sustituye al PIN ni a la contraseña.
 * Usa las huellas del teléfono: en uno compartido no dice quién de los empleados es.
 */
object Huella {
    // Vive lo que dure la app en memoria.
    private var abierta = false
    private var salio: Long? = null

    private fun memoria(contexto: Context) = contexto.getSharedPreferences("huella", Context.MODE_PRIVATE)

    /** Android 10 o más, con lector y alguna huella guardada. */
    @Suppress("DEPRECATION")
    fun disponible(contexto: Context): Boolean = Build.VERSION.SDK_INT >= 29 &&
        contexto.getSystemService(BiometricManager::class.java)?.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS

    fun activada(contexto: Context) = memoria(contexto).getBoolean("activa", false)

    fun activar(contexto: Context, si: Boolean) {
        memoria(contexto).edit().putBoolean("activa", si).apply()
        abierta = si
        salio = null
    }

    fun hayQuePedir(contexto: Context, haySesion: Boolean) = Bloqueo.pide(
        activada(contexto) && disponible(contexto), haySesion, abierta, salio, SystemClock.elapsedRealtime(),
    )

    fun dejoDeVerse() {
        if (salio == null) salio = SystemClock.elapsedRealtime()
    }

    fun volvio() {
        salio = null
    }

    fun pedir(contexto: Context, alPasar: () -> Unit) {
        if (Build.VERSION.SDK_INT < 29) return
        BiometricPrompt.Builder(contexto)
            .setTitle("Tlaxcalli")
            .setSubtitle("Pon tu huella")
            .setNegativeButton("Cancelar", contexto.mainExecutor) { _, _ -> }
            .build()
            .authenticate(
                CancellationSignal(), contexto.mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(resultado: BiometricPrompt.AuthenticationResult) {
                        abierta = true
                        salio = null
                        alPasar()
                    }
                },
            )
    }
}

/** Para ponerla o quitarla desde la pantalla de bienvenida. No sale si el teléfono no tiene. */
@Composable
fun BotonHuella(comoEntrada: Boolean = false) {
    val contexto = LocalContext.current
    if (!Huella.disponible(contexto)) return
    var activada by remember { mutableStateOf(Huella.activada(contexto)) }
    if (activada) {
        val alTocar = {
            Huella.pedir(contexto) {
                Huella.activar(contexto, false)
                activada = false
            }
        }
        if (comoEntrada) BotonEntrada("Dejar de pedir mi huella", icono = IconoHuella, onClick = alTocar)
        else BotonSecundario("Dejar de pedir mi huella", icono = IconoHuella, onClick = alTocar)
    } else {
        val alTocar = {
            Huella.pedir(contexto) {
                Huella.activar(contexto, true)
                activada = true
            }
        }
        if (comoEntrada) BotonEntrada("Entrar con mi huella", icono = IconoHuella, onClick = alTocar)
        else BotonSecundario("Entrar con mi huella", icono = IconoHuella, onClick = alTocar)
    }
}

/** Tapa la app hasta que se ponga la huella. */
@Composable
fun ConHuella(haySesion: Boolean, cerrarSesion: () -> Unit, contenido: @Composable () -> Unit) {
    val contexto = LocalContext.current
    val dueno = LocalLifecycleOwner.current
    var tapada by remember { mutableStateOf(Huella.hayQuePedir(contexto, haySesion)) }
    DisposableEffect(dueno, haySesion) {
        val observador = LifecycleEventObserver { _, evento ->
            when (evento) {
                Lifecycle.Event.ON_STOP ->
                    if ((contexto as? Activity)?.isChangingConfigurations != true) Huella.dejoDeVerse()
                Lifecycle.Event.ON_START -> {
                    if (Huella.hayQuePedir(contexto, haySesion)) tapada = true else if (!tapada) Huella.volvio()
                }
                else -> {}
            }
        }
        dueno.lifecycle.addObserver(observador)
        onDispose { dueno.lifecycle.removeObserver(observador) }
    }
    Box {
        contenido()
        if (tapada && haySesion) {
            // Atrás no debe mover las pantallas de abajo.
            BackHandler { (contexto as? Activity)?.moveTaskToBack(true) }
            LaunchedEffect(Unit) { Huella.pedir(contexto) { tapada = false } }
            Pantalla("Tlaxcalli") {
                Portada("Tlaxcalli", "Pon tu huella para entrar.")
                BotonGrande("Usar mi huella") { Huella.pedir(contexto) { tapada = false } }
                BotonSalida("Cerrar sesión") {
                    Huella.activar(contexto, false)
                    tapada = false
                    cerrarSesion()
                }
            }
        }
    }
}
