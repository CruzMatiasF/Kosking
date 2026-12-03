package com.kosking.app.empleado

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.google.firebase.auth.FirebaseAuth
import com.kosking.app.util.CrashLogger
import com.kosking.app.datos.EmpleadoRepository
import com.kosking.app.datos.IEmpleadoRepository
import com.kosking.app.datos.IProductoRepository
import com.kosking.app.datos.IUsuarioRepository
import com.kosking.app.datos.ProductoRepository
import com.kosking.app.datos.UsuarioRepository
import com.kosking.app.modelo.Empleado
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.kosking.app.util.UiEvent

data class PendingMigracion(
    val uid: String,
    val localId: String,
    val cantidadProductos: Int,
)

@OptIn(ExperimentalCoroutinesApi::class)
class EmpleadoViewModel(
    private val empleadoRepo: IEmpleadoRepository = EmpleadoRepository,
    private val usuarioRepo: IUsuarioRepository = UsuarioRepository,
    private val productoRepo: IProductoRepository = ProductoRepository,
) : ViewModel() {

    private val auth = FirebaseAuth.getInstance()

    private val _uiEvents = Channel<UiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<UiEvent> = _uiEvents.receiveAsFlow()
    private val _cargando = MutableStateFlow(false)
    val cargando: StateFlow<Boolean> = _cargando

    private val _pendingMigracion = MutableStateFlow<PendingMigracion?>(null)
    val pendingMigracion: StateFlow<PendingMigracion?> = _pendingMigracion

    private val _localId = MutableStateFlow("")
    val localId: StateFlow<String> = _localId

    private val _nombreLocal = MutableStateFlow("")
    val nombreLocal: StateFlow<String> = _nombreLocal

    private val _nombreEmpleado = MutableStateFlow("")
    val nombreEmpleado: StateFlow<String> = _nombreEmpleado

    val tieneSession: StateFlow<Boolean> = _localId
        .map { it.isNotBlank() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _uid = MutableStateFlow("")

    val puedeVerDeuda: StateFlow<Boolean> = combine(_uid, _localId) { uid, localId ->
        Pair(uid, localId)
    }.flatMapLatest { (uid, localId) ->
        if (uid.isNotBlank() && localId.isNotBlank())
            empleadoRepo.empleadoFlowPorUid(uid, localId).map { it?.puedeVerDeuda ?: false }
        else flowOf(false)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private var vinculacionJob: Job? = null
    private var desvinculandoYo = false

    private val authListener = FirebaseAuth.AuthStateListener { fa ->
        val user = fa.currentUser
        if (user != null && !user.isAnonymous) {
            viewModelScope.launch { cargarEmpleoDeFirestore(user.uid) }
            escucharVinculacion(user.uid)
        } else {
            vinculacionJob?.cancel()
            vinculacionJob = null
            _uid.value = ""
            _localId.value = ""
            _nombreLocal.value = ""
            _nombreEmpleado.value = ""
        }
    }

    private fun escucharVinculacion(uid: String) {
        vinculacionJob?.cancel()
        vinculacionJob = viewModelScope.launch {
            usuarioRepo.empleadoLocalIdFlow(uid).collect { remoteLocalId ->
                // Si el dueño nos desvinculó remotamente, limpiar estado
                if (remoteLocalId.isBlank() && _localId.value.isNotBlank() && !desvinculandoYo) {
                    _localId.value = ""
                    _nombreLocal.value = ""
                    _nombreEmpleado.value = ""
                    _uiEvents.trySend(UiEvent.Snackbar("Te desvincularon del local"))
                }
            }
        }
    }

    init {
        auth.addAuthStateListener(authListener)
    }

    override fun onCleared() {
        auth.removeAuthStateListener(authListener)
        vinculacionJob?.cancel()
        super.onCleared()
    }

    private suspend fun cargarEmpleoDeFirestore(uid: String) {
        try {
            _uid.value = uid
            val empleo = usuarioRepo.obtenerEmpleoDeUsuario(uid)
            if (empleo != null) {
                _localId.value = empleo.first
                _nombreLocal.value = empleo.second
            }
            val usuario = usuarioRepo.obtenerUsuario(uid)
            _nombreEmpleado.value = usuario?.nombre ?: auth.currentUser?.displayName ?: ""
        } catch (e: Exception) { CrashLogger.log(e, "cargarEmpleoDeFirestore") }
    }

    fun verificarCodigo(codigo: String, onExito: () -> Unit) {
        viewModelScope.launch {
            _cargando.value = true
            try {
                val user = auth.currentUser
                if (user == null || user.isAnonymous) {
                    _uiEvents.trySend(UiEvent.Snackbar("Necesitás iniciar sesión para ser empleado"))
                    return@launch
                }
                val uid = user.uid

                val empleoExistente = usuarioRepo.obtenerEmpleoDeUsuario(uid)
                if (empleoExistente != null) {
                    _uiEvents.trySend(UiEvent.Snackbar("Ya estás vinculado a un local. Desvincularte primero desde Perfil"))
                    return@launch
                }

                val resultado = empleadoRepo.verificarCodigoEmpleado(codigo)
                if (resultado == null) {
                    _uiEvents.trySend(UiEvent.Snackbar("Código incorrecto o ya usado"))
                    return@launch
                }
                val (localId, codigoDocId, nombreLocal) = resultado

                val usuario = usuarioRepo.obtenerUsuario(uid)
                val nombreEmpleado = listOf(usuario?.nombre, user.displayName)
                    .firstOrNull { !it.isNullOrBlank() } ?: "Empleado"

                empleadoRepo.vincularEmpleado(
                    uid = uid,
                    localId = localId,
                    codigoDocId = codigoDocId,
                    nombre = nombreEmpleado,
                    nombreLocal = nombreLocal,
                )

                _localId.value = localId
                _nombreLocal.value = nombreLocal
                _nombreEmpleado.value = nombreEmpleado

                val cantPersonales = try { productoRepo.contarProductosPersonales(uid) } catch (_: Exception) { 0 }
                if (cantPersonales > 0) {
                    _pendingMigracion.value = PendingMigracion(uid, localId, cantPersonales)
                }

                onExito()
            } catch (e: Exception) {
                CrashLogger.log(e, "verificarCodigo empleado")
                _uiEvents.trySend(UiEvent.Snackbar("No se pudo verificar el código. Intentá de nuevo"))
            } finally {
                _cargando.value = false
            }
        }
    }

    /** Solo limpia el rol de empleado — NO cierra la cuenta Firebase. */
    fun cerrarSesion() {
        _pendingMigracion.value = null
        viewModelScope.launch {
            desvinculandoYo = true
            try {
                val uid = auth.currentUser?.uid
                val localId = _localId.value
                if (uid != null && localId.isNotBlank()) {
                    empleadoRepo.eliminarEmpleadoPorUid(uid, localId)
                } else if (uid != null) {
                    usuarioRepo.limpiarEmpleoEnUsuario(uid)
                }
            } catch (e: Exception) { CrashLogger.log(e, "cerrarSesion") }
            finally {
                desvinculandoYo = false
            }
            _localId.value = ""
            _nombreLocal.value = ""
            _nombreEmpleado.value = ""
        }
    }

    /** Cierra la cuenta completa de Firebase. Solo llamar desde "Cerrar sesión" en TabMas. */
    fun cerrarCuenta() {
        cerrarSesion()
        viewModelScope.launch { auth.signOut() }
    }

    fun actualizarMiNombre(nombre: String) {
        viewModelScope.launch {
            try {
                val uid = auth.currentUser?.uid ?: return@launch
                empleadoRepo.actualizarNombreEmpleadoPorUid(uid, _localId.value, nombre)
                _nombreEmpleado.value = nombre
            } catch (e: Exception) {
                CrashLogger.log(e, "actualizarMiNombre")
                _uiEvents.trySend(UiEvent.Snackbar("No se pudo actualizar el nombre"))
            }
        }
    }

    fun desvincularme(onExito: () -> Unit) {
        viewModelScope.launch {
            _cargando.value = true
            desvinculandoYo = true
            try {
                val uid = auth.currentUser?.uid ?: return@launch
                val localId = _localId.value
                empleadoRepo.eliminarEmpleadoPorUid(uid, localId)
                _localId.value = ""
                _nombreLocal.value = ""
                _nombreEmpleado.value = ""
                onExito()
            } catch (e: Exception) {
                CrashLogger.log(e, "desvincularme")
                _uiEvents.trySend(UiEvent.Snackbar("No se pudo desvincular"))
            } finally {
                desvinculandoYo = false
                _cargando.value = false
            }
        }
    }

    fun confirmarMigracion() {
        val pending = _pendingMigracion.value ?: return
        _pendingMigracion.value = null
        viewModelScope.launch {
            try {
                val migrados = productoRepo.migrarProductosUsuario(pending.uid, pending.localId)
                if (migrados > 0) {
                    _uiEvents.trySend(UiEvent.Snackbar("Se importaron $migrados producto${if (migrados == 1) "" else "s"} al local"))
                }
            } catch (e: Exception) {
                CrashLogger.log(e, "confirmarMigracion")
                _uiEvents.trySend(UiEvent.Snackbar("No se pudieron importar los productos"))
            }
        }
    }

    fun descartarProductosPersonales() {
        val pending = _pendingMigracion.value ?: return
        _pendingMigracion.value = null
        viewModelScope.launch {
            try {
                productoRepo.eliminarProductosPersonales(pending.uid)
            } catch (e: Exception) {
                CrashLogger.log(e, "descartarProductosPersonales")
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { EmpleadoViewModel() }
        }
    }
}
