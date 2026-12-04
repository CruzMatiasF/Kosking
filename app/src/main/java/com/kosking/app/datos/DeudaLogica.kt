package com.kosking.app.datos

import com.kosking.app.modelo.TipoMovimiento

/**
 * Cálculos puros de delta de deuda — sin efectos secundarios ni dependencias de Firebase.
 * Extraídos de MovimientoRepository para poder testearlos en aislamiento.
 */

/** Delta al agregar movimientos. Cargo suma deuda, pago la resta. */
internal fun deltaAgregado(tipo: TipoMovimiento, total: Double): Double =
    if (tipo == TipoMovimiento.CARGO) total else -total

/** Delta al anular un movimiento. Invierte el efecto original. */
internal fun deltaAnulacion(tipo: TipoMovimiento, monto: Double): Double =
    if (tipo == TipoMovimiento.CARGO) -monto else monto

/** Delta al corregir el monto de un movimiento. */
internal fun deltaCorreccion(tipo: TipoMovimiento, montoViejo: Double, montoNuevo: Double): Double =
    if (tipo == TipoMovimiento.CARGO) montoNuevo - montoViejo else montoViejo - montoNuevo
