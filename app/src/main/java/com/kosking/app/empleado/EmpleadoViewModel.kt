package com.kosking.app.empleado

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.kosking.app.util.CrashLogger
import com.kosking.app.datos.IEmpleadoRepository
import com.kosking.app.datos.IUsuarioRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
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

@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class EmpleadoViewModel @Inject constructor(
    private val empleadoRepo: IEmpleadoRepository,
    private val usuarioRepo: IUsuarioRepository,
) : ViewModel() {

    private val auth = FirebaseAuth.getInstance()

    private val _uiEvents = Channel<UiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<UiEvent> = _uiEvents.receiveAsFlow()
    private val _cargando = MutableStateFlow(false)
    val cargando: StateFlow<Boolean> = _cargando

    private val _localId = MutableStateFlow("")
    val localId: StateFlow<String> = _localId

    private val _nombreLocal = MutableStateFlow("")
    val nombreLocal: StateFlow<String> = _nombreLocal

    private val _nombreEmpleado = MutableStateFlow("")
    val nombreEmpleado: StateFlow<String> = _nombreEmpleado

    private val _cargandoEmpleo = MutableStateFlow(auth.currentUser?.let { !it.isAnonymous } ?: false)
    val cargandoEmpleo: StateFlow<Boolean> = _cargandoEmpleo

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
    private var intentosFallidos = 0
    private var bloqueadoHasta = 0L

    private val authListener = FirebaseAuth.AuthStateListener { fa ->
        val user = fa.currentUser
        if (user != null && !user.isAnonymous) {
            _cargandoEmpleo.value = true
            viewModelScope.launch { cargarEmpleoDeFirestore(user.uid) }
            escucharVinculacion(user.uid)
        } else {
            _cargandoEmpleo.value = false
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
        finally { _cargandoEmpleo.value = false }
    }

    fun verificarCodigo(codigo: String, onExito: () -> Unit) {
        viewModelScope.launch {
            _cargando.value = true
            try {
                val ahora = System.currentTimeMillis()
                if (ahora < bloqueadoHasta) {
                    val restanteMin = ((bloqueadoHasta - ahora) / 60000) + 1
                    _uiEvents.trySend(UiEvent.Snackbar("Demasiados intentos. Esperá $restanteMin min antes de reintentar"))
                    return@launch
                }

                val user = auth.currentUser
                if (user == null || user.isAnonymous) {
                    _uiEvents.trySend(UiEvent.Snackbar("Necesitás iniciar sesión para ser empleado"))
                    return@launch
                }
                val uid = user.uid

                val empleoExistente = usuarioRepo.obtenerEmpleoDeUsuario(uid)
                if (empleoExistente != null) {
                    _uiEvents.trySend(UiEvent.Snackbar("Ya estás en un local. Para unirte a otro, primero salí desde Perfil"))
                    return@launch
                }

                val resultado = empleadoRepo.verificarCodigoEmpleado(codigo)
                if (resultado == null) {
                    intentosFallidos++
                    if (intentosFallidos >= 3) {
                        bloqueadoHasta = System.currentTimeMillis() + 10L * 60 * 1000
                        intentosFallidos = 0
                        _uiEvents.trySend(UiEvent.Snackbar("Demasiados intentos fallidos. Esperá 10 min"))
                    } else {
                        _uiEvents.trySend(UiEvent.Snackbar("Código incorrecto o expirado (${3 - intentosFallidos} intento${if (3 - intentosFallidos == 1) "" else "s"} restante${if (3 - intentosFallidos == 1) "" else "s"})"))
                    }
                    return@launch
                }
                intentosFallidos = 0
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

    /** Cierra la cuenta de Firebase sin desvincular al empleado de su local. */
    fun cerrarCuenta() {
        auth.signOut()
    }


}
