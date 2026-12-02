package com.kosking.app.datos

import android.net.Uri
import com.kosking.app.modelo.Cliente
import com.kosking.app.modelo.Empleado
import com.kosking.app.modelo.Local
import com.kosking.app.modelo.Movimiento
import com.kosking.app.modelo.Producto
import com.kosking.app.modelo.Usuario
import com.kosking.app.modelo.Venta
import kotlinx.coroutines.flow.Flow

object FiadoRepository {

    // ── Local ────────────────────────────────────────────────────────────────
    fun nuevoLocalId() = LocalRepository.nuevoLocalId()
    suspend fun crearLocal(local: Local) = LocalRepository.crearLocal(local)
    suspend fun obtenerLocal(localId: String) = LocalRepository.obtenerLocal(localId)
    suspend fun actualizarLocal(local: Local) = LocalRepository.actualizarLocal(local)
    fun localFlow(localId: String) = LocalRepository.localFlow(localId)

    // ── Usuario ──────────────────────────────────────────────────────────────
    suspend fun guardarUsuario(usuario: Usuario) = UsuarioRepository.guardarUsuario(usuario)
    suspend fun guardarFcmToken(uid: String, token: String) = UsuarioRepository.guardarFcmToken(uid, token)
    suspend fun obtenerUsuario(uid: String) = UsuarioRepository.obtenerUsuario(uid)
    suspend fun actualizarLocalIdUsuario(uid: String, localId: String) = UsuarioRepository.actualizarLocalIdUsuario(uid, localId)
    suspend fun actualizarDatosPersonales(uid: String, nombre: String, telefono: String, dni: String) = UsuarioRepository.actualizarDatosPersonales(uid, nombre, telefono, dni)
    suspend fun guardarEmpleoEnUsuario(uid: String, localId: String, nombreLocal: String) = UsuarioRepository.guardarEmpleoEnUsuario(uid, localId, nombreLocal)
    suspend fun limpiarEmpleoEnUsuario(uid: String) = UsuarioRepository.limpiarEmpleoEnUsuario(uid)
    suspend fun obtenerEmpleoDeUsuario(uid: String) = UsuarioRepository.obtenerEmpleoDeUsuario(uid)

    // ── Clientes ─────────────────────────────────────────────────────────────
    fun clientesFlow(localId: String): Flow<List<Cliente>> = ClienteRepository.clientesFlow(localId)
    suspend fun agregarCliente(cliente: Cliente) = ClienteRepository.agregarCliente(cliente)
    suspend fun actualizarCliente(cliente: Cliente) = ClienteRepository.actualizarCliente(cliente)
    suspend fun eliminarCliente(clienteId: String) = ClienteRepository.eliminarCliente(clienteId)
    suspend fun tieneMovimientos(clienteId: String) = ClienteRepository.tieneMovimientos(clienteId)

    // ── Movimientos ──────────────────────────────────────────────────────────
    fun movimientosLocalFlow(localId: String, diasAtras: Int = 90): Flow<List<Movimiento>> = MovimientoRepository.movimientosLocalFlow(localId, diasAtras)
    suspend fun obtenerMovimiento(id: String) = MovimientoRepository.obtenerMovimiento(id)
    fun movimientosClienteFlow(clienteId: String): Flow<List<Movimiento>> = MovimientoRepository.movimientosClienteFlow(clienteId)
    suspend fun agregarMovimientos(movimientos: List<Movimiento>) = MovimientoRepository.agregarMovimientos(movimientos)
    suspend fun registrarVenta(venta: Venta) = MovimientoRepository.registrarVenta(venta)
    fun ventasLocalFlow(localId: String, diasAtras: Int = 7): Flow<List<Venta>> = MovimientoRepository.ventasLocalFlow(localId, diasAtras)
    suspend fun anularMovimiento(movimientoId: String, clienteId: String, monto: Double, tipo: String, motivo: String) = MovimientoRepository.anularMovimiento(movimientoId, clienteId, monto, tipo, motivo)
    suspend fun corregirMontoMovimiento(movimientoId: String, clienteId: String, montoViejo: Double, montoNuevo: Double, tipo: String) = MovimientoRepository.corregirMontoMovimiento(movimientoId, clienteId, montoViejo, montoNuevo, tipo)
    suspend fun marcarDisputado(movimientoId: String, disputado: Boolean) = MovimientoRepository.marcarDisputado(movimientoId, disputado)
    suspend fun recalcularDeuda(clienteId: String) = MovimientoRepository.recalcularDeuda(clienteId)

    // ── Empleados ────────────────────────────────────────────────────────────
    fun empleadoFlowPorUid(uid: String, localId: String): Flow<Empleado?> = EmpleadoRepository.empleadoFlowPorUid(uid, localId)
    fun empleadosFlow(localId: String): Flow<List<Empleado>> = EmpleadoRepository.empleadosFlow(localId)
    suspend fun agregarEmpleado(empleado: Empleado) = EmpleadoRepository.agregarEmpleado(empleado)
    suspend fun eliminarEmpleado(empleadoId: String) = EmpleadoRepository.eliminarEmpleado(empleadoId)
    suspend fun actualizarCampoEmpleado(empleadoId: String, campo: String, valor: Any) = EmpleadoRepository.actualizarCampoEmpleado(empleadoId, campo, valor)
    suspend fun verificarYUsarCodigoEmpleado(codigo: String, uid: String) = EmpleadoRepository.verificarYUsarCodigoEmpleado(codigo, uid)
    suspend fun guardarCodigoEmpleado(localId: String, nombreLocal: String, codigo: String) = EmpleadoRepository.guardarCodigoEmpleado(localId, nombreLocal, codigo)
    suspend fun actualizarNombreEmpleadoPorUid(uid: String, localId: String, nombre: String) = EmpleadoRepository.actualizarNombreEmpleadoPorUid(uid, localId, nombre)
    suspend fun eliminarEmpleadoPorUid(uid: String, localId: String) = EmpleadoRepository.eliminarEmpleadoPorUid(uid, localId)

    // ── Productos ────────────────────────────────────────────────────────────
    fun productosFlow(localId: String): Flow<List<Producto>> = ProductoRepository.productosFlow(localId)
    fun nuevoProductoId() = ProductoRepository.nuevoProductoId()
    suspend fun subirImagenProducto(localId: String, productoId: String, uri: Uri) = ProductoRepository.subirImagenProducto(localId, productoId, uri)
    suspend fun upsertProductosBatch(localId: String, items: List<Triple<String, Double, Int>>, productosEnMemoria: List<Producto>) = ProductoRepository.upsertProductosBatch(localId, items, productosEnMemoria)
    suspend fun upsertProducto(localId: String, nombre: String, precio: Double, categoria: String = "", imagenUrl: String = "", productoId: String? = null, codigoBarras: String = "", detalle: String = "", unidadVenta: String = "") = ProductoRepository.upsertProducto(localId, nombre, precio, categoria, imagenUrl, productoId, codigoBarras, detalle, unidadVenta)
    suspend fun editarProducto(productoId: String, nombre: String, precio: Double, categoria: String = "", imagenUrl: String? = null, codigoBarras: String = "", detalle: String = "", unidadVenta: String = "") = ProductoRepository.editarProducto(productoId, nombre, precio, categoria, imagenUrl, codigoBarras, detalle, unidadVenta)
    suspend fun eliminarProducto(productoId: String) = ProductoRepository.eliminarProducto(productoId)
    suspend fun migrarProductosUsuario(uid: String, nuevoLocalId: String) = ProductoRepository.migrarProductosUsuario(uid, nuevoLocalId)
    suspend fun buscarProductosGlobales(query: String) = ProductoRepository.buscarProductosGlobales(query)
    suspend fun upsertProductoGlobal(nombre: String) = ProductoRepository.upsertProductoGlobal(nombre)
    suspend fun syncProductosGlobales(nombres: List<String>) = ProductoRepository.syncProductosGlobales(nombres)
}
