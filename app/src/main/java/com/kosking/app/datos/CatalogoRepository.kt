package com.kosking.app.datos

import android.content.Context
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import org.json.JSONArray

data class ItemCatalogo(val nombre: String, val categoria: String, val codigoBarras: String = "")

object CatalogoRepository {

    private val db = FirebaseFirestore.getInstance()
    private var migradoEnEstaSession = false
    private var cacheJson: List<ItemCatalogo>? = null

    suspend fun buscarPorCodigo(codigo: String): ItemCatalogo? {
        if (codigo.isBlank()) return null
        return try {
            val snap = db.collection("catalogo_base").document(codigo).get().await()
            if (snap.exists()) {
                val nombre = snap.getString("nombre") ?: return null
                ItemCatalogo(
                    nombre = nombre,
                    categoria = snap.getString("categoria") ?: "",
                    codigoBarras = codigo
                )
            } else null
        } catch (_: Exception) { null }
    }

    suspend fun buscar(context: Context, query: String): List<ItemCatalogo> {
        if (query.isBlank()) return emptyList()
        val q = normalizar(query)
        return try {
            val snap = db.collection("catalogo_base")
                .whereGreaterThanOrEqualTo("nombreNormalizado", q)
                .whereLessThanOrEqualTo("nombreNormalizado", q + "")
                .limit(10)
                .get().await()
            val deFirestore = snap.documents.mapNotNull { doc ->
                val nombre = doc.getString("nombre") ?: return@mapNotNull null
                ItemCatalogo(
                    nombre = nombre,
                    categoria = doc.getString("categoria") ?: "",
                    codigoBarras = doc.getString("codigoBarras") ?: ""
                )
            }
            if (deFirestore.isNotEmpty()) deFirestore else buscarEnJson(context, q)
        } catch (e: Exception) {
            buscarEnJson(context, q)
        }
    }

    suspend fun guardarEnCatalogoBase(nombre: String, categoria: String, codigoBarras: String) {
        if (nombre.length < 3) return
        try {
            val nombreNorm = normalizar(nombre)
            val docId = if (codigoBarras.isNotBlank()) codigoBarras
                        else nombreNorm.replace(" ", "_").filter { it.isLetterOrDigit() || it == '_' }
            val ref = db.collection("catalogo_base").document(docId)
            val snap = ref.get().await()
            if (snap.exists()) return
            val data = mutableMapOf(
                "nombre" to nombre.trim(),
                "nombreNormalizado" to nombreNorm,
                "categoria" to categoria.trim(),
                "fuente" to "usuario"
            )
            if (codigoBarras.isNotBlank()) data["codigoBarras"] = codigoBarras
            ref.set(data).await()
        } catch (_: Exception) {}
    }

    suspend fun migrarSiVacio(context: Context) {
        if (migradoEnEstaSession) return
        migradoEnEstaSession = true
        try {
            val muestra = db.collection("catalogo_base").limit(1).get().await()
            if (!muestra.isEmpty && muestra.documents.first().getString("nombreNormalizado") != null) return
            val items = cargarDelJson(context)
            if (items.isEmpty()) return
            items.chunked(500).forEach { lote ->
                val batch = db.batch()
                lote.forEach { item ->
                    val id = normalizar(item.nombre)
                        .replace(" ", "_").filter { it.isLetterOrDigit() || it == '_' }
                    val ref = db.collection("catalogo_base").document(id)
                    batch.set(ref, mapOf(
                        "nombre" to item.nombre,
                        "nombreNormalizado" to normalizar(item.nombre),
                        "categoria" to item.categoria
                    ))
                }
                batch.commit().await()
            }
        } catch (_: Exception) {}
    }

    fun normalizar(texto: String): String =
        texto.trim().lowercase()
            .replace('á', 'a').replace('é', 'e').replace('í', 'i')
            .replace('ó', 'o').replace('ú', 'u').replace('ü', 'u').replace('ñ', 'n')

    private suspend fun buscarEnJson(context: Context, query: String): List<ItemCatalogo> {
        val catalogo = cacheJson ?: cargarDelJson(context).also { cacheJson = it }
        return catalogo.filter { item ->
            normalizar(item.nombre).split(" ").any { it.startsWith(query) }
        }.take(10)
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
