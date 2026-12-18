package com.kosking.app.datos

import com.kosking.app.modelo.Movimiento
import com.kosking.app.modelo.TipoMovimiento
import com.kosking.app.modelo.Venta
import kotlinx.coroutines.flow.Flow

interface IMovimientoRepository {
    fun movimientosLocalFlow(localId: String, diasAtras: Int = 90): Flow<List<Movimiento>>
    suspend fun obtenerMovimiento(id: String): Movimiento?
    fun movimientosClienteFlow(localId: String, clienteId: String): Flow<List<Movimiento>>
    suspend fun agregarMovimientos(movimientos: List<Movimiento>)
    suspend fun registrarVenta(venta: Venta)
    fun ventasLocalFlow(localId: String, diasAtras: Int = 7): Flow<List<Venta>>
    suspend fun anularMovimiento(movimientoId: String, clienteId: String, monto: Double, tipo: TipoMovimiento, motivo: String)
    suspend fun corregirMontoMovimiento(movimientoId: String, clienteId: String, montoViejo: Double, montoNuevo: Double, tipo: TipoMovimiento)
    suspend fun marcarDisputado(movimientoId: String, disputado: Boolean)
}
