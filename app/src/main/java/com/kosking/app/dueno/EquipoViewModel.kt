package com.kosking.app.dueno

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kosking.app.util.CrashLogger
import com.kosking.app.datos.CodigoEnUsoException
import com.kosking.app.datos.IEmpleadoRepository
import com.kosking.app.datos.ILocalRepository
import com.kosking.app.datos.LocalIdRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import com.kosking.app.modelo.Empleado
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.kosking.app.util.UiEvent

@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class EquipoViewModel @Inject constructor(
    private val empleadoRepo: IEmpleadoRepository,
    private val localRepo: ILocalRepository,
    private val localIdRepo: LocalIdRepository,
) : ViewModel() {

    private val _uiEvents = Channel<UiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<UiEvent> = _uiEvents.receiveAsFlow()

    private val _cargando = MutableStateFlow(false)
    val cargando: StateFlow<Boolean> = _cargando

    val localId: StateFlow<String> = localIdRepo.localId

    private val _nombreLocal = MutableStateFlow("")
    val nombreLocal: StateFlow<String> = _nombreLocal

    fun inicializar(localId: String, nombreLocal: String = "") {
        if (nombreLocal.isNotBlank()) _nombreLocal.value = nombreLocal
    }

    val empleados: StateFlow<List<Empleado>> = localIdRepo.localId
        .flatMapLatest { id ->
            if (id.isNotBlank()) empleadoRepo.empleadosFlow(id) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun eliminarEmpleado(empleado: Empleado) {
        viewModelScope.launch {
            try {
                empleadoRepo.desvincularEmpleado(empleado)
            } catch (e: Exception) {
                CrashLogger.log(e, "eliminarEmpleado")
                _uiEvents.trySend(UiEvent.Snackbar("No se pudo eliminar el empleado"))
            }
        }
    }

    fun actualizarPermisoVerDeuda(empleadoId: String, puede: Boolean) {
        viewModelScope.launch {
            try {
                empleadoRepo.actualizarCampoEmpleado(empleadoId, "puedeVerDeuda", puede)
            } catch (e: Exception) {
                CrashLogger.log(e, "actualizarPermisoVerDeuda")
            }
        }
    }

    fun generarCodigoEmpleado(localId: String, nombreLocal: String, onExito: (String) -> Unit) {
        viewModelScope.launch {
            _cargando.value = true
            try {
                val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
                var codigo: String? = null
                repeat(5) {
                    if (codigo != null) return@repeat
                    val candidato = (1..6).map { chars.random() }.joinToString("")
                    try {
                        empleadoRepo.guardarCodigoEmpleado(localId, nombreLocal, candidato)
                        codigo = candidato
                    } catch (_: CodigoEnUsoException) { /* se genera otro */ }
                }
                val generado = codigo ?: error("No se pudo generar un código libre")
                onExito(generado)
            } catch (e: Exception) {
                CrashLogger.log(e, "generarCodigoEmpleado")
                _uiEvents.trySend(UiEvent.Snackbar("No se pudo generar el código"))
            } finally {
                _cargando.value = false
            }
        }
    }

}
