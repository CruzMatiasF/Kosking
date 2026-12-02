package com.kosking.app.datos

/** Estado de sesión unificado — una sola fuente de verdad para toda la UI. */
sealed class SesionState {
    /** Startup aún resolviendo quién es el usuario. */
    object Cargando : SesionState()

    /** No hay cuenta Firebase activa (usuario anónimo o sin login). */
    object SinCuenta : SesionState()

    /** Tiene cuenta pero no tiene local ni rol de empleado. */
    data class SinRol(val nombre: String) : SesionState()

    /** Tiene sesión como empleado de un kiosco. */
    data class Empleado(
        val nombre: String,
        val localId: String,
        val puedeVerDeuda: Boolean
    ) : SesionState()

    /** Es dueño de un local. */
    data class Dueno(val nombre: String, val localId: String) : SesionState()

    // ── Helpers para evitar when en la UI ─────────────────────────────────
    val estaLogueado get() = this !is SinCuenta && this !is Cargando
    val esDueno get() = this is Dueno
    val esEmpleado get() = this is Empleado
    val nombre get() = when (this) {
        is SinRol   -> nombre
        is Empleado -> nombre
        is Dueno    -> nombre
        else        -> ""
    }
    val localId get() = when (this) {
        is Empleado -> localId
        is Dueno    -> localId
        else        -> ""
    }
    val tienePanel get() = this is Dueno || this is Empleado
}
