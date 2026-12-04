package com.kosking.app

import com.kosking.app.datos.deltaAgregado
import com.kosking.app.datos.deltaAnulacion
import com.kosking.app.datos.deltaCorreccion
import com.kosking.app.modelo.TipoMovimiento
import org.junit.Assert.assertEquals
import org.junit.Test

private const val EPS = 0.001

class DeudaLogicaTest {

    // ── deltaAgregado ────────────────────────────────────────────────────────

    @Test fun `cargo suma deuda`() =
        assertEquals(100.0, deltaAgregado(TipoMovimiento.CARGO, 100.0), EPS)

    @Test fun `pago resta deuda`() =
        assertEquals(-100.0, deltaAgregado(TipoMovimiento.PAGO, 100.0), EPS)

    @Test fun `cargo con centavos`() =
        assertEquals(10.50, deltaAgregado(TipoMovimiento.CARGO, 10.50), EPS)

    @Test fun `cargo multiple items suma correctamente`() {
        val total = 50.0 + 25.50 + 14.75
        assertEquals(90.25, deltaAgregado(TipoMovimiento.CARGO, total), EPS)
    }

    @Test fun `monto cero da delta cero`() =
        assertEquals(0.0, deltaAgregado(TipoMovimiento.CARGO, 0.0), EPS)

    // ── deltaAnulacion ───────────────────────────────────────────────────────

    @Test fun `anular cargo resta deuda`() =
        assertEquals(-200.0, deltaAnulacion(TipoMovimiento.CARGO, 200.0), EPS)

    @Test fun `anular pago suma deuda`() =
        assertEquals(200.0, deltaAnulacion(TipoMovimiento.PAGO, 200.0), EPS)

    @Test fun `anular cargo con centavos`() =
        assertEquals(-15.75, deltaAnulacion(TipoMovimiento.CARGO, 15.75), EPS)

    @Test fun `anular + agregar se cancelan`() {
        val monto = 350.0
        val trasCargo = deltaAgregado(TipoMovimiento.CARGO, monto)
        val trasAnulacion = trasCargo + deltaAnulacion(TipoMovimiento.CARGO, monto)
        assertEquals(0.0, trasAnulacion, EPS)
    }

    // ── deltaCorreccion ──────────────────────────────────────────────────────

    @Test fun `corregir cargo hacia arriba suma diferencia`() =
        assertEquals(50.0, deltaCorreccion(TipoMovimiento.CARGO, 100.0, 150.0), EPS)

    @Test fun `corregir cargo hacia abajo resta diferencia`() =
        assertEquals(-30.0, deltaCorreccion(TipoMovimiento.CARGO, 130.0, 100.0), EPS)

    @Test fun `corregir pago hacia arriba resta diferencia`() =
        assertEquals(-50.0, deltaCorreccion(TipoMovimiento.PAGO, 100.0, 150.0), EPS)

    @Test fun `corregir pago hacia abajo suma diferencia`() =
        assertEquals(30.0, deltaCorreccion(TipoMovimiento.PAGO, 130.0, 100.0), EPS)

    @Test fun `corregir con mismo monto da delta cero`() =
        assertEquals(0.0, deltaCorreccion(TipoMovimiento.CARGO, 100.0, 100.0), EPS)
}
