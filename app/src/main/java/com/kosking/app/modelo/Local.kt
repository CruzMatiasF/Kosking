package com.kosking.app.modelo

import androidx.compose.runtime.Immutable

@Immutable
data class CategoriaLocal(
    val nombre: String = ""
)

@Immutable
data class Local(
    val id: String = "",
    val nombre: String = "",
    val duenoUid: String = "",
    val telefono: String = "",
    val tipo: String = "Kiosco",
    val direccion: String = "",
    val categorias: List<CategoriaLocal> = emptyList(),
    val planPago: Boolean = false,
    val clienteCount: Int = 0,
)

val Local?.tienePlan: Boolean get() = this?.planPago == true
