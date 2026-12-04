package com.kosking.app.modelo

enum class TipoMovimiento(val valor: String) {
    CARGO("cargo"),
    PAGO("pago"),
    VENTA("venta");

    companion object {
        fun fromString(s: String) = entries.firstOrNull { it.valor == s } ?: CARGO
    }
}
