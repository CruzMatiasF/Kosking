package com.kosking.app.modelo

import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp

@Immutable
data class ItemAnotado(
    val nombre: String,
    val precio: Double,
    val productoId: String? = null,
    val cantidad: Int = 1,
    val gramos: Int = 0
)

@Immutable
data class Venta(
    val id: String = "",
    val localId: String = "",
    val items: List<String> = emptyList(), // "nombre x cantidad"
    val total: Double = 0.0,
    val fecha: Timestamp = Timestamp.now(),
    val registradoPorUid: String = "",
    val registradoPorNombre: String = ""
)
