package com.kosking.app

import com.kosking.app.datos.deltaAgregado
import com.kosking.app.datos.deltaAnulacion
import com.kosking.app.datos.deltaCorreccion
import org.junit.Assert.assertEquals
import org.junit.Test

private const val EPS = 0.001

class DeudaLogicaTest {

    // ── deltaAgregado ────────────────────────────────────────────────────────

    @Test fun `cargo suma deuda`() =
        assertEquals(100.0, deltaAgregado("cargo", 100.0), EPS)

    @Test fun `pago resta deuda`() =
        assertEquals(-100.0, deltaAgregado("pago", 100.0), EPS)

    @Test fun `cargo con centavos`() =
        assertEquals(10.50, deltaAgregado("cargo", 10.50), EPS)

    @Test fun `cargo multiple items suma correctamente`() {
        // 3 items: 50 + 25.50 + 14.75 = 90.25
        val total = 50.0 + 25.50 + 14.75
        assertEquals(90.25, deltaAgregado("cargo", total), EPS)
    }

    @Test fun `monto cero da delta cero`() =
        assertEquals(0.0, deltaAgregado("cargo", 0.0), EPS)

    // ── deltaAnulacion ───────────────────────────────────────────────────────

    @Test fun `anular cargo resta deuda`() =
        assertEquals(-200.0, deltaAnulacion("cargo", 200.0), EPS)

    @Test fun `anular pago suma deuda`() =
        assertEquals(200.0, deltaAnulacion("pago", 200.0), EPS)

    @Test fun `anular cargo con centavos`() =
        assertEquals(-15.75, deltaAnulacion("cargo", 15.75), EPS)

    @Test fun `anular + agregar se cancelan`() {
        val monto = 350.0
        val tras_cargo = deltaAgregado("cargo", monto)
        val tras_anulacion = tras_cargo + deltaAnulacion("cargo", monto)
        assertEquals(0.0, tras_anulacion, EPS)
    }

    // ── deltaCorreccion ──────────────────────────────────────────────────────

    @Test fun `corregir cargo hacia arriba suma diferencia`() =
        assertEquals(50.0, deltaCorreccion("cargo", 100.0, 150.0), EPS)

    @Test fun `corregir cargo hacia abajo resta diferencia`() =
        assertEquals(-30.0, deltaCorreccion("cargo", 130.0, 100.0), EPS)

    @Test fun `corregir pago hacia arriba resta diferencia`() =
        assertEquals(-50.0, deltaCorreccion("pago", 100.0, 150.0), EPS)

    @Test fun `corregir pago hacia abajo suma diferencia`() =
        assertEquals(30.0, deltaCorreccion("pago", 130.0, 100.0), EPS)

    @Test fun `corregir con mismo monto da delta cero`() =
        assertEquals(0.0, deltaCorreccion("cargo", 100.0, 100.0), EPS)
}
