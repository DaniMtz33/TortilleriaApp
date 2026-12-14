package mx.tortilleria.app.core.seguridad

/** Cuándo se vuelve a pedir la huella. Los tiempos son milisegundos desde que prendió el teléfono. */
object Bloqueo {
    /** Salir un momento (compartir un QR, contestar algo) no vuelve a pedirla. */
    const val GRACIA_MS = 60_000L

    /** [abierta]: ya se puso la huella desde que arrancó la app. [salio]: cuándo se dejó de ver, si salió. */
    fun pide(activada: Boolean, haySesion: Boolean, abierta: Boolean, salio: Long?, ahora: Long): Boolean =
        activada && haySesion && (!abierta || (salio != null && ahora - salio > GRACIA_MS))
}
