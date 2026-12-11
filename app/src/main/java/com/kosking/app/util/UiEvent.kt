package com.kosking.app.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.flow.Flow

sealed class UiEvent {
    data class Snackbar(val mensaje: String) : UiEvent()
    object LimiteClientesAlcanzado : UiEvent()
}

@Composable
fun <T> Flow<T>.collectAsEffect(block: suspend (T) -> Unit) {
    LaunchedEffect(this) {
        collect { block(it) }
    }
}
