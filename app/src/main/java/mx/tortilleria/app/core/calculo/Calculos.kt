package mx.tortilleria.app.core.calculo

/**
 * Reglas de la sección 7. Kilos en gramos y dinero en centavos, siempre enteros.
 * El rendimiento son los gramos de tortilla que salen de 1 kg de insumo.
 */
object Calculos {

    /** Importe de unos gramos a un precio por kilo, redondeado al centavo. */
    fun importe(gramos: Long, precioPorKiloCentavos: Long): Long =
        Math.floorDiv(gramos * precioPorKiloCentavos + 500, 1000L)

    /** La masa se vende por bulto de 50 kg; admite medios bultos. */
    fun importeBultos(gramos: Long, precioPorBultoCentavos: Long): Long =
        Math.floorDiv(gramos * precioPorBultoCentavos + 25_000, 50_000L)

    /** Cargado − dejado − regresado de cada tipo de harina; solo los que no cuadran. */
    fun cuadrePorTipo(
        cargado: Map<String, Long>,
        dejado: Map<String, Long>,
        devuelto: Map<String, Long>,
    ): Map<String, Long> = (cargado.keys + dejado.keys + devuelto.keys)
        .associateWith { (cargado[it] ?: 0) - (dejado[it] ?: 0) - (devuelto[it] ?: 0) }
        .filterValues { it != 0L }

    /** Bultos de cada harina que faltan al contar: salieron por mostrador. */
    fun harinaMostrador(debeHaber: Map<String, Long>, contado: Map<String, Long>): Map<String, Long> =
        contado.mapValues { (debeHaber[it.key] ?: 0) - it.value }.filterValues { it > 0 }

    fun mostradorGramos(
        sobranteInicial: Long,
        producido: Long,
        cargado: Long,
        devuelto: Long,
        sobranteFinal: Long,
        merma: Long,
    ): Long = sobranteInicial + producido - cargado + devuelto - sobranteFinal - merma

    fun dineroEsperado(fondo: Long, ventaMostrador: Long, cobrosEnCaja: Long, gastos: Long): Long =
        fondo + ventaMostrador + cobrosEnCaja - gastos

    fun diferenciaCaja(contado: Long, esperado: Long): Long = contado - esperado

    fun consumo(existenciaInicial: Long, entradas: Long, existenciaFinal: Long): Long =
        existenciaInicial + entradas - existenciaFinal

    /** Kilos de tortilla que salieron del insumo consumido. */
    fun produccion(consumoGramos: Long, rendimiento: Long): Long =
        consumoGramos * rendimiento / 1000

    /** Gramos de tortilla por kg de insumo, a partir de lo que da un bulto. */
    fun rendimientoPorBulto(tortillaGramos: Long, pesoBulto: Long): Long =
        if (pesoBulto <= 0) 0 else (tortillaGramos * 1000 + pesoBulto / 2) / pesoBulto

    fun cuadreRuta(cargado: Long, entregado: Long, devuelto: Long, merma: Long): Long =
        cargado - entregado - devuelto - merma

    fun cuadreEfectivo(cobradoEfectivo: Long, entregadoEnCaja: Long, gastosDeRuta: Long = 0): Long =
        cobradoEfectivo - gastosDeRuta - entregadoEnCaja

    /** [pagosConfirmados] no incluye transferencias ni depósitos por verificar. */
    fun saldoTienda(anterior: Long, entregas: Long, devoluciones: Long, pagosConfirmados: Long): Long =
        anterior + entregas - devoluciones - pagosConfirmados
}
