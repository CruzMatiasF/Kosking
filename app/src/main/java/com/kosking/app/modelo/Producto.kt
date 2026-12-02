package com.kosking.app.modelo

import androidx.compose.runtime.Immutable

@Immutable
data class Producto(
    val id: String = "",
    val localId: String = "",
    val nombre: String = "",
    val ultimoPrecio: Double = 0.0,
    val vecesUsado: Int = 0,
    val categoria: String = "",
    val imagenUrl: String = "",
    val codigoBarras: String = "",
    val detalle: String = "",
    val unidadVenta: String = ""
)

val Producto.esPorPeso: Boolean get() = unidadVenta == "100g" || unidadVenta == "1kg"
val Producto.divisorPeso: Double get() = if (unidadVenta == "1kg") 1000.0 else 100.0
