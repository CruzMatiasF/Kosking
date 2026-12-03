package com.kosking.app.datos

/**
 * Cálculos puros de delta de deuda — sin efectos secundarios ni dependencias de Firebase.
 * Extraídos de MovimientoRepository para poder testearlos en aislamiento.
 */

/** Delta al agregar movimientos. Cargo suma deuda, pago la resta. */
internal fun deltaAgregado(tipo: String, total: Double): Double =
    if (tipo == "cargo") total else -total

/** Delta al anular un movimiento. Invierte el efecto original. */
internal fun deltaAnulacion(tipo: String, monto: Double): Double =
    if (tipo == "cargo") -monto else monto

/** Delta al corregir el monto de un movimiento. */
internal fun deltaCorreccion(tipo: String, montoViejo: Double, montoNuevo: Double): Double =
    if (tipo == "cargo") montoNuevo - montoViejo else montoViejo - montoNuevo
