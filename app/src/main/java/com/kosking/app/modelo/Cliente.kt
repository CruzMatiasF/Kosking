package com.kosking.app.modelo

import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp

@Immutable
data class Cliente(
    val id: String = "",
    val localId: String = "",
    val nombre: String = "",
    val telefono: String = "",
    val domicilio: String = "",
    val habilitado: Boolean = true,
    val deudaTotal: Double = 0.0,
    val limiteCredito: Double = 0.0,
    val fechaPago: Timestamp? = null,
    val notaInterna: String = "",
    val alertaEmpleado: Boolean = false,
    val fechaCompromiso: Timestamp? = null,
    /** Cliente fuera del cupo gratis: se ve y se le cobra, pero no se le anota fiado. */
    val pausado: Boolean = false
)
