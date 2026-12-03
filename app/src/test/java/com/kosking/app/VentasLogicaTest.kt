package com.kosking.app

import com.google.firebase.Timestamp
import com.kosking.app.dueno.ventasDesde
import com.kosking.app.modelo.Venta
import org.junit.Assert.assertEquals
import org.junit.Test

private const val EPS = 0.001

/** Referencia fija: 2024-01-15 12:00:00 UTC en milisegundos */
private val MEDIODIA = Timestamp(1705316400L, 0) // 2024-01-15 12:00:00 UTC
private val MANANA   = Timestamp(1705316400L - 3600, 0) // 11:00
private val TARDE    = Timestamp(1705316400L + 3600, 0) // 13:00

private fun venta(total: Double, ts: Timestamp) = Venta(total = total, fecha = ts)

class VentasLogicaTest {

    @Test fun `lista vacia da cero`() =
        assertEquals(0.0, ventasDesde(emptyList(), MEDIODIA.toDate().time), EPS)

    @Test fun `ventas anteriores al corte no se suman`() {
        val ventas = listOf(venta(100.0, MANANA))
        assertEquals(0.0, ventasDesde(ventas, MEDIODIA.toDate().time), EPS)
    }

    @Test fun `venta exactamente en el corte se incluye`() {
        val ventas = listOf(venta(50.0, MEDIODIA))
        assertEquals(50.0, ventasDesde(ventas, MEDIODIA.toDate().time), EPS)
    }

    @Test fun `ventas posteriores al corte se suman`() {
        val ventas = listOf(venta(75.0, TARDE))
        assertEquals(75.0, ventasDesde(ventas, MEDIODIA.toDate().time), EPS)
    }

    @Test fun `solo suma ventas dentro del rango`() {
        val ventas = listOf(
            venta(100.0, MANANA),  // antes — no cuenta
            venta(200.0, MEDIODIA), // exacto — cuenta
            venta(300.0, TARDE),   // después — cuenta
        )
        assertEquals(500.0, ventasDesde(ventas, MEDIODIA.toDate().time), EPS)
    }

    @Test fun `multiples ventas del dia se acumulan correctamente`() {
        val ventas = listOf(
            venta(50.50, TARDE),
            venta(149.50, TARDE),
        )
        assertEquals(200.0, ventasDesde(ventas, MEDIODIA.toDate().time), EPS)
    }

    @Test fun `ventas con centavos no pierden precision`() {
        val ventas = listOf(
            venta(10.10, TARDE),
            venta(10.10, TARDE),
            venta(10.10, TARDE),
        )
        assertEquals(30.30, ventasDesde(ventas, MEDIODIA.toDate().time), EPS)
    }
}
