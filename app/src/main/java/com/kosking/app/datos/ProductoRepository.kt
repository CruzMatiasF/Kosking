package com.kosking.app.datos

import android.net.Uri
import com.google.firebase.firestore.FirebaseFirestore
import com.kosking.app.util.CrashLogger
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

    override fun productosFlow(localId: String): Flow<List<Producto>> = callbackFlow {
        val sub = db.collection("productos")
            .whereEqualTo("localId", localId)
            .addSnapshotListener { snap, error ->
                if (error != null) { CrashLogger.log(error, "productosFlow"); trySend(emptyList()); return@addSnapshotListener }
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

    override suspend fun upsertProductosBatch(localId: String, items: List<Triple<String, Double, Int>>, productosEnMemoria: List<Producto>, crearNuevos: Boolean) {
        if (items.isEmpty()) return
        val batch = db.batch()
        items.filter { it.first.isNotBlank() }.forEach { (nombre, precio, cantidad) ->
            val precioUnit = if (cantidad > 0) precio / cantidad else precio
            val existente = productosEnMemoria.firstOrNull { it.nombre.equals(nombre, ignoreCase = true) }
            if (existente != null) {
                // Productos por peso: no pisar ultimoPrecio (ya es precio/100g, no el precio del pesaje)
                // Un empleado (crearNuevos = false) solo suma al contador de uso: el precio lo maneja el dueño.
                val updates: Map<String, Any> = if (existente.esPorPeso || !crearNuevos)
                    mapOf("vecesUsado" to FieldValue.increment(1))
                else
                    mapOf("ultimoPrecio" to precioUnit, "vecesUsado" to FieldValue.increment(1))
                batch.set(
                    db.collection("productos").document(existente.id),
                    updates,
                    SetOptions.merge()
                )
            } else if (crearNuevos) {
                val ref = db.collection("productos").document()
                batch.set(ref, Producto(id = ref.id, localId = localId, nombre = nombre, ultimoPrecio = precioUnit, vecesUsado = 1))
            }
        }
        batch.commit().await()
    }

    override suspend fun upsertProducto(localId: String, nombre: String, precio: Double, categoria: String, imagenUrl: String, productoId: String?, codigoBarras: String, detalle: String, unidadVenta: String) {
        if (nombre.isBlank()) return
        val ref = if (productoId != null) db.collection("productos").document(productoId)
                  else db.collection("productos").document()
        ref.set(
            Producto(id = ref.id, localId = localId, nombre = nombre, ultimoPrecio = precio, vecesUsado = 1, categoria = categoria, imagenUrl = imagenUrl, codigoBarras = codigoBarras, detalle = detalle, unidadVenta = unidadVenta)
        ).await()
    }

    override suspend fun editarProducto(productoId: String, nombre: String, precio: Double, categoria: String, imagenUrl: String?, codigoBarras: String, detalle: String, unidadVenta: String) {
        // El código de barras se guarda siempre: si el dueño lo borró en el formulario, tiene que quedar vacío.
        val updates = mutableMapOf<String, Any>("nombre" to nombre, "ultimoPrecio" to precio, "categoria" to categoria, "detalle" to detalle, "unidadVenta" to unidadVenta, "codigoBarras" to codigoBarras)
        if (imagenUrl != null) updates["imagenUrl"] = imagenUrl
        db.collection("productos").document(productoId).update(updates).await()
    }

    override suspend fun eliminarProducto(productoId: String) {
        db.collection("productos").document(productoId).delete().await()
    }


}
