package com.kosking.app.datos

/** Estado de sesión unificado — una sola fuente de verdad para toda la UI. */
sealed class SesionState {
    abstract val nombre: String
    abstract val localId: String

    /** Startup aún resolviendo quién es el usuario. */
    object Cargando : SesionState() {
        override val nombre = ""
        override val localId = ""
    }

    /** Hay cuenta pero no se pudieron leer sus datos (sin conexión). */
    object ErrorCarga : SesionState() {
        override val nombre = ""
        override val localId = ""
    }

    /** No hay cuenta Firebase activa (usuario anónimo o sin login). */
    object SinCuenta : SesionState() {
        override val nombre = ""
        override val localId = ""
    }

    /** Tiene cuenta pero no tiene local ni rol de empleado. */
    data class SinRol(override val nombre: String) : SesionState() {
        override val localId = ""
    }

    /** Tiene sesión como empleado de un kiosco. */
    data class Empleado(
        override val nombre: String,
        override val localId: String,
        val puedeVerDeuda: Boolean
    ) : SesionState()

    /** Es dueño de un local. */
    data class Dueno(override val nombre: String, override val localId: String) : SesionState()

    // ── Helpers para evitar when en la UI ─────────────────────────────────
    val estaLogueado get() = this !is SinCuenta && this !is Cargando && this !is ErrorCarga
    val esDueno get() = this is Dueno
    val esEmpleado get() = this is Empleado
    val tienePanel get() = this is Dueno || this is Empleado
}
