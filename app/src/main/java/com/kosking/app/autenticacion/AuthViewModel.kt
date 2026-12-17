package com.kosking.app.autenticacion

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.messaging.FirebaseMessaging
import com.kosking.app.util.CrashLogger
import com.kosking.app.datos.IUsuarioRepository
import com.kosking.app.modelo.Usuario
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@HiltViewModel
class AuthViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val usuarioRepo: IUsuarioRepository,
) : ViewModel() {

    private val auth = FirebaseAuth.getInstance()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val _cargando = MutableStateFlow(false)
    val cargando: StateFlow<Boolean> = _cargando

    fun loginConGoogle(context: Context, onExito: () -> Unit) {
        viewModelScope.launch {
            _cargando.value = true
            _error.value = null
            try {
                val credentialManager = CredentialManager.create(context)
                val googleIdOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId("1046079425497-kepkct20onjqifgb9vpgu44fq6e9k7fp.apps.googleusercontent.com")
                    .build()
                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(googleIdOption)
                    .build()
                val result = credentialManager.getCredential(context, request)
                val googleCredential = GoogleIdTokenCredential.createFrom(result.credential.data)
                val firebaseCredential = GoogleAuthProvider.getCredential(googleCredential.idToken, null)
                val authResult = auth.signInWithCredential(firebaseCredential).await()
                val user = authResult.user ?: return@launch
                val isNew = authResult.additionalUserInfo?.isNewUser == true
                if (isNew) {
                    val usuario = Usuario(uid = user.uid, nombre = user.displayName ?: "", rol = "")
                    usuarioRepo.guardarUsuario(usuario)
                }
                guardarTokenFcm(user.uid)
                onExito()
            } catch (e: Exception) {
                CrashLogger.log(e, "loginConGoogle")
                _error.value = "No se pudo iniciar sesión con Google"
            } finally {
                _cargando.value = false
            }
        }
    }

    private suspend fun guardarTokenFcm(uid: String) {
        try {
            val token = FirebaseMessaging.getInstance().token.await()
            usuarioRepo.guardarFcmToken(uid, token)
        } catch (e: Exception) { CrashLogger.log(e, "guardarTokenFcm") }
    }
}
