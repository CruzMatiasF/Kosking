package com.kosking.app.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductoLocalDao {
    @Query("SELECT * FROM productos_locales ORDER BY nombre ASC")
    fun observarTodos(): Flow<List<ProductoLocal>>

    @Query("SELECT * FROM productos_locales ORDER BY nombre ASC")
    suspend fun obtenerTodos(): List<ProductoLocal>

    @Query("SELECT * FROM productos_locales WHERE codigoBarras = :codigo LIMIT 1")
    suspend fun buscarPorCodigo(codigo: String): ProductoLocal?

    @Query("SELECT * FROM productos_locales WHERE nombre LIKE '%' || :query || '%'")
    suspend fun buscarPorNombre(query: String): List<ProductoLocal>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertar(producto: ProductoLocal): Long

    @Update
    suspend fun actualizar(producto: ProductoLocal)

    @Delete
    suspend fun eliminar(producto: ProductoLocal)

    @Query("SELECT COUNT(*) FROM productos_locales")
    suspend fun contarProductos(): Int

    @Query("DELETE FROM productos_locales")
    suspend fun eliminarTodos()
}
