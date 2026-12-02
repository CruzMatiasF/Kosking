package com.kosking.app

import com.kosking.app.datos.StartupDestino
import com.kosking.app.datos.StartupUseCase
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StartupUseCaseTest {

    @Test
    fun empleado_con_sesion_retorna_PanelEmpleado() = runTest {
        val result = StartupUseCase.resolver(
            empleadoTieneSession = true,
            duenoLocalIdFlow = flowOf(),
            isLoggedIn = { false }
        )
        assertEquals(StartupDestino.PanelEmpleado, result)
    }

    @Test
    fun dueno_no_logueado_retorna_null() = runTest {
        val result = StartupUseCase.resolver(
            empleadoTieneSession = false,
            duenoLocalIdFlow = flowOf("local1"),
            isLoggedIn = { false }
        )
        assertNull(result)
    }

    @Test
    fun dueno_logueado_con_local_retorna_PanelDueno() = runTest {
        val result = StartupUseCase.resolver(
            empleadoTieneSession = false,
            duenoLocalIdFlow = flowOf("local1"),
            duenoCargandoInicialFlow = flowOf(false),
            isLoggedIn = { true }
        )
        assertEquals(StartupDestino.PanelDueno, result)
    }

    @Test
    fun dueno_logueado_sin_local_retorna_null() = runTest {
        // localId vacío — nunca pasa el filtro isNotBlank, flow termina, firstOrNull retorna null
        val result = StartupUseCase.resolver(
            empleadoTieneSession = false,
            duenoLocalIdFlow = flowOf(""),
            isLoggedIn = { true }
        )
        assertNull(result)
    }

    @Test
    fun empleado_con_sesion_ignora_localId_flow() = runTest {
        // Incluso si duenoLocalIdFlow estuviera vacío, el empleado va directo a PanelEmpleado
        val result = StartupUseCase.resolver(
            empleadoTieneSession = true,
            duenoLocalIdFlow = flowOf(),
            duenoCargandoInicialFlow = flowOf(false),
            isLoggedIn = { true }
        )
        assertEquals(StartupDestino.PanelEmpleado, result)
    }
}
