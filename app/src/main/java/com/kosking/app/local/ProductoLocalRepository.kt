package com.kosking.app.local

import android.content.Context
import kotlinx.coroutines.flow.Flow

class ProductoLocalRepository(context: Context) {
    private val dao = KoskingDatabase.getInstance(context).productoLocalDao()

    fun observarProductos(): Flow<List<ProductoLocal>> = dao.observarTodos()
    suspend fun obtenerTodos(): List<ProductoLocal> = dao.obtenerTodos()
    suspend fun buscarPorCodigo(codigo: String): ProductoLocal? = dao.buscarPorCodigo(codigo)
    suspend fun buscarPorNombre(query: String): List<ProductoLocal> = dao.buscarPorNombre(query)
    suspend fun guardar(producto: ProductoLocal): Long = dao.insertar(producto)
    suspend fun actualizar(producto: ProductoLocal) = dao.actualizar(producto)
    suspend fun eliminar(producto: ProductoLocal) = dao.eliminar(producto)
    suspend fun contarProductos(): Int = dao.contarProductos()
    suspend fun eliminarTodos() = dao.eliminarTodos()
}
