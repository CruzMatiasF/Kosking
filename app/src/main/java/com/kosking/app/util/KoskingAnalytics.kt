package com.kosking.app.util

import com.google.firebase.analytics.ktx.analytics
import com.google.firebase.ktx.Firebase

object KoskingAnalytics {
    private val fa get() = Firebase.analytics

    fun ventaConfirmada(usoScanner: Boolean) =
        fa.logEvent("venta_confirmada", null).also {
            fa.logEvent(if (usoScanner) "venta_scanner" else "venta_manual", null)
        }

    fun anotacionConfirmada(usoScanner: Boolean) =
        fa.logEvent("anotacion_confirmada", null).also {
            fa.logEvent(if (usoScanner) "anotacion_scanner" else "anotacion_manual", null)
        }

    fun productoAgregado(desdeCatalogo: Boolean) =
        fa.logEvent(if (desdeCatalogo) "producto_desde_catalogo" else "producto_manual", null)

    fun clienteAgregado() = fa.logEvent("cliente_agregado", null)

    fun cobroRegistrado() = fa.logEvent("cobro_registrado", null)
}
