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

/** true si lo anotó el dueño del local (comparando la cuenta que anotó con la del dueño). */
fun Movimiento.anotoElDueno(duenoUid: String): Boolean =
    duenoUid.isNotBlank() && anotadoPorUid == duenoUid

/**
 * Texto de quién anotó, para mostrar en pantalla: el nombre de la cuenta ("Matías", "Pedro").
 * Solo si la cuenta no tiene nombre cargado se muestra "Dueño" o "Empleado".
 */
fun Movimiento.quienAnoto(duenoUid: String): String {
    if (anotadoPorNombre.isNotBlank()) return anotadoPorNombre
    if (duenoUid.isBlank() || anotadoPorUid.isBlank()) return ""
    return if (anotoElDueno(duenoUid)) "Dueño" else "Empleado"
}
