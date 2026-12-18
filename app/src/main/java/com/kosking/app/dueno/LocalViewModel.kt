package com.kosking.app.dueno

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.tasks.await
import com.kosking.app.util.CrashLogger
import com.kosking.app.datos.ILocalRepository
import com.kosking.app.datos.IUsuarioRepository
import com.kosking.app.datos.LocalIdRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import com.kosking.app.modelo.Local
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.kosking.app.util.UiEvent

@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class LocalViewModel @Inject constructor(
    @param:ApplicationContext private val appContext: Context,
    private val localRepo: ILocalRepository,
    private val usuarioRepo: IUsuarioRepository,
    private val localIdRepo: LocalIdRepository,
) : ViewModel() {

    private val auth = FirebaseAuth.getInstance()

    private val _uiEvents = Channel<UiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<UiEvent> = _uiEvents.receiveAsFlow()

    private val _cargando = MutableStateFlow(false)
    val cargando: StateFlow<Boolean> = _cargando

    private val _cargandoInicial = MutableStateFlow(true)
    val cargandoInicial: StateFlow<Boolean> = _cargandoInicial

    private val _errorCarga = MutableStateFlow(false)
    val errorCarga: StateFlow<Boolean> = _errorCarga

    private val _localId = MutableStateFlow("")
    val localId: StateFlow<String> = _localId

    private val _nombreLocal = MutableStateFlow("")
    val nombreLocal: StateFlow<String> = _nombreLocal

    private val _nombreDueno = MutableStateFlow("")
    val nombreDueno: StateFlow<String> = _nombreDueno

    val localData: StateFlow<Local?> = _localId
        .flatMapLatest { id ->
            if (id.isNotBlank()) localRepo.localFlow(id) else flowOf(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val tieneSession: StateFlow<Boolean> = _localId
        .map { it.isNotBlank() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    init {
        viewModelScope.launch {
            localData.collect { local ->
                if (local != null) _nombreLocal.value = local.nombre
            }
        }
    }

    fun cargarDatosSiNecesario(uid: String) {
        if (_localId.value.isNotBlank()) return
        _cargandoInicial.value = true
        _errorCarga.value = false
        viewModelScope.launch {
            val usuario = try {
                usuarioRepo.obtenerUsuario(uid)
            } catch (e: Exception) {
                CrashLogger.log(e, "cargarDatosSiNecesario")
                _errorCarga.value = true
                _cargandoInicial.value = false
                return@launch
            }
            _nombreDueno.value = usuario?.nombre ?: ""
            if (usuario?.localId?.isNotBlank() == true) {
                cargarDatos(usuario)
            } else {
                _cargandoInicial.value = false
            }
        }
    }

    private suspend fun cargarDatos(usuario: com.kosking.app.modelo.Usuario) {
        _nombreDueno.value = usuario.nombre
        if (usuario.localId.isNotBlank()) {
            _localId.value = usuario.localId
            localIdRepo.set(usuario.localId)
        }
        _cargandoInicial.value = false
    }

    fun crearLocal(
        nombre: String,
        tipo: String = "Kiosco",
        direccion: String = "",
        onExito: () -> Unit
    ) {
        viewModelScope.launch {
            _cargando.value = true
            try {
                val uid = auth.currentUser?.uid ?: return@launch
                val localId = localRepo.nuevoLocalId()
                val local = Local(id = localId, nombre = nombre, duenoUid = uid,
                    direccion = direccion)
                val db = FirebaseFirestore.getInstance()
                val batch = db.batch()
                batch.set(db.collection("locales").document(localId), local)
                batch.set(
                    db.collection("usuarios").document(uid),
                    mapOf("localId" to localId),
                    SetOptions.merge()
                )
                batch.commit().await()
                _localId.value = localId
                localIdRepo.set(localId)
                _nombreLocal.value = nombre
                onExito()
            } catch (e: Exception) {
                CrashLogger.log(e, "crearLocal")
                _uiEvents.trySend(UiEvent.Snackbar("No se pudo crear el local"))
            } finally {
                _cargando.value = false
            }
        }
    }

    fun actualizarLocalCompleto(
        nombre: String,
        direccion: String,
        telefono: String,
        onExito: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _cargando.value = true
            try {
                val local = localData.value?.copy(
                    nombre = nombre,
                    direccion = direccion,
                    telefono = telefono,
                ) ?: return@launch
                localRepo.actualizarLocal(local)
                _nombreLocal.value = nombre
                onExito()
            } catch (e: Exception) {
                CrashLogger.log(e, "actualizarLocalCompleto")
                _uiEvents.trySend(UiEvent.Snackbar("No se pudo guardar"))
            } finally {
                _cargando.value = false
            }
        }
    }

    fun inicializarDesdeEmpleado(localId: String, nombreEmpleado: String = "") {
        if (_localId.value.isBlank()) {
            _localId.value = localId
            localIdRepo.set(localId)
        }
        if (nombreEmpleado.isNotBlank()) {
            _nombreDueno.value = nombreEmpleado
        }
    }

    fun cerrarSesion() {
        _errorCarga.value = false
        _localId.value = ""
        localIdRepo.clear()
        _nombreLocal.value = ""
        _nombreDueno.value = ""
    }

    fun iniciarTrial(onError: () -> Unit = {}) {
        viewModelScope.launch {
            val localId = resolverLocalId()
            val local = localData.value
            if (localId == null || local == null || local.trialVence != null) {
                onError()
                return@launch
            }
            try {
                val vence = com.google.firebase.Timestamp(
                    System.currentTimeMillis() / 1000 + 90L * 24 * 60 * 60, 0
                )
                FirebaseFirestore.getInstance()
                    .collection("locales").document(localId)
                    .update("trialVence", vence)
                    .await()
                com.kosking.app.util.KoskingAnalytics.trialIniciado()
            } catch (e: Exception) {
                CrashLogger.log(e, "iniciarTrial")
                _uiEvents.trySend(UiEvent.Snackbar("No se pudo activar la prueba. Intentá de nuevo."))
                onError()
            }
        }
    }

    suspend fun activarPlan(purchaseToken: String) {
        val localId = resolverLocalId() ?: error("localId no disponible")
        FirebaseFirestore.getInstance()
            .collection("locales").document(localId)
            .update("planPago", true, "purchaseToken", purchaseToken)
            .await()
        com.kosking.app.util.KoskingAnalytics.planActivado()
    }

    suspend fun resolverLocalId(): String? {
        val existing = _localId.value
        if (existing.isNotBlank()) return existing
        val uid = auth.currentUser?.uid ?: run {
            _uiEvents.trySend(UiEvent.Snackbar("Sesión no válida. Cerrá y volvé a abrir la app."))
            return null
        }
        val usuario = try { usuarioRepo.obtenerUsuario(uid) } catch (_: Exception) { null }
        if (usuario?.localId?.isNotBlank() == true) {
            _localId.value = usuario.localId
            localIdRepo.set(usuario.localId)
            return usuario.localId
        }
        _uiEvents.trySend(UiEvent.Snackbar("No se encontró el local. Cerrá y volvé a abrir la app."))
        return null
    }

}
