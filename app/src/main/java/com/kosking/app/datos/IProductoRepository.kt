package com.kosking.app.datos

import android.net.Uri
import com.kosking.app.modelo.Producto
import kotlinx.coroutines.flow.Flow

interface IProductoRepository {
    fun productosFlow(localId: String): Flow<List<Producto>>
    fun nuevoProductoId(): String
    suspend fun subirImagenProducto(localId: String, productoId: String, uri: Uri): String
    suspend fun upsertProductosBatch(localId: String, items: List<Triple<String, Double, Int>>, productosEnMemoria: List<Producto>)
    suspend fun upsertProducto(localId: String, nombre: String, precio: Double, categoria: String = "", imagenUrl: String = "", productoId: String? = null, codigoBarras: String = "", detalle: String = "", unidadVenta: String = "")
    suspend fun editarProducto(productoId: String, nombre: String, precio: Double, categoria: String = "", imagenUrl: String? = null, codigoBarras: String = "", detalle: String = "", unidadVenta: String = "")
    suspend fun eliminarProducto(productoId: String)
    suspend fun migrarProductosUsuario(uid: String, nuevoLocalId: String): Int
    suspend fun contarProductosPersonales(uid: String): Int
    suspend fun eliminarProductosPersonales(uid: String)
    suspend fun buscarProductosGlobales(query: String): List<String>
    suspend fun upsertProductoGlobal(nombre: String)
    suspend fun syncProductosGlobales(nombres: List<String>)
}
