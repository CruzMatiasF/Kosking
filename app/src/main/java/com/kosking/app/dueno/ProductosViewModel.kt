package com.kosking.app.dueno

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.kosking.app.util.CrashLogger
import com.kosking.app.datos.ILocalRepository
import com.kosking.app.datos.IProductoRepository
import com.kosking.app.datos.IUsuarioRepository
import com.kosking.app.datos.LocalIdRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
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

@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class ProductosViewModel @Inject constructor(
    private val localRepo: ILocalRepository,
    private val productoRepo: IProductoRepository,
    private val usuarioRepo: IUsuarioRepository,
    private val localIdRepo: LocalIdRepository,
) : ViewModel() {

    private val auth = FirebaseAuth.getInstance()

    private val _productosListos = MutableStateFlow(false)
    val productosListos: StateFlow<Boolean> = _productosListos

    private val _uiEvents = Channel<UiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<UiEvent> = _uiEvents.receiveAsFlow()

    private val _cargando = MutableStateFlow(false)
    val cargando: StateFlow<Boolean> = _cargando

    val localData: StateFlow<Local?> = localIdRepo.localId
        .flatMapLatest { id ->
            if (id.isNotBlank()) localRepo.localFlow(id) else flowOf(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val productos: StateFlow<List<Producto>> = localIdRepo.localId
        .flatMapLatest { id ->
            val effectiveId = id.ifBlank { auth.currentUser?.uid ?: "" }
            if (effectiveId.isNotBlank()) productoRepo.productosFlow(effectiveId) else flowOf(emptyList())
        }
        .map { lista ->
            _productosListos.value = true
            lista.sortedByDescending { it.vecesUsado }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var syncProductosHecho = false
    private var categoriasInicializadas = false

    init {
        viewModelScope.launch {
            localData.first { it != null }?.let { local ->
                if (!categoriasInicializadas && local.categorias.isEmpty()) {
                    categoriasInicializadas = true
                    val predefinidas = listOf(
                        "Bebidas con gas", "Agua y jugos", "Lácteos", "Fiambres y quesos",
                        "Panadería", "Golosinas", "Snacks", "Cigarrillos",
                        "Limpieza", "Higiene personal", "Enlatados", "Cereales y galletitas",
                        "Congelados", "Otros"
                    ).map { CategoriaLocal(it) }
                    try { localRepo.actualizarLocal(local.copy(categorias = predefinidas)) }
                    catch (e: Exception) { CrashLogger.log(e, "inicializarCategorias") }
                }
            }
        }
        if (!syncProductosHecho) viewModelScope.launch {
            val lista = withTimeoutOrNull(10_000L) { productos.first { it.isNotEmpty() } }
            if (!syncProductosHecho && lista != null) {
                syncProductosHecho = true
                launch(Dispatchers.Default) {
                    try { productoRepo.syncProductosGlobales(lista.map { it.nombre }) }
                    catch (e: Exception) { CrashLogger.log(e, "syncProductosGlobales") }
                }
            }
        }
    }

    suspend fun buscarProductosGlobales(query: String): List<String> =
        productoRepo.buscarProductosGlobales(query)

    private suspend fun resolverLocalId(): String? {
        val existing = localIdRepo.localId.value
        if (existing.isNotBlank()) return existing
        val uid = auth.currentUser?.uid ?: run { _uiEvents.trySend(UiEvent.Snackbar("Sesión no válida. Cerrá y volvé a abrir la app.")); return null }
        val usuario = try { usuarioRepo.obtenerUsuario(uid) } catch (_: Exception) { null }
        if (usuario?.localId?.isNotBlank() == true) {
            localIdRepo.set(usuario.localId)
            return usuario.localId
        }
        return uid
    }

    fun guardarProducto(nombre: String, precio: Double, productoId: String?, categoria: String = "", imagenUri: Uri? = null, codigoBarras: String = "", detalle: String = "", unidadVenta: String = "", onExito: () -> Unit = {}, onError: () -> Unit = {}) {
        viewModelScope.launch {
            _cargando.value = true
            try {
                val localId = resolverLocalId() ?: return@launch
                val targetId = productoId ?: productoRepo.nuevoProductoId()
                val imagenUrl: String? = when {
                    imagenUri == Uri.EMPTY -> ""
                    imagenUri != null -> try { productoRepo.subirImagenProducto(localId, targetId, imagenUri) }
                        catch (e: Exception) { CrashLogger.log(e, "subirImagenProducto"); null }
                    else -> null
                }
                if (productoId != null) {
                    productoRepo.editarProducto(productoId, nombre, precio, categoria, imagenUrl, codigoBarras, detalle, unidadVenta)
                } else {
                    productoRepo.upsertProducto(localId, nombre, precio, categoria, imagenUrl ?: "", targetId, codigoBarras, detalle, unidadVenta)
                    try { productoRepo.upsertProductoGlobal(nombre) }
                    catch (e: Exception) { CrashLogger.log(e, "upsertProductoGlobal") }
                }
                onExito()
            } catch (e: Exception) {
                CrashLogger.log(e, "guardarProducto")
                _uiEvents.trySend(UiEvent.Snackbar("No se pudo guardar el producto"))
                onError()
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
                localRepo.actualizarLocal(local.copy(categorias = lista))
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
                localRepo.actualizarLocal(local.copy(categorias = local.categorias.filter { it.nombre != nombre }))
            } catch (e: Exception) {
                CrashLogger.log(e, "eliminarCategoria")
                _uiEvents.trySend(UiEvent.Snackbar("No se pudo eliminar la categoría"))
            }
        }
    }

    fun eliminarProducto(producto: Producto) {
        viewModelScope.launch {
            try {
                productoRepo.eliminarProducto(producto.id)
            } catch (e: Exception) {
                CrashLogger.log(e, "eliminarProducto")
                _uiEvents.trySend(UiEvent.Snackbar("No se pudo eliminar el producto"))
            }
        }
    }

}
