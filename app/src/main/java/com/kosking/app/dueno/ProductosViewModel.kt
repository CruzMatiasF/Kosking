package com.kosking.app.dueno

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.kosking.app.util.CrashLogger
import com.kosking.app.datos.LocalRepository
import com.kosking.app.datos.ProductoRepository
import com.kosking.app.datos.UsuarioRepository
import com.kosking.app.modelo.CategoriaLocal
import com.kosking.app.modelo.Local
import com.kosking.app.modelo.Producto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import com.kosking.app.util.UiEvent

@OptIn(ExperimentalCoroutinesApi::class)
class ProductosViewModel : ViewModel() {

    private val auth = FirebaseAuth.getInstance()

    private val _localId = MutableStateFlow("")
    fun setLocalId(id: String) { _localId.value = id }

    private val _uiEvents = Channel<UiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<UiEvent> = _uiEvents.receiveAsFlow()

    private val _cargando = MutableStateFlow(false)
    val cargando: StateFlow<Boolean> = _cargando

    val localData: StateFlow<Local?> = _localId
        .flatMapLatest { id ->
            if (id.isNotBlank()) LocalRepository.localFlow(id) else flowOf(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val productos: StateFlow<List<Producto>> = _localId
        .flatMapLatest { id ->
            val effectiveId = id.ifBlank { auth.currentUser?.uid ?: "" }
            if (effectiveId.isNotBlank()) ProductoRepository.productosFlow(effectiveId) else flowOf(emptyList())
        }
        .map { lista -> lista.sortedByDescending { it.vecesUsado } }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    companion object {
        private var syncProductosHecho = false
    }

    init {
        if (!syncProductosHecho) viewModelScope.launch {
            val lista = withTimeoutOrNull(10_000L) { productos.first { it.isNotEmpty() } }
            if (!syncProductosHecho && lista != null) {
                syncProductosHecho = true
                launch(Dispatchers.Default) {
                    try { ProductoRepository.syncProductosGlobales(lista.map { it.nombre }) }
                    catch (e: Exception) { CrashLogger.log(e, "syncProductosGlobales") }
                }
            }
        }
    }

    suspend fun buscarProductosGlobales(query: String): List<String> =
        ProductoRepository.buscarProductosGlobales(query)

    private suspend fun resolverLocalId(): String? {
        val existing = _localId.value
        if (existing.isNotBlank()) return existing
        val uid = auth.currentUser?.uid ?: run { _uiEvents.trySend(UiEvent.Snackbar("Sesión no válida. Cerrá y volvé a abrir la app.")); return null }
        val usuario = try { UsuarioRepository.obtenerUsuario(uid) } catch (_: Exception) { null }
        if (usuario?.localId?.isNotBlank() == true) {
            _localId.value = usuario.localId
            return usuario.localId
        }
        return uid
    }

    fun guardarProducto(nombre: String, precio: Double, productoId: String?, categoria: String = "", imagenUri: Uri? = null, codigoBarras: String = "", detalle: String = "", unidadVenta: String = "", onExito: () -> Unit = {}) {
        viewModelScope.launch {
            _cargando.value = true
            try {
                val localId = resolverLocalId() ?: return@launch
                val targetId = productoId ?: ProductoRepository.nuevoProductoId()
                val imagenUrl: String? = when {
                    imagenUri == Uri.EMPTY -> ""
                    imagenUri != null -> try { ProductoRepository.subirImagenProducto(localId, targetId, imagenUri) }
                        catch (e: Exception) { CrashLogger.log(e, "subirImagenProducto"); null }
                    else -> null
                }
                if (productoId != null) {
                    ProductoRepository.editarProducto(productoId, nombre, precio, categoria, imagenUrl, codigoBarras, detalle, unidadVenta)
                } else {
                    ProductoRepository.upsertProducto(localId, nombre, precio, categoria, imagenUrl ?: "", targetId, codigoBarras, detalle, unidadVenta)
                    try { ProductoRepository.upsertProductoGlobal(nombre) }
                    catch (e: Exception) { CrashLogger.log(e, "upsertProductoGlobal") }
                }
                onExito()
            } catch (e: Exception) {
                CrashLogger.log(e, "guardarProducto")
                _uiEvents.trySend(UiEvent.Snackbar("No se pudo guardar el producto"))
            } finally {
                _cargando.value = false
            }
        }
    }

    fun guardarCategoria(nombre: String, oldNombre: String?) {
        viewModelScope.launch {
            try {
                val local = localData.value ?: return@launch
                val lista = local.categorias.toMutableList()
                if (oldNombre != null) {
                    val idx = lista.indexOfFirst { it.nombre == oldNombre }
                    if (idx >= 0) lista[idx] = CategoriaLocal(nombre)
                    else lista.add(CategoriaLocal(nombre))
                } else {
                    if (lista.none { it.nombre.equals(nombre, ignoreCase = true) })
                        lista.add(CategoriaLocal(nombre))
                }
                LocalRepository.actualizarLocal(local.copy(categorias = lista))
            } catch (e: Exception) {
                CrashLogger.log(e, "guardarCategoria")
                _uiEvents.trySend(UiEvent.Snackbar("No se pudo guardar la categoría"))
            }
        }
    }

    fun eliminarCategoria(nombre: String) {
        viewModelScope.launch {
            try {
                val local = localData.value ?: return@launch
                LocalRepository.actualizarLocal(local.copy(categorias = local.categorias.filter { it.nombre != nombre }))
            } catch (e: Exception) {
                CrashLogger.log(e, "eliminarCategoria")
                _uiEvents.trySend(UiEvent.Snackbar("No se pudo eliminar la categoría"))
            }
        }
    }

    fun eliminarProducto(producto: Producto) {
        viewModelScope.launch {
            try {
                ProductoRepository.eliminarProducto(producto.id)
            } catch (e: Exception) {
                CrashLogger.log(e, "eliminarProducto")
                _uiEvents.trySend(UiEvent.Snackbar("No se pudo eliminar el producto"))
            }
        }
    }
}
