package mx.tortilleria.app.core.datos

import mx.tortilleria.app.core.modelo.CategoriaGasto
import mx.tortilleria.app.core.modelo.Gasto
import mx.tortilleria.app.core.modelo.QuienGasta
import org.json.JSONArray
import org.json.JSONObject

/** Los gastos se guardan igual en la tortillería y en el molino. */
fun List<Gasto>.aJson(): String {
    val lista = JSONArray()
    forEach {
        lista.put(
            JSONObject()
                .put("categoria", it.categoria.name).put("centavos", it.centavos)
                .put("nota", it.nota).put("fecha", it.fecha).put("quien", it.quien.name)
                .put("deCaja", it.deCaja).put("anterior", it.anterior)
                .put("quienPago", it.quienPago).put("aQuien", it.aQuien).put("foto", it.foto),
        )
    }
    return lista.toString()
}

fun gastosDeJson(texto: String): List<Gasto> {
    val lista = JSONArray(texto)
    return List(lista.length()) { i ->
        val o = lista.getJSONObject(i)
        Gasto(
            CategoriaGasto.valueOf(o.getString("categoria")), o.getLong("centavos"),
            o.getString("nota"), o.getString("fecha"), QuienGasta.valueOf(o.getString("quien")),
            o.getBoolean("deCaja"), o.getBoolean("anterior"),
            o.optString("quienPago"), o.optString("aQuien"), o.optString("foto"),
        )
    }
}
