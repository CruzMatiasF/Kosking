package com.kosking.app.datos

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withTimeoutOrNull

/** Bloquea hasta que los datos de startup estén disponibles. La navegación destino
 *  la decide SesionState — este use case solo espera que cargue. */
object StartupUseCase {

    suspend fun esperar(
        empleadoTieneSession: Boolean,
        duenoLocalIdFlow: Flow<String>,
        duenoCargandoInicialFlow: Flow<Boolean> = flowOf(false),
        isLoggedIn: () -> Boolean = { FirebaseAuth.getInstance().currentUser != null }
    ) {
        if (empleadoTieneSession) return
        val localId = resolverLocalId(duenoLocalIdFlow, isLoggedIn) ?: return
        // Esperar que los datos iniciales lleguen antes de mostrar el panel
        withTimeoutOrNull(8_000L) {
            duenoCargandoInicialFlow.filter { !it }.firstOrNull()
        }
    }

    private suspend fun resolverLocalId(flow: Flow<String>, isLoggedIn: () -> Boolean): String? {
        if (!isLoggedIn()) return null
        return withTimeoutOrNull(10_000L) {
            flow.filter { it.isNotBlank() }.firstOrNull()
        }
    }
}
