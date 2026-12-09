package com.kosking.app.navegacion

object Rutas {
    const val INICIO = "inicio"
    const val LOGIN = "login"
    const val REGISTRO = "registro"
    const val CREAR_LOCAL = "crear_local"
    const val INGRESAR_CODIGO = "ingresar_codigo"
    const val DETALLE_MOVIMIENTO = "detalle_movimiento/{movimientoId}"
    const val ONBOARDING = "onboarding"
    const val CONFIGURAR_LOCAL = "configurar_local"

    fun detalleMovimiento(movimientoId: String) = "detalle_movimiento/$movimientoId"
}
