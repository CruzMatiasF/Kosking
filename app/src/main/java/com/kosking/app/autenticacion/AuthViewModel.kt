package com.kosking.app.autenticacion

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.messaging.FirebaseMessaging
import com.kosking.app.util.CrashLogger
import com.kosking.app.datos.ICuentaRepository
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
    private val cuentaRepo: ICuentaRepository,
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
                val authResult = auth.signInWithCredential(obtenerCredencialGoogle(context)).await()
                val user = authResult.user ?: return@launch
                val isNew = authResult.additionalUserInfo?.isNewUser == true
                if (isNew) {
                    val usuario = Usuario(uid = user.uid, nombre = user.displayName ?: "", rol = "")
                    usuarioRepo.guardarUsuario(usuario)
                }
                guardarTokenFcm(user.uid)
                onExito()
            } catch (_: GetCredentialCancellationException) {
                // El usuario cerró el selector de cuentas: no es un error
            } catch (_: NoCredentialException) {
                _error.value = "No hay una cuenta de Google en este celular. Agregá una en Ajustes y volvé a intentar."
            } catch (e: Exception) {
                CrashLogger.log(e, "loginConGoogle")
                _error.value = "No se pudo iniciar sesión con Google"
            } finally {
                _cargando.value = false
            }
        }
    }

    /** Borra los datos y la cuenta. Pide volver a elegir la cuenta de Google para confirmar la identidad. */
    fun eliminarCuenta(context: Context, onExito: () -> Unit) {
        viewModelScope.launch {
            _cargando.value = true
            _error.value = null
            try {
                val user = auth.currentUser ?: return@launch
                user.reauthenticate(obtenerCredencialGoogle(context)).await()
                val uid = user.uid
                val localIdDueno = usuarioRepo.obtenerUsuario(uid)?.localId.orEmpty()
                val empleo = usuarioRepo.obtenerEmpleoDeUsuario(uid)
                when {
                    localIdDueno.isNotBlank() -> cuentaRepo.eliminarDatosDueno(uid, localIdDueno)
                    empleo != null -> cuentaRepo.eliminarDatosEmpleado(uid, empleo.first)
                    else -> cuentaRepo.eliminarDatosUsuario(uid)
                }
                user.delete().await()
                onExito()
            } catch (e: GetCredentialCancellationException) {
                _error.value = "Cancelaste la verificación. Tu cuenta no se eliminó."
            } catch (e: Exception) {
                CrashLogger.log(e, "eliminarCuenta")
                _error.value = "No se pudo eliminar la cuenta. Revisá tu conexión y elegí la misma cuenta de Google con la que ingresaste."
            } finally {
                _cargando.value = false
            }
        }
    }

    private suspend fun obtenerCredencialGoogle(context: Context): AuthCredential {
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(context.getString(com.kosking.app.R.string.default_web_client_id))
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
        val result = CredentialManager.create(context).getCredential(context, request)
        val googleCredential = GoogleIdTokenCredential.createFrom(result.credential.data)
        return GoogleAuthProvider.getCredential(googleCredential.idToken, null)
    }

    fun limpiarError() { _error.value = null }

    private suspend fun guardarTokenFcm(uid: String) {
        try {
            val token = FirebaseMessaging.getInstance().token.await()
            usuarioRepo.guardarFcmToken(uid, token)
        } catch (e: Exception) { CrashLogger.log(e, "guardarTokenFcm") }
    }
}
