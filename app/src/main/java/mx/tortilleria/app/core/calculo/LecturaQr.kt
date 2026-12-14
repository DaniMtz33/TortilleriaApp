package mx.tortilleria.app.core.calculo

/** Lo que dice una calcomanía. La ficha es un número al azar que la hace imposible de inventar (RNF-05). */
fun textoQr(negocio: String, tipo: String, id: Int, ficha: String) = "TORT1:$negocio:$tipo:$id:$ficha"

/**
 * De qué tienda (o tortillería) es el código leído. Nulo si es de otro negocio, de otra cosa
 * o una calcomanía anulada (RF-21).
 */
fun clienteDelQr(leido: String, negocio: String, tipo: String, fichas: Map<Int, String>): Int? {
    val id = leido.split(':').getOrNull(3)?.toIntOrNull() ?: return null
    val ficha = fichas[id] ?: return null
    return id.takeIf { leido == textoQr(negocio, tipo, id, ficha) }
}
