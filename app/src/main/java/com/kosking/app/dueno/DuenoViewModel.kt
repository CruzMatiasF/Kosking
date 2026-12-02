package com.kosking.app.dueno

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import com.kosking.app.util.CrashLogger
import com.kosking.app.datos.ClienteRepository
import com.kosking.app.datos.EmpleadoRepository
import com.kosking.app.datos.IClienteRepository
import com.kosking.app.datos.IEmpleadoRepository
import com.kosking.app.datos.ILocalRepository
import com.kosking.app.datos.IMovimientoRepository
import com.kosking.app.datos.IProductoRepository
import com.kosking.app.datos.IUsuarioRepository
import com.kosking.app.datos.LocalRepository
import com.kosking.app.datos.MovimientoRepository
import com.kosking.app.datos.ProductoRepository
import com.kosking.app.datos.UsuarioRepository
import com.kosking.app.modelo.Cliente
import com.kosking.app.modelo.Empleado
import com.kosking.app.modelo.Local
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
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch
import com.kosking.app.util.UiEvent

@OptIn(ExperimentalCoroutinesApi::class)
class DuenoViewModel(
    private val clienteRepo: IClienteRepository = ClienteRepository,
    private val empleadoRepo: IEmpleadoRepository = EmpleadoRepository,
    private val localRepo: ILocalRepository = LocalRepository,
    private val movimientoRepo: IMovimientoRepository = MovimientoRepository,
    private val usuarioRepo: IUsuarioRepository = UsuarioRepository,
    private val productoRepo: IProductoRepository = ProductoRepository,
) : ViewModel() {

    private val auth = FirebaseAuth.getInstance()

    private val _uiEvents = Channel<UiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<UiEvent> = _uiEvents.receiveAsFlow()
    private val _cargando = MutableStateFlow(false)
    val cargando: StateFlow<Boolean> = _cargando

    private val _cargandoInicial = MutableStateFlow(true)
    val cargandoInicial: StateFlow<Boolean> = _cargandoInicial

    private val _localId = MutableStateFlow("")
    val localId: StateFlow<String> = _localId

    private val _nombreLocal = MutableStateFlow("")
    val nombreLocal: StateFlow<String> = _nombreLocal

    val localData: StateFlow<Local?> = _localId
        .flatMapLatest { id ->
            if (id.isNotBlank()) localRepo.localFlow(id) else flowOf(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _nombreDueno = MutableStateFlow("")

    fun cargarDatosSiNecesario(uid: String) {
        if (_localId.value.isNotBlank()) return
        viewModelScope.launch {
            val usuario = try { usuarioRepo.obtenerUsuario(uid) } catch (_: Exception) { null }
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
            val local = localRepo.obtenerLocal(usuario.localId)
            _nombreLocal.value = local?.nombre ?: ""
            withTimeoutOrNull(8_000) {
                val a = async { clienteRepo.clientesFlow(usuario.localId).first() }
                val b = async { movimientoRepo.movimientosLocalFlow(usuario.localId).first() }
                a.await(); b.await()
            }
            _cargandoInicial.value = false
        } else {
            _cargandoInicial.value = false
        }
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
                    tipo = tipo, direccion = direccion)
                val db = FirebaseFirestore.getInstance()
                val batch = db.batch()
                batch.set(db.collection("locales").document(localId), local)
                batch.set(
                    db.collection("usuarios").document(uid),
                    mapOf("localId" to localId),
                    SetOptions.merge()
                )
                batch.commit().await()
                try { productoRepo.migrarProductosUsuario(uid, localId) } catch (_: Exception) {}
                _localId.value = localId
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
        horarios: Map<String, com.kosking.app.modelo.HorarioDia>,
        onExito: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _cargando.value = true
            try {
                val local = localData.value?.copy(
                    nombre = nombre,
                    direccion = direccion,
                    telefono = telefono,
                    horarios = horarios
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

    val clientes: StateFlow<List<Cliente>> = _localId
        .flatMapLatest { id ->
            if (id.isNotBlank()) clienteRepo.clientesFlow(id) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    companion object {
        const val LIMITE_CLIENTES_GRATIS = 150

        val Factory = viewModelFactory {
            initializer { DuenoViewModel() }
        }
    }

    fun agregarCliente(nombre: String, telefono: String, domicilio: String, limiteCredito: Double = 0.0, deudaInicial: Double = 0.0, onExito: () -> Unit) {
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
                        anotadoPorNombre = _nombreDueno.value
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

    fun eliminarCliente(cliente: Cliente, onExito: () -> Unit) {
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

    fun inicializarDesdeEmpleado(localId: String, nombreEmpleado: String = "") {
        if (_localId.value.isBlank()) {
            _localId.value = localId
        }
        if (nombreEmpleado.isNotBlank()) {
            _nombreDueno.value = nombreEmpleado
        }
    }

    val totalDeuda: StateFlow<Double> = clientes
        .map { lista -> lista.sumOf { it.deudaTotal } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val sobreLimite: StateFlow<List<Cliente>> = clientes
        .map { lista -> lista.filter { it.limiteCredito > 0 && it.deudaTotal > it.limiteCredito } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val empleados: StateFlow<List<Empleado>> = _localId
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

    fun generarCodigoEmpleado(onExito: (String) -> Unit) {
        viewModelScope.launch {
            _cargando.value = true
            try {
                val localId = resolverLocalId() ?: return@launch
                if (_nombreLocal.value.isBlank()) {
                    val local = localRepo.obtenerLocal(localId)
                    _nombreLocal.value = local?.nombre ?: ""
                }
                val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
                val codigo = (1..6).map { chars.random() }.joinToString("")
                empleadoRepo.guardarCodigoEmpleado(localId, _nombreLocal.value, codigo)
                onExito(codigo)
            } catch (e: Exception) {
                CrashLogger.log(e, "generarCodigoEmpleado")
                _uiEvents.trySend(UiEvent.Snackbar("No se pudo generar el código"))
            } finally {
                _cargando.value = false
            }
        }
    }

    private suspend fun resolverLocalId(): String? {
        val existing = _localId.value
        if (existing.isNotBlank()) return existing
        val uid = auth.currentUser?.uid ?: run { _uiEvents.trySend(UiEvent.Snackbar("Sesión no válida. Cerrá y volvé a abrir la app.")); return null }
        val usuario = try { usuarioRepo.obtenerUsuario(uid) } catch (_: Exception) { null }
        if (usuario?.localId?.isNotBlank() == true) {
            _localId.value = usuario.localId
            return usuario.localId
        }
        _uiEvents.trySend(UiEvent.Snackbar("No se encontró el local. Cerrá y volvé a abrir la app."))
        return null
    }

    val tieneSession: StateFlow<Boolean> = _localId
        .map { it.isNotBlank() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun cerrarSesion() {
        _localId.value = ""
        _nombreLocal.value = ""
        _nombreDueno.value = ""
    }
}
