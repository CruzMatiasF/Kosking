package com.kosking.app

import com.google.firebase.Timestamp
import com.kosking.app.modelo.Local
import com.kosking.app.modelo.puedeUsarFeaturesPremium
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Date

/** Quién puede usar Premium (clientes ilimitados, equipo, empleados): plan pago o prueba vigente. */
class LocalPlanTest {

    private val dia = 24L * 60 * 60 * 1000
    private fun enDias(n: Long) = Timestamp(Date(System.currentTimeMillis() + n * dia))

    @Test fun `local sin plan ni prueba no tiene Premium`() =
        assertEquals(false, Local().puedeUsarFeaturesPremium)

    @Test fun `plan pago tiene Premium`() =
        assertEquals(true, Local(planPago = true).puedeUsarFeaturesPremium)

    @Test fun `prueba vigente tiene Premium`() =
        assertEquals(true, Local(trialVence = enDias(30)).puedeUsarFeaturesPremium)

    @Test fun `prueba vencida sin plan no tiene Premium`() =
        assertEquals(false, Local(trialVence = enDias(-1)).puedeUsarFeaturesPremium)

    @Test fun `plan pago sigue valiendo con la prueba vencida`() =
        assertEquals(true, Local(planPago = true, trialVence = enDias(-30)).puedeUsarFeaturesPremium)

    @Test fun `local todavia sin cargar no se considera Premium`() {
        val sinCargar: Local? = null
        assertEquals(false, sinCargar.puedeUsarFeaturesPremium)
    }
}
