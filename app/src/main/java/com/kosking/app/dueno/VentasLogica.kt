package com.kosking.app.dueno

import com.kosking.app.modelo.Venta

/** Suma los totales de ventas cuya fecha es >= desdeMs (epoch ms). */
internal fun ventasDesde(ventas: List<Venta>, desdeMs: Long): Double =
    ventas.filter { it.fecha.toDate().time >= desdeMs }.sumOf { it.total }
