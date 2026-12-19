package com.kosking.app.dueno

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.kosking.app.util.CrashLogger
import com.kosking.app.datos.IMovimientoRepository
import com.kosking.app.datos.IProductoRepository
import com.kosking.app.datos.LocalIdRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import com.kosking.app.modelo.ItemAnotado
import com.kosking.app.modelo.Movimiento
import com.kosking.app.modelo.Producto
import com.kosking.app.datos.IClienteRepository
import com.kosking.app.modelo.TipoMovimiento
import com.kosking.app.modelo.Venta
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import com.kosking.app.util.UiEvent
import java.util.Calendar

@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class MovimientosViewModel @Inject constructor(
    private val movimientoRepo: IMovimientoRepository,
    private val productoRepo: IProductoRepository,
    private val localIdRepo: LocalIdRepository,
    private val clienteRepo: IClienteRepository,
) : ViewModel() {

    private val auth = FirebaseAuth.getInstance()

    private val _nombreDueno = MutableStateFlow("")

    /** El catálogo del local lo administra el dueño: un empleado usa los productos existentes pero no agrega nuevos. */
    private var esEmpleado = false

    fun inicializar(localId: String, nombreDueno: String = "", esEmpleado: Boolean = false) {
        if (nombreDueno.isNotBlank()) _nombreDueno.value = nombreDueno
        this.esEmpleado = esEmpleado
    }

    private val _uiEvents = Channel<UiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<UiEvent> = _uiEvents.receiveAsFlow()

    private val _cargando = MutableStateFlow(false)
    val cargando: StateFlow<Boolean> = _cargando

    val movimientosLocal: StateFlow<List<Movimiento>> = localIdRepo.localId
        .flatMapLatest { id ->
            if (id.isNotBlank()) movimientoRepo.movimientosLocalFlow(id) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val ventasLocal: StateFlow<List<Venta>> = localIdRepo.localId
        .flatMapLatest { id ->
            if (id.isNotBlank()) movimientoRepo.ventasLocalFlow(id) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val ventasHoy: StateFlow<Double> = ventasLocal
        .map { ventas ->
            val inicioDia = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            ventasDesde(ventas, inicioDia)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    private val _detalleClienteId = MutableStateFlow("")
    private val _detalleLoaded = MutableStateFlow(false)
    val detalleLoaded: StateFlow<Boolean> = _detalleLoaded.asStateFlow()

    val movimientosDetalle: StateFlow<List<Movimiento>> = _detalleClienteId
        .flatMapLatest { id ->
            if (id.isNotBlank()) movimientoRepo.movimientosClienteFlow(localIdRepo.localId.value, id)
            else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun seleccionarCliente(clienteId: String) {
        _detalleLoaded.value = false
        if (_detalleClienteId.value == clienteId) _detalleClienteId.value = ""
        _detalleClienteId.value = clienteId
        viewModelScope.launch {
            try {
                withTimeoutOrNull(8_000) {
                    movimientoRepo.movimientosClienteFlow(localIdRepo.localId.value, clienteId).first()
                }
                if (_detalleClienteId.value != clienteId) return@launch
                _detalleLoaded.value = true
            } catch (e: Exception) {
                CrashLogger.log(e, "seleccionarCliente")
                if (_detalleClienteId.value == clienteId) _detalleLoaded.value = true
            }
        }
    }

    private val _movimientoSeleccionado = MutableStateFlow<Movimiento?>(null)
    val movimientoSeleccionado: StateFlow<Movimiento?> = _movimientoSeleccionado.asStateFlow()

    fun seleccionarMovimiento(id: String) {
        val enCache = movimientosLocal.value.find { it.id == id }
            ?: movimientosDetalle.value.find { it.id == id }
        _movimientoSeleccionado.value = enCache
        if (enCache == null) {
            viewModelScope.launch {
                try {
                    val mov = movimientoRepo.obtenerMovimiento(id)
                    _movimientoSeleccionado.value = mov
                    if (mov == null) _uiEvents.trySend(UiEvent.Snackbar("No se encontró el movimiento"))
                } catch (e: Exception) {
                    CrashLogger.log(e, "seleccionarMovimiento")
                    _uiEvents.trySend(UiEvent.Snackbar("No se pudo cargar el movimiento"))
                }
            }
        }
    }

    fun registrarVenta(
        items: List<ItemAnotado>,
        productos: List<Producto>,
        onExito: () -> Unit,
        onError: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _cargando.value = true
            try {
                val uid = auth.currentUser?.uid ?: run { onError(); return@launch }
                val localId = localIdRepo.localId.value.ifBlank { run { _uiEvents.trySend(UiEvent.Snackbar("Tu cuenta todavía no tiene un local. Creá uno o unite con un código.")); onError(); return@launch } }
                val total = items.sumOf { it.precio * it.cantidad }
                val venta = Venta(
                    localId = localId,
                    items = items.map { if (it.gramos > 0) "${it.nombre} ${it.gramos}g" else "${it.nombre} x${it.cantidad}" },
                    total = total,
                    registradoPorUid = uid,
                    registradoPorNombre = _nombreDueno.value
                )
                movimientoRepo.registrarVenta(venta)
                productoRepo.upsertProductosBatch(
                    localId,
                    items.map { Triple(it.nombre, it.precio * it.cantidad, it.cantidad) },
                    productos,
                    crearNuevos = !esEmpleado
                )
                onExito()
            } catch (e: Exception) {
                CrashLogger.log(e, "registrarVenta")
                _uiEvents.trySend(UiEvent.Snackbar("No se pudo registrar la venta"))
                onError()
            } finally {
                _cargando.value = false
            }
        }
    }

    fun agregarMovimientos(
        clienteId: String,
        items: List<Triple<String, Double, Int>>,
        tipo: String,
        productos: List<Producto>,
        onExito: () -> Unit,
        onError: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _cargando.value = true
            try {
                val uid = auth.currentUser?.uid ?: run { onError(); return@launch }
                val localId = localIdRepo.localId.value.ifBlank { run { _uiEvents.trySend(UiEvent.Snackbar("Tu cuenta todavía no tiene un local. Creá uno o unite con un código.")); onError(); return@launch } }
                // Un cliente en pausa (fuera del cupo gratis) se ve y se cobra, pero no se le anota fiado.
                if (tipo == TipoMovimiento.CARGO.valor && clienteRepo.estaPausado(clienteId)) {
                    _uiEvents.trySend(UiEvent.Snackbar("Este cliente está en pausa. Pasá a Premium para volver a anotarle fiado."))
                    onError()
                    return@launch
                }
                val grupoId = java.util.UUID.randomUUID().toString()
                val movs = items.map { (producto, monto, cantidad) ->
                    Movimiento(
                        localId = localId,
                        clienteId = clienteId,
                        tipo = tipo,
                        producto = producto,
                        monto = monto,
                        cantidad = cantidad,
                        anotadoPorUid = uid,
                        anotadoPorNombre = _nombreDueno.value,
                        grupoId = grupoId
                    )
                }
                movimientoRepo.agregarMovimientos(movs)
                productoRepo.upsertProductosBatch(localId, items, productos, crearNuevos = !esEmpleado)
                onExito()
            } catch (e: Exception) {
                CrashLogger.log(e, "agregarMovimientos")
                _uiEvents.trySend(UiEvent.Snackbar("No se pudo guardar"))
                onError()
            } finally {
                _cargando.value = false
            }
        }
    }

    fun anularMovimiento(movimientoId: String, clienteId: String, monto: Double, tipo: TipoMovimiento, motivo: String, onExito: () -> Unit = {}) {
        viewModelScope.launch {
            _cargando.value = true
            try {
                movimientoRepo.anularMovimiento(movimientoId, clienteId, monto, tipo, motivo)
                if (_movimientoSeleccionado.value?.id == movimientoId) {
                    _movimientoSeleccionado.value = _movimientoSeleccionado.value?.copy(anulado = true, motivoAnulacion = motivo)
                }
                onExito()
            } catch (e: Exception) {
                CrashLogger.log(e, "anularMovimiento")
                _uiEvents.trySend(UiEvent.Snackbar("No se pudo anular el movimiento"))
            } finally {
                _cargando.value = false
            }
        }
    }

    fun corregirMontoMovimiento(movimientoId: String, clienteId: String, montoViejo: Double, montoNuevo: Double, tipo: TipoMovimiento, onExito: () -> Unit = {}) {
        viewModelScope.launch {
            _cargando.value = true
            try {
                movimientoRepo.corregirMontoMovimiento(movimientoId, clienteId, montoViejo, montoNuevo, tipo)
                if (_movimientoSeleccionado.value?.id == movimientoId) {
                    _movimientoSeleccionado.value = _movimientoSeleccionado.value?.copy(monto = montoNuevo)
                }
                onExito()
            } catch (e: Exception) {
                CrashLogger.log(e, "corregirMontoMovimiento")
                _uiEvents.trySend(UiEvent.Snackbar("No se pudo corregir el monto"))
            } finally {
                _cargando.value = false
            }
        }
    }

    fun marcarDisputado(movimientoId: String, disputado: Boolean) {
        viewModelScope.launch {
            try {
                movimientoRepo.marcarDisputado(movimientoId, disputado)
                if (_movimientoSeleccionado.value?.id == movimientoId) {
                    _movimientoSeleccionado.value = _movimientoSeleccionado.value?.copy(disputado = disputado)
                }
            } catch (e: Exception) {
                CrashLogger.log(e, "marcarDisputado")
                _uiEvents.trySend(UiEvent.Snackbar("No se pudo actualizar el movimiento"))
            }
        }
    }

}
