package com.kosking.app

import com.kosking.app.datos.StartupUseCase
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * StartupUseCase.esperar() devuelve Unit — los tests verifican que completa sin colgar.
 * Con runTest, si la coroutine no termina el test falla por timeout del scheduler virtual.
 */
class StartupUseCaseTest {

    @Test
    fun empleado_con_sesion_completa_inmediatamente() = runTest {
        StartupUseCase.esperar(
            empleadoTieneSession = true,
            duenoLocalIdFlow = flowOf(),
            isLoggedIn = { false }
        )
    }

    @Test
    fun dueno_no_logueado_completa_sin_esperar_localId() = runTest {
        StartupUseCase.esperar(
            empleadoTieneSession = false,
            duenoLocalIdFlow = flowOf("local1"),
            isLoggedIn = { false }
        )
    }

    @Test
    fun dueno_logueado_con_local_completa_despues_de_recibir_localId() = runTest {
        StartupUseCase.esperar(
            empleadoTieneSession = false,
            duenoLocalIdFlow = flowOf("local1"),
            duenoCargandoInicialFlow = flowOf(false),
            isLoggedIn = { true }
        )
    }

    @Test
    fun dueno_logueado_sin_local_completa_sin_colgar() = runTest {
        // localId vacío — firstOrNull retorna null, esperar() retorna sin bloquear
        StartupUseCase.esperar(
            empleadoTieneSession = false,
            duenoLocalIdFlow = flowOf(""),
            isLoggedIn = { true }
        )
    }

    @Test
    fun empleado_con_sesion_ignora_localId_flow() = runTest {
        StartupUseCase.esperar(
            empleadoTieneSession = true,
            duenoLocalIdFlow = flowOf(),
            duenoCargandoInicialFlow = flowOf(false),
            isLoggedIn = { true }
        )
    }
}
