package com.kosking.app.dueno

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.kosking.app.util.CrashLogger
import com.kosking.app.datos.IClienteRepository
import com.kosking.app.datos.IMovimientoRepository
import com.kosking.app.datos.LocalIdRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import com.kosking.app.modelo.Cliente
import com.kosking.app.modelo.LIMITE_CLIENTES_GRATIS
import com.kosking.app.modelo.Movimiento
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
class ClientesViewModel @Inject constructor(
    private val clienteRepo: IClienteRepository,
    private val movimientoRepo: IMovimientoRepository,
    private val localIdRepo: LocalIdRepository,
) : ViewModel() {

    private val auth = FirebaseAuth.getInstance()

    private val _uiEvents = Channel<UiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<UiEvent> = _uiEvents.receiveAsFlow()

    private val _cargando = MutableStateFlow(false)
    val cargando: StateFlow<Boolean> = _cargando

    private val _nombreUsuario = MutableStateFlow("")

    fun inicializar(localId: String, nombreUsuario: String = "") {
        if (nombreUsuario.isNotBlank()) _nombreUsuario.value = nombreUsuario
    }

    val clientes: StateFlow<List<Cliente>> = localIdRepo.localId
        .flatMapLatest { id ->
            if (id.isNotBlank()) clienteRepo.clientesFlow(id) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Clientes con fiado habilitado (los que cuentan para el límite del plan gratis). */
    val activos: StateFlow<List<Cliente>> = clientes
        .map { lista -> lista.filter { !it.pausado } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * El kiosco eligió estos clientes para seguir fiando en el plan gratis:
     * el resto queda en pausa (se ve y se cobra, pero no se le anota más).
     */
    fun elegirClientesActivos(idsElegidos: Set<String>, onExito: () -> Unit = {}) {
        if (idsElegidos.size > LIMITE_CLIENTES_GRATIS) return
        viewModelScope.launch {
            _cargando.value = true
            try {
                val todos = clientes.value
                clienteRepo.establecerPausados(todos.filter { it.id !in idsElegidos && !it.pausado }.map { it.id }, true)
                clienteRepo.establecerPausados(todos.filter { it.id in idsElegidos && it.pausado }.map { it.id }, false)
                com.kosking.app.util.KoskingAnalytics.clientesElegidos()
                onExito()
            } catch (e: Exception) {
                CrashLogger.log(e, "elegirClientesActivos")
                _uiEvents.trySend(UiEvent.Snackbar("No se pudo guardar tu elección. Intentá de nuevo."))
            } finally {
                _cargando.value = false
            }
        }
    }

    /** Con plan Premium o prueba activa no hay límite: se reactivan todos los clientes en pausa. */
    fun reactivarPausados() {
        val pausados = clientes.value.filter { it.pausado }.map { it.id }
        if (pausados.isEmpty()) return
        viewModelScope.launch {
            try { clienteRepo.establecerPausados(pausados, false) }
            catch (e: Exception) { CrashLogger.log(e, "reactivarPausados") }
        }
    }

    val totalDeuda: StateFlow<Double> = clientes
        .map { lista -> lista.sumOf { it.deudaTotal } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val sobreLimite: StateFlow<List<Cliente>> = clientes
        .map { lista -> lista.filter { it.limiteCredito > 0 && it.deudaTotal > it.limiteCredito } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun agregarCliente(
        nombre: String,
        telefono: String,
        domicilio: String,
        limiteCredito: Double = 0.0,
        deudaInicial: Double = 0.0,
        puedeUsarFeaturesPremium: Boolean = false,
        onExito: () -> Unit
    ) {
        if (!puedeUsarFeaturesPremium && activos.value.size >= LIMITE_CLIENTES_GRATIS) {
            _uiEvents.trySend(UiEvent.LimiteClientesAlcanzado)
            return
        }
        viewModelScope.launch {
            _cargando.value = true
            try {
                val cliente = Cliente(
                    localId = localIdRepo.localId.value,
                    nombre = nombre,
                    telefono = telefono,
                    domicilio = domicilio,
                    limiteCredito = limiteCredito
                )
                val clienteId = clienteRepo.agregarCliente(cliente)
                if (deudaInicial > 0) {
                    val uid = auth.currentUser?.uid ?: ""
                    val mov = Movimiento(
                        localId = localIdRepo.localId.value,
                        clienteId = clienteId,
                        tipo = com.kosking.app.modelo.TipoMovimiento.CARGO.valor,
                        producto = "Deuda inicial",
                        monto = deudaInicial,
                        cantidad = 1,
                        anotadoPorUid = uid,
                        anotadoPorNombre = _nombreUsuario.value
                    )
                    movimientoRepo.agregarMovimientos(listOf(mov))
                }
                com.kosking.app.util.KoskingAnalytics.clienteAgregado()
                onExito()
            } catch (e: Exception) {
                CrashLogger.log(e, "agregarCliente")
                _uiEvents.trySend(UiEvent.Snackbar("No se pudo agregar el cliente"))
            } finally {
                _cargando.value = false
            }
        }
    }

    fun actualizarCliente(cliente: Cliente) {
        viewModelScope.launch {
            try { clienteRepo.actualizarCliente(cliente) }
            catch (e: Exception) { CrashLogger.log(e, "actualizarCliente") }
        }
    }

    fun eliminarCliente(cliente: Cliente, onExito: () -> Unit = {}) {
        viewModelScope.launch {
            _cargando.value = true
            try {
                val tieneMov = clienteRepo.tieneMovimientos(cliente.id)
                if (tieneMov) {
                    _uiEvents.trySend(UiEvent.Snackbar("No se puede eliminar: el cliente tiene movimientos registrados"))
                    return@launch
                }
                clienteRepo.eliminarCliente(cliente.id, localIdRepo.localId.value)
                onExito()
            } catch (e: Exception) {
                CrashLogger.log(e, "eliminarCliente")
                _uiEvents.trySend(UiEvent.Snackbar("No se pudo eliminar el cliente"))
            } finally {
                _cargando.value = false
            }
        }
    }

}
