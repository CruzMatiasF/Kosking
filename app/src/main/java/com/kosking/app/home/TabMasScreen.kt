package com.kosking.app.home

import androidx.compose.runtime.Composable
import com.kosking.app.datos.SesionState

@Composable
fun TabMasScreen(
    sesion: SesionState,
    onSoyDueno: () -> Unit,
    onSoyEmpleado: () -> Unit,
    onIniciarSesion: () -> Unit,
    onRegistrarse: () -> Unit,
    onCerrarSesion: () -> Unit,
    onConfigurarPerfil: () -> Unit,
    onAbrirPerfil: () -> Unit,
    onConfiguracion: () -> Unit,
    onNotificaciones: () -> Unit,
    onApariencia: () -> Unit,
    onExportar: () -> Unit,
    onMiEquipo: () -> Unit,
    onSoporte: () -> Unit,
    onAcercaDe: () -> Unit,
) {
    TabMas(
        sesion = sesion,
        onSoyDueno = onSoyDueno,
        onSoyEmpleado = onSoyEmpleado,
        onIniciarSesion = onIniciarSesion,
        onRegistrarse = onRegistrarse,
        onCerrarSesion = onCerrarSesion,
        onConfigurarPerfil = onConfigurarPerfil,
        onAbrirPerfil = onAbrirPerfil,
        onConfiguracion = onConfiguracion,
        onNotificaciones = onNotificaciones,
        onApariencia = onApariencia,
        onExportar = onExportar,
        onMiEquipo = onMiEquipo,
        onSoporte = onSoporte,
        onAcercaDe = onAcercaDe,
    )
}
