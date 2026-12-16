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

val Producto.esPorPeso: Boolean get() = unidadVenta == "kg" || unidadVenta == "1kg"
val Producto.divisorPeso: Double get() = 100.0
val Producto.precioDisplay: String get() = if (ultimoPrecio <= 0) "—" else
    "$${"%.0f".format(if (esPorPeso) ultimoPrecio * 10 else ultimoPrecio)}${if (esPorPeso) "/kg" else ""}"
