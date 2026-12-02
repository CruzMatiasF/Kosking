package com.kosking.app.modelo

import androidx.compose.runtime.Immutable

@Immutable
data class Usuario(
    val uid: String = "",
    val nombre: String = "",
    val rol: String = "",
    val localId: String = "",
    val empleadoLocalId: String = "",
    val empleadoNombreLocal: String = "",
    val fcmToken: String = "",
    val telefono: String = "",
    val dni: String = ""
)
