package com.kosking.app.modelo

import androidx.compose.runtime.Immutable

@Immutable
data class Empleado(
    val id: String = "",
    val localId: String = "",
    val uid: String = "",
    val nombre: String = "",
    val puedeVerDeuda: Boolean = false,
    val codigoId: String = "",
)
