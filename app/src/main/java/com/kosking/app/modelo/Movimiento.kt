package com.kosking.app.modelo

import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp

@Immutable
data class Movimiento(
    val id: String = "",
    val localId: String = "",
    val clienteId: String = "",
    val tipo: String = TipoMovimiento.CARGO.valor,
    val producto: String = "",
    val monto: Double = 0.0,
    val fecha: Timestamp = Timestamp.now(),
    val anotadoPorUid: String = "",
    val anotadoPorNombre: String = "",
    val anulado: Boolean = false,
    val motivoAnulacion: String = "",
    val disputado: Boolean = false,
    val grupoId: String = "",
    val cantidad: Int = 1
) {
    val tipoEnum: TipoMovimiento get() = TipoMovimiento.fromString(tipo)
}
