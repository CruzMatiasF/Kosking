package com.kosking.app.datos

import android.content.Context
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import org.json.JSONArray

data class ItemCatalogo(val nombre: String, val categoria: String, val codigoBarras: String = "")

object CatalogoRepository {

    private val db = FirebaseFirestore.getInstance()
    private var cache: List<ItemCatalogo>? = null
    private var migradoEnEstaSession = false

    suspend fun buscar(context: Context, query: String): List<ItemCatalogo> {
        if (query.isBlank()) return emptyList()
        val catalogo = cache ?: cargarDeFirestore(context).also { cache = it }
        val q = query.trim().lowercase()
        return catalogo.filter { item ->
            item.nombre.lowercase().split(" ").any { it.startsWith(q) }
        }.take(8)
    }

    suspend fun migrarSiVacio(context: Context) {
        if (migradoEnEstaSession) return
        val snap = db.collection("catalogo_base").limit(1).get().await()
        if (!snap.isEmpty) { migradoEnEstaSession = true; return }
        val items = cargarDelJson(context)
        if (items.isEmpty()) return
        items.chunked(500).forEach { lote ->
            val batch = db.batch()
            lote.forEach { item ->
                val id = item.nombre.trim().lowercase()
                    .replace(" ", "_").filter { it.isLetterOrDigit() || it == '_' }
                val ref = db.collection("catalogo_base").document(id)
                batch.set(ref, mapOf("nombre" to item.nombre, "categoria" to item.categoria))
            }
            batch.commit().await()
        }
        migradoEnEstaSession = true
    }

    private suspend fun cargarDeFirestore(context: Context): List<ItemCatalogo> {
        return try {
            val snap = db.collection("catalogo_base")
                .orderBy("categoria")
                .limit(500)
                .get().await()
            val items = snap.documents.map {
                ItemCatalogo(
                    nombre = it.getString("nombre") ?: "",
                    categoria = it.getString("categoria") ?: "",
                    codigoBarras = it.getString("codigoBarras") ?: ""
                )
            }.filter { it.nombre.isNotBlank() }
            if (items.isEmpty()) cargarDelJson(context) else items
        } catch (e: Exception) {
            cargarDelJson(context)
        }
    }

    suspend fun guardarDesdeEscaneo(nombre: String, categoria: String, codigoBarras: String) {
        if (nombre.length < 3) return
        if (codigoBarras.isBlank()) return
        try {
            val ref = db.collection("catalogo_base").document(codigoBarras)
            val snap = ref.get().await()
            if (snap.exists()) return  // ya está, no sobreescribir
            ref.set(mapOf(
                "nombre" to nombre.trim(),
                "categoria" to categoria.trim(),
                "codigoBarras" to codigoBarras,
                "fuente" to "openfoodfacts"
            )).await()
            cache = null  // invalidar cache para que aparezca en próximas búsquedas
        } catch (_: Exception) {}
    }

    private fun cargarDelJson(context: Context): List<ItemCatalogo> {
        return try {
            val json = context.assets.open("catalogo.json").bufferedReader().readText()
            val arr = JSONArray(json)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                ItemCatalogo(
                    nombre = obj.getString("nombre"),
                    categoria = obj.optString("categoria", "")
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }
}
