package com.kosking.app.util

import kotlin.math.roundToInt

/** Acepta gramos enteros ("350") o formato balanza ("0,350" / "0.350" / "1.250"). */
fun parsearGramos(texto: String): Int {
    val normalizado = texto.trim().replace(',', '.')
    val valor = normalizado.toDoubleOrNull() ?: return 0
    return if (valor in 0.001..9.999) (valor * 1000).roundToInt()
    else valor.toInt()
}

fun String.filtrarDecimal(): String = filter { it.isDigit() || it == '.' }
