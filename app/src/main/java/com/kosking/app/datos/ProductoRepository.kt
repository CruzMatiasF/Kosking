package com.kosking.app.datos

import android.net.Uri
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import com.google.firebase.storage.FirebaseStorage
import com.kosking.app.modelo.Producto
import com.kosking.app.modelo.esPorPeso
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

object ProductoRepository : IProductoRepository {

    private val db = FirebaseFirestore.getInstance()
    private var cacheGlobal: List<String>? = null

    override fun productosFlow(localId: String): Flow<List<Producto>> = callbackFlow {
        val sub = db.collection("productos")
            .whereEqualTo("localId", localId)
            .addSnapshotListener { snap, error ->
                if (error != null) return@addSnapshotListener
                trySend(snap?.toObjects(Producto::class.java) ?: emptyList())
            }
        awaitClose { sub.remove() }
    }

    override fun nuevoProductoId(): String = db.collection("productos").document().id

    override suspend fun subirImagenProducto(localId: String, productoId: String, uri: Uri): String {
        val ref = FirebaseStorage.getInstance()
            .reference.child("locales/$localId/productos/$productoId.jpg")
        ref.putFile(uri).await()
        return ref.downloadUrl.await().toString()
    }

    override suspend fun upsertProductosBatch(localId: String, items: List<Triple<String, Double, Int>>, productosEnMemoria: List<Producto>) {
        if (items.isEmpty()) return
        val batch = db.batch()
        items.filter { it.first.isNotBlank() }.forEach { (nombre, precio, cantidad) ->
            val precioUnit = if (cantidad > 0) precio / cantidad else precio
            val existente = productosEnMemoria.firstOrNull { it.nombre.equals(nombre, ignoreCase = true) }
            if (existente != null) {
                // Productos por peso: no pisar ultimoPrecio (ya es precio/100g, no el precio del pesaje)
                val updates: Map<String, Any> = if (existente.esPorPeso)
                    mapOf("vecesUsado" to FieldValue.increment(1))
                else
                    mapOf("ultimoPrecio" to precioUnit, "vecesUsado" to FieldValue.increment(1))
                batch.set(
                    db.collection("productos").document(existente.id),
                    updates,
                    SetOptions.merge()
                )
            } else {
                val ref = db.collection("productos").document()
                batch.set(ref, Producto(id = ref.id, localId = localId, nombre = nombre, ultimoPrecio = precioUnit, vecesUsado = 1))
            }
        }
        batch.commit().await()
    }

    override suspend fun upsertProducto(localId: String, nombre: String, precio: Double, categoria: String, imagenUrl: String, productoId: String?, codigoBarras: String, detalle: String, unidadVenta: String) {
        if (nombre.isBlank()) return
        val snap = db.collection("productos")
            .whereEqualTo("localId", localId)
            .whereEqualTo("nombre", nombre)
            .limit(1)
            .get().await()
        if (snap.isEmpty) {
            val ref = if (productoId != null) db.collection("productos").document(productoId)
                      else db.collection("productos").document()
            ref.set(Producto(id = ref.id, localId = localId, nombre = nombre, ultimoPrecio = precio, vecesUsado = 1, categoria = categoria, imagenUrl = imagenUrl, codigoBarras = codigoBarras, detalle = detalle, unidadVenta = unidadVenta)).await()
        } else {
            val updates = mutableMapOf<String, Any>(
                "ultimoPrecio" to precio,
                "vecesUsado" to FieldValue.increment(1),
                "detalle" to detalle,
                "unidadVenta" to unidadVenta
            )
            if (categoria.isNotBlank()) updates["categoria"] = categoria
            if (imagenUrl.isNotBlank()) updates["imagenUrl"] = imagenUrl
            if (codigoBarras.isNotBlank()) updates["codigoBarras"] = codigoBarras
            snap.documents.first().reference.update(updates).await()
        }
    }

    override suspend fun editarProducto(productoId: String, nombre: String, precio: Double, categoria: String, imagenUrl: String?, codigoBarras: String, detalle: String, unidadVenta: String) {
        val updates = mutableMapOf<String, Any>("nombre" to nombre, "ultimoPrecio" to precio, "categoria" to categoria, "detalle" to detalle, "unidadVenta" to unidadVenta)
        if (imagenUrl != null) updates["imagenUrl"] = imagenUrl
        if (codigoBarras.isNotBlank()) updates["codigoBarras"] = codigoBarras
        db.collection("productos").document(productoId).update(updates).await()
    }

    override suspend fun eliminarProducto(productoId: String) {
        db.collection("productos").document(productoId).delete().await()
    }

    override suspend fun migrarProductosUsuario(uid: String, nuevoLocalId: String): Int {
        val personalSnap = db.collection("productos").whereEqualTo("localId", uid).get().await()
        if (personalSnap.isEmpty) return 0
        val localSnap = db.collection("productos").whereEqualTo("localId", nuevoLocalId).get().await()
        val nombresExistentes = localSnap.documents.mapNotNull { it.getString("nombre")?.lowercase() }.toSet()
        val batch = db.batch()
        var migrados = 0
        personalSnap.documents.forEach { doc ->
            val nombre = doc.getString("nombre")?.lowercase() ?: ""
            if (nombre.isNotBlank() && nombre !in nombresExistentes) {
                batch.update(doc.reference, "localId", nuevoLocalId)
                migrados++
            } else {
                batch.delete(doc.reference)
            }
        }
        batch.commit().await()
        return migrados
    }

    override suspend fun contarProductosPersonales(uid: String): Int {
        val snap = db.collection("productos").whereEqualTo("localId", uid).get().await()
        return snap.size()
    }

    override suspend fun eliminarProductosPersonales(uid: String) {
        val snap = db.collection("productos").whereEqualTo("localId", uid).get().await()
        if (snap.isEmpty) return
        val batch = db.batch()
        snap.documents.forEach { doc -> batch.delete(doc.reference) }
        batch.commit().await()
    }

    override suspend fun buscarProductosGlobales(query: String): List<String> {
        if (query.length < 2) return emptyList()
        val catalogo = cacheGlobal ?: run {
            val snap = db.collection("productos_globales")
                .orderBy("vecesUsado", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .limit(200)
                .get().await()
            snap.documents.mapNotNull { it.getString("nombre") }.also { cacheGlobal = it }
        }
        val q = query.trim().lowercase()
        return catalogo.filter { nombre ->
            nombre.lowercase().split(" ").any { it.startsWith(q) }
        }.take(10)
    }

    override suspend fun upsertProductoGlobal(nombre: String) {
        val normalizado = normalizarNombre(nombre)
        if (normalizado.isBlank()) return
        val id = normalizado.lowercase().replace(" ", "_").filter { it.isLetterOrDigit() || it == '_' }
        db.collection("productos_globales").document(id)
            .set(mapOf("nombre" to normalizado, "tokens" to tokenizar(normalizado), "vecesUsado" to FieldValue.increment(1)), SetOptions.merge())
            .await()
        cacheGlobal = null
    }

    override suspend fun syncProductosGlobales(nombres: List<String>) {
        if (nombres.isEmpty()) return
        nombres.filter { it.isNotBlank() }
            .map { normalizarNombre(it) }
            .distinct()
            .chunked(500).forEach { lote ->
                val batch = db.batch()
                lote.forEach { normalizado ->
                    val id = normalizado.lowercase().replace(" ", "_").filter { it.isLetterOrDigit() || it == '_' }
                    batch.set(
                        db.collection("productos_globales").document(id),
                        mapOf("nombre" to normalizado, "tokens" to tokenizar(normalizado), "vecesUsado" to FieldValue.increment(1)),
                        SetOptions.merge()
                    )
                }
                batch.commit().await()
            }
    }

    private fun tokenizar(nombre: String): List<String> =
        nombre.lowercase().split(" ").filter { it.isNotBlank() }.distinct()

    private fun normalizarNombre(nombre: String): String =
        nombre.trim().lowercase().split(" ")
            .joinToString(" ") { it.replaceFirstChar { c -> c.uppercaseChar() } }
}
