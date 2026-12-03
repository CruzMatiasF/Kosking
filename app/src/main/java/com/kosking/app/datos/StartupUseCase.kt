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
        // Sin sesión: no hay nada que esperar
        if (!isLoggedIn()) return
        // Esperar que LocalViewModel termine la carga inicial (cubre dueño y SinRol)
        withTimeoutOrNull(8_000L) {
            duenoCargandoInicialFlow.filter { !it }.firstOrNull()
        }
        // Dar 500 ms extra por si el localId llega vía inicializarDesdeEmpleado
        // (caso empleado: cargandoInicial se pone en false antes de que llegue el localId)
        withTimeoutOrNull(500L) {
            duenoLocalIdFlow.filter { it.isNotBlank() }.firstOrNull()
        }
    }
}
