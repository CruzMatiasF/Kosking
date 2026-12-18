package com.kosking.app.navegacion

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.kosking.app.datos.SesionState
import com.kosking.app.datos.IUsuarioRepository
import com.kosking.app.datos.UsuarioRepository
import com.kosking.app.dueno.LocalViewModel
import com.kosking.app.empleado.EmpleadoViewModel
import com.kosking.app.util.CrashLogger
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class SesionViewModel(
    private val localVm: LocalViewModel,
    private val empleadoVm: EmpleadoViewModel,
    private val usuarioRepo: IUsuarioRepository = UsuarioRepository,
) : ViewModel() {

    private val auth = FirebaseAuth.getInstance()

    private val _authUser = MutableStateFlow(
        auth.currentUser?.takeIf { !it.isAnonymous }
    )

    private val _nombreUsuario = MutableStateFlow("")
    val nombreUsuario: StateFlow<String> = _nombreUsuario

    val sesion: StateFlow<SesionState> = _authUser
        .flatMapLatest { user ->
            if (user == null) flowOf(SesionState.SinCuenta)
            else combine(
                combine(
                    _nombreUsuario,
                    localVm.localId,
                    combine(localVm.cargandoInicial, localVm.errorCarga) { c, e -> c to e }
                ) { n, d, estado -> Triple(n, d, estado) },
                empleadoVm.tieneSession,
                empleadoVm.localId,
                empleadoVm.puedeVerDeuda,
                empleadoVm.cargandoEmpleo,
            ) { (nombre, duenoLocalId, estadoCarga), esEmpleado, empleadoLocalId, puedeVerDeuda, cargandoEmpleo ->
                val (cargando, errorCarga) = estadoCarga
                when {
                    cargando || cargandoEmpleo -> SesionState.Cargando
                    errorCarga && duenoLocalId.isBlank() -> SesionState.ErrorCarga
                    esEmpleado && empleadoLocalId.isNotBlank() ->
                        SesionState.Empleado(nombre, empleadoLocalId, puedeVerDeuda)
                    duenoLocalId.isNotBlank() -> SesionState.Dueno(nombre, duenoLocalId)
                    else -> SesionState.SinRol(nombre)
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SesionState.Cargando)

    private val authListener = FirebaseAuth.AuthStateListener { fa ->
        _authUser.value = fa.currentUser?.takeIf { !it.isAnonymous }
    }

    init {
        auth.addAuthStateListener(authListener)

        viewModelScope.launch {
            _authUser.collect { user ->
                if (user != null) {
                    try {
                        val u = usuarioRepo.obtenerUsuario(user.uid)
                        _nombreUsuario.value = u?.nombre ?: user.displayName ?: ""
                    } catch (e: Exception) {
                        CrashLogger.log(e, "obtenerNombreUsuario")
                    }
                    localVm.cargarDatosSiNecesario(user.uid)
                } else {
                    _nombreUsuario.value = ""
                    localVm.cerrarSesion()
                }
            }
        }

        viewModelScope.launch {
            combine(
                empleadoVm.tieneSession,
                empleadoVm.localId,
                empleadoVm.nombreEmpleado
            ) { tiene, localId, nombre -> Triple(tiene, localId, nombre) }
                .collect { (tiene, localId, nombre) ->
                    if (tiene && localId.isNotBlank()) {
                        localVm.inicializarDesdeEmpleado(localId, nombre)
                    }
                }
        }
    }

    override fun onCleared() {
        auth.removeAuthStateListener(authListener)
        super.onCleared()
    }

    class Factory(
        private val localVm: LocalViewModel,
        private val empleadoVm: EmpleadoViewModel
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SesionViewModel(localVm, empleadoVm) as T
    }
}
