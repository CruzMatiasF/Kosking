package com.kosking.app.local

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kosking.app.datos.OpenFoodFactsRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class LocalViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = ProductoLocalRepository(app)

    val productos: StateFlow<List<ProductoLocal>> =
        repo.observarProductos()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val _cargando = MutableStateFlow(false)
    val cargando: StateFlow<Boolean> = _cargando

    // Resultado del último escaneo/búsqueda (nombre de OpenFoodFacts, si encontró)
    private val _productoEscaneado = MutableStateFlow<ProductoEscaneado?>(null)
    val productoEscaneado: StateFlow<ProductoEscaneado?> = _productoEscaneado

    fun guardarProducto(nombre: String, precio: Double, codigoBarras: String = "", detalle: String = "") {
        if (nombre.isBlank() || precio <= 0) return
        viewModelScope.launch {
            repo.guardar(ProductoLocal(nombre = nombre.trim(), precio = precio, codigoBarras = codigoBarras, detalle = detalle))
        }
    }

    fun actualizarProducto(producto: ProductoLocal, nombre: String, precio: Double, detalle: String = "") {
        viewModelScope.launch {
            repo.actualizar(producto.copy(nombre = nombre.trim(), precio = precio, detalle = detalle))
        }
    }

    fun eliminarProducto(producto: ProductoLocal) {
        viewModelScope.launch { repo.eliminar(producto) }
    }

    fun buscarPorCodigo(codigo: String, onResultado: (ProductoLocal?) -> Unit) {
        viewModelScope.launch {
            val local = repo.buscarPorCodigo(codigo)
            if (local != null) {
                onResultado(local)
                return@launch
            }
            // No está en catálogo local → buscar en OpenFoodFacts
            _cargando.value = true
            try {
                val ofResult = OpenFoodFactsRepository.buscarPorCodigo(codigo)
                val nombre = ofResult?.nombre?.takeIf { it.isNotBlank() }
                _productoEscaneado.value = ProductoEscaneado(
                    codigoBarras = codigo,
                    nombreSugerido = nombre,
                    enCatalogoLocal = false
                )
                onResultado(null)
            } catch (_: Exception) {
                _productoEscaneado.value = ProductoEscaneado(codigoBarras = codigo, nombreSugerido = null, enCatalogoLocal = false)
                onResultado(null)
            } finally {
                _cargando.value = false
            }
        }
    }

    fun limpiarEscaneado() { _productoEscaneado.value = null }
    fun clearError() { _error.value = null }

    suspend fun obtenerTodosParaSync(): List<ProductoLocal> = repo.obtenerTodos()
    suspend fun eliminarTodosLocal() = repo.eliminarTodos()
}

data class ProductoEscaneado(
    val codigoBarras: String,
    val nombreSugerido: String?,
    val enCatalogoLocal: Boolean
)
