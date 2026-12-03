package com.kosking.app.dueno

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.google.firebase.auth.FirebaseAuth
import com.kosking.app.util.CrashLogger
import com.kosking.app.datos.ClienteRepository
import com.kosking.app.datos.IClienteRepository
import com.kosking.app.datos.IMovimientoRepository
import com.kosking.app.datos.MovimientoRepository
import com.kosking.app.modelo.Cliente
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

@OptIn(ExperimentalCoroutinesApi::class)
class ClientesViewModel(
    private val clienteRepo: IClienteRepository = ClienteRepository,
    private val movimientoRepo: IMovimientoRepository = MovimientoRepository,
) : ViewModel() {

    private val auth = FirebaseAuth.getInstance()

    private val _uiEvents = Channel<UiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<UiEvent> = _uiEvents.receiveAsFlow()

    private val _cargando = MutableStateFlow(false)
    val cargando: StateFlow<Boolean> = _cargando

    private val _localId = MutableStateFlow("")
    private val _nombreUsuario = MutableStateFlow("")

    fun inicializar(localId: String, nombreUsuario: String = "") {
        if (localId.isNotBlank()) _localId.value = localId
        if (nombreUsuario.isNotBlank()) _nombreUsuario.value = nombreUsuario
    }

    val clientes: StateFlow<List<Cliente>> = _localId
        .flatMapLatest { id ->
            if (id.isNotBlank()) clienteRepo.clientesFlow(id) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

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
        onExito: () -> Unit
    ) {
        viewModelScope.launch {
            _cargando.value = true
            try {
                if (clientes.value.size >= LIMITE_CLIENTES_GRATIS) {
                    _uiEvents.trySend(UiEvent.Snackbar("Límite de $LIMITE_CLIENTES_GRATIS clientes alcanzado."))
                    return@launch
                }
                val cliente = Cliente(
                    localId = _localId.value,
                    nombre = nombre,
                    telefono = telefono,
                    domicilio = domicilio,
                    limiteCredito = limiteCredito
                )
                val clienteId = clienteRepo.agregarCliente(cliente)
                if (deudaInicial > 0) {
                    val uid = auth.currentUser?.uid ?: ""
                    val mov = Movimiento(
                        localId = _localId.value,
                        clienteId = clienteId,
                        tipo = "cargo",
                        producto = "Deuda inicial",
                        monto = deudaInicial,
                        cantidad = 1,
                        anotadoPorUid = uid,
                        anotadoPorNombre = _nombreUsuario.value
                    )
                    movimientoRepo.agregarMovimientos(listOf(mov))
                }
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
                clienteRepo.eliminarCliente(cliente.id)
                onExito()
            } catch (e: Exception) {
                CrashLogger.log(e, "eliminarCliente")
                _uiEvents.trySend(UiEvent.Snackbar("No se pudo eliminar el cliente"))
            } finally {
                _cargando.value = false
            }
        }
    }

    companion object {
        const val LIMITE_CLIENTES_GRATIS = 150

        val Factory = viewModelFactory {
            initializer { ClientesViewModel() }
        }
    }
}
