package mx.tortilleria.app.core.calculo

import mx.tortilleria.app.core.seguridad.Rol
import mx.tortilleria.app.core.ui.kilos
import mx.tortilleria.app.core.ui.pesos

/**
 * A quién se le avisa de qué cuando algo cambia en el servidor (RF-28 y RF-52).
 * [datos] es el documento tal como quedó; [nuevo] dice si se acaba de crear.
 */
object Avisos {

    fun de(rol: Rol, coleccion: String, datos: Map<String, Any?>, nuevo: Boolean, uid: String = ""): String? {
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
                rol == Rol.REPARTIDOR && texto("confirmadaPor") == null &&
                    (texto("driverId") == null || texto("driverId") == uid) ->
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
            "orders" -> {
                val que = "${kilos(numero("gramos"))} para el ${Pedidos.dia(texto("fecha").orEmpty())} a las ${texto("hora")}"
                when {
                    nuevo -> if (rol != Rol.CLIENTE) "Pedido nuevo: $que." else null
                    datos["cancelado"] == true -> "Pedido cancelado: $que."
                    else -> "Pedido cambiado: ahora son $que."
                }
            }
            "shifts" -> {
                val quien = texto("rol")?.lowercase()
                when {
                    rol != Rol.DUENO -> null
                    nuevo -> "El $quien marcó su entrada a las ${texto("entrada")}."
                    texto("salida") != null -> "El $quien marcó su salida a las ${texto("salida")}."
                    else -> null
                }
            }
            "molinoEvents" -> if (nuevo) delMolino(rol, datos) else null
            else -> null
        }
    }

    /** En el molino cada cosa que pasa es un registro nuevo. */
    private fun delMolino(rol: Rol, registro: Map<String, Any?>): String? {
        val d = registro["datos"] as? Map<*, *> ?: return null
        val hora = registro["hora"]
        fun numero(campo: String) = (d[campo] as? Number)?.toLong() ?: 0
        val dueno = rol == Rol.DUENO
        val quien = if (d["quien"] == "REPARTIDOR") "repartidor" else "encargado"
        val mal = d["bien"] == false
        return when (registro["tipo"]) {
            "cargar" -> if (rol == Rol.ENCARGADO) {
                "El repartidor anotó una salida de ${kilos(numero("gramos"))}. Confírmala."
            } else null
            "confirmarCarga" -> if (rol == Rol.REPARTIDOR) "El encargado confirmó tu salida." else null
            "rechazarCarga" -> when {
                rol == Rol.REPARTIDOR -> "El encargado rechazó tu salida: no coincidió."
                dueno -> "Una salida no coincidió; el encargado la rechazó."
                else -> null
            }
            "dejar" -> when {
                rol == Rol.CLIENTE -> "Te dejaron ${kilos(numero("gramos"))} de masa a las $hora. Confírmalo."
                dueno && d["pago"] == "TRANSFERENCIA" -> "Hay una transferencia por verificar."
                else -> null
            }
            "abonar" -> when {
                rol == Rol.CLIENTE -> "El repartidor anotó tu pago de ${pesos(numero("centavos"))}. Confírmalo."
                dueno && d["transferencia"] == true ->
                    "Hay una transferencia de ${pesos(numero("centavos"))} por verificar."
                else -> null
            }
            "confirmarEntrega" -> if (mal && (dueno || rol == Rol.REPARTIDOR)) {
                "Una tortillería reportó un problema: ${d["nota"]}"
            } else null
            "confirmarAbono" -> if (mal && (dueno || rol == Rol.REPARTIDOR)) {
                "Una tortillería dice que un pago no coincide."
            } else null
            "cerrarRuta" -> if (rol == Rol.ENCARGADO) "El repartidor cerró su ruta." else null
            "corte" -> if (dueno) "Se hizo el corte del molino." else null
            "entrada", "salida" ->
                if (dueno) "El $quien marcó su ${registro["tipo"]} a las $hora." else null
            "continuar" -> if (dueno) "El $quien reabrió su turno a las $hora." else null
            else -> null
        }
    }
}
