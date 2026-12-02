package com.kosking.app.perfil

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.userProfileChangeRequest
import com.kosking.app.datos.IUsuarioRepository
import com.kosking.app.datos.UsuarioRepository
import com.kosking.app.util.CrashLogger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class PerfilViewModel(
    private val usuarioRepo: IUsuarioRepository = UsuarioRepository,
) : ViewModel() {

    private val auth = FirebaseAuth.getInstance()

    private val _guardando = MutableStateFlow(false)
    val guardando: StateFlow<Boolean> = _guardando

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error
    fun clearError() { _error.value = null }

    fun actualizarDatosPersonales(
        nombre: String,
        telefono: String,
        dni: String,
        onExito: () -> Unit
    ) {
        val uid = auth.currentUser?.uid ?: return
        viewModelScope.launch {
            _guardando.value = true
            _error.value = null
            try {
                usuarioRepo.actualizarDatosPersonales(uid, nombre.trim(), telefono.trim(), dni.trim())
                auth.currentUser?.updateProfile(
                    userProfileChangeRequest { displayName = nombre.trim() }
                )
                onExito()
            } catch (e: Exception) {
                CrashLogger.log(e, "actualizarDatosPersonales")
                _error.value = "No se pudo guardar. Intentá de nuevo."
            } finally {
                _guardando.value = false
            }
        }
    }

    companion object {
        val Factory = viewModelFactory { initializer { PerfilViewModel() } }
    }
}
