package mx.tortilleria.app.core.calculo

import mx.tortilleria.app.core.seguridad.Rol
import mx.tortilleria.app.core.ui.kilos
import mx.tortilleria.app.core.ui.pesos

/**
 * A quién se le avisa de qué cuando algo cambia en el servidor (RF-28 y RF-52).
 * [datos] es el documento tal como quedó; [nuevo] dice si se acaba de crear.
 */
object Avisos {

    fun de(rol: Rol, coleccion: String, datos: Map<String, Any?>, nuevo: Boolean): String? {
        fun numero(campo: String) = (datos[campo] as? Number)?.toLong() ?: 0
        fun texto(campo: String) = datos[campo] as? String
        return when (coleccion) {
            "deliveries" -> when {
                rol == Rol.CLIENTE && nuevo ->
                    "Te dejaron ${kilos(numero("gramos"))} a las ${texto("hora")}. Confírmalo."
                (rol == Rol.DUENO || rol == Rol.REPARTIDOR) && !nuevo &&
                    texto("estadoConfirmacion") == "con_diferencia" ->
                    "Una tienda reportó una diferencia en su entrega."
                else -> null
            }
            "loads" -> when {
                rol == Rol.REPARTIDOR && texto("confirmadaPor") == null ->
                    "Tienes una carga de ${kilos(numero("gramos"))} por confirmar."
                rol == Rol.ENCARGADO && !nuevo && texto("confirmadaPor") != null ->
                    "El repartidor confirmó la carga de ${kilos(numero("gramos"))}."
                else -> null
            }
            "changeRequests" -> {
                val deRepartidor = datos["porRepartidor"] == true
                val pidio = if (deRepartidor) Rol.REPARTIDOR else Rol.ENCARGADO
                val estado = texto("estado")
                val antes = kilos(numero("anteriorG"))
                val despues = kilos(numero("nuevoG"))
                when {
                    rol == Rol.DUENO && nuevo && estado == "pendiente" -> {
                        val que = if (texto("loadId") != null) "una carga" else "un sobrante"
                        "El ${pidio.texto.lowercase()} pide cambiar $que de $antes a $despues: ${texto("motivo")}"
                    }
                    rol == pidio && !nuevo && estado == "aprobada" ->
                        "El dueño aceptó tu cambio: queda en $despues."
                    rol == pidio && !nuevo && estado == "rechazada" ->
                        "El dueño no aceptó tu cambio: se queda en $antes."
                    // El encargado anotó la carga: también le importa si cambió.
                    rol == Rol.ENCARGADO && deRepartidor && !nuevo && estado == "aprobada" ->
                        "El dueño cambió la carga del repartidor a $despues."
                    else -> null
                }
            }
            "routes" ->
                if (rol == Rol.ENCARGADO && nuevo) "El repartidor cerró su ruta." else null
            "cashCuts" -> {
                val diferencia = Calculos.diferenciaCaja(numero("contado"), numero("esperado"))
                when {
                    rol != Rol.DUENO || !nuevo -> null
                    diferencia < 0 -> "Corte hecho: faltan ${pesos(-diferencia)} en caja."
                    else -> "Corte hecho sin faltantes."
                }
            }
            "payments" -> {
                val monto = pesos(numero("centavos"))
                val respondido = !nuevo && (rol == Rol.REPARTIDOR || rol == Rol.CLIENTE)
                when {
                    rol == Rol.DUENO && nuevo && texto("estado") == "por_verificar" ->
                        "Hay un pago de $monto por verificar."
                    respondido && texto("estado") == "confirmado" -> "El dueño confirmó el pago de $monto."
                    respondido && texto("estado") == "rechazado" -> "El dueño no aceptó el pago de $monto."
                    else -> null
                }
            }
            else -> null
        }
    }
}
