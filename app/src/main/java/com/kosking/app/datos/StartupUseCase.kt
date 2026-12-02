package com.kosking.app.datos

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withTimeoutOrNull

sealed class StartupDestino {
    object PanelEmpleado : StartupDestino()
    object PanelDueno : StartupDestino()
}

object StartupUseCase {

    suspend fun resolver(
        empleadoTieneSession: Boolean,
        duenoLocalIdFlow: Flow<String>,
        duenoCargandoInicialFlow: Flow<Boolean> = flowOf(false),
        isLoggedIn: () -> Boolean = { FirebaseAuth.getInstance().currentUser != null }
    ): StartupDestino? {
        return when {
            empleadoTieneSession -> StartupDestino.PanelEmpleado
            else -> {
                resolverLocalId(duenoLocalIdFlow, isLoggedIn) ?: return null
                // Esperar que los datos iniciales lleguen antes de mostrar el panel
                withTimeoutOrNull(8_000L) {
                    duenoCargandoInicialFlow.filter { !it }.firstOrNull()
                }
                StartupDestino.PanelDueno
            }
        }
    }

    private suspend fun resolverLocalId(flow: Flow<String>, isLoggedIn: () -> Boolean): String? {
        if (!isLoggedIn()) return null
        return withTimeoutOrNull(10_000L) {
            flow.filter { it.isNotBlank() }.firstOrNull()
        }
    }
}
