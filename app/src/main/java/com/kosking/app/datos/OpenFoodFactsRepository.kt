package com.kosking.app.datos

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ProductoExterno(
    val nombre: String,
    val marca: String = "",
    val codigoBarras: String = "",
    val imagenUrl: String = "",
    val detalle: String = ""
)

object OpenFoodFactsRepository {

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    suspend fun buscarPorCodigo(codigo: String): ProductoExterno? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("https://world.openfoodfacts.org/api/v0/product/$codigo.json")
                .build()
            val response = client.newCall(request).execute().use { it.body?.string() } ?: return@withContext null
            val json = JSONObject(response)
            if (json.optInt("status", 0) != 1) return@withContext null
            val product = json.optJSONObject("product") ?: return@withContext null
            val nombre = product.optString("product_name")
                .ifBlank { product.optString("product_name_es") }
                .ifBlank { product.optString("generic_name") }
                .ifBlank { return@withContext null }
            val marca = product.optString("brands").split(",").firstOrNull()?.trim() ?: ""
            val imagen = product.optString("image_front_small_url")
                .ifBlank { product.optString("image_url") }
            val quantity = product.optString("quantity").trim()
            val detalle = if (quantity.isNotBlank()) quantity else extraerTamano(nombre)
            val nombreFinal = combinarMarcaNombre(nombre, marca)
            ProductoExterno(
                nombre = nombreFinal,
                marca = marca,
                codigoBarras = codigo,
                imagenUrl = imagen,
                detalle = detalle
            )
        } catch (_: Exception) {
            null
        }
    }

    suspend fun buscarPorTexto(query: String): List<ProductoExterno> = withContext(Dispatchers.IO) {
        if (query.length < 3) return@withContext emptyList()
        try {
            val q = java.net.URLEncoder.encode(query.trim(), "UTF-8")
            val request = Request.Builder()
                .url("https://world.openfoodfacts.org/cgi/search.pl?search_terms=$q&json=1&page_size=5&fields=product_name,product_name_es,generic_name,brands,quantity,code,_id")
                .build()
            val response = client.newCall(request).execute().use { it.body?.string() } ?: return@withContext emptyList()
            val json = JSONObject(response)
            val products = json.optJSONArray("products") ?: return@withContext emptyList()
            val resultados = mutableListOf<ProductoExterno>()
            for (i in 0 until products.length()) {
                val p = products.optJSONObject(i) ?: continue
                val nombre = p.optString("product_name_es")
                    .ifBlank { p.optString("product_name") }
                    .ifBlank { p.optString("generic_name") }
                if (nombre.isBlank()) continue
                val marca = p.optString("brands").split(",").firstOrNull()?.trim() ?: ""
                val detalle = p.optString("quantity").trim()
                val codigo = p.optString("code").ifBlank { p.optString("_id") }
                resultados.add(
                    ProductoExterno(
                        nombre = combinarMarcaNombre(nombre, marca),
                        marca = marca,
                        codigoBarras = codigo,
                        detalle = detalle
                    )
                )
            }
            resultados
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun extraerTamano(nombre: String): String {
        val regex = Regex("""(\d+[\.,]?\d*)\s*(ml|ML|l|L|g|G|kg|KG|gr|GR|cc|CC|oz|OZ)\b""")
        return regex.find(nombre)?.value?.trim() ?: ""
    }

    private fun combinarMarcaNombre(nombre: String, marca: String): String {
        val nombreCapitalizado = nombre.replaceFirstChar { it.uppercaseChar() }
        if (marca.isBlank()) return nombreCapitalizado
        if (nombreCapitalizado.contains(marca, ignoreCase = true)) return nombreCapitalizado
        return "${marca.replaceFirstChar { it.uppercaseChar() }} $nombreCapitalizado"
    }
}
