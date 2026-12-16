package com.kosking.app.autenticacion

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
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
    private val prefs = context.getSharedPreferences("kosking_auth", Context.MODE_PRIVATE)

    val ultimoEmail: String get() = prefs.getString("ultimo_email", "") ?: ""

    private fun guardarEmail(email: String) {
        prefs.edit().putString("ultimo_email", email).apply()
    }

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    // Email del usuario que intentó login pero no verificó su cuenta
    private val _emailSinVerificar = MutableStateFlow<String?>(null)
    val emailSinVerificar: StateFlow<String?> = _emailSinVerificar

    private val _cargando = MutableStateFlow(false)
    val cargando: StateFlow<Boolean> = _cargando

    fun login(email: String, password: String, onExito: () -> Unit) {
        viewModelScope.launch {
            _cargando.value = true
            _error.value = null
            _emailSinVerificar.value = null
            try {
                val result = auth.signInWithEmailAndPassword(email, password).await()
                val user = result.user ?: return@launch
                if (!user.isEmailVerified && !com.kosking.app.BuildConfig.DEBUG) {
                    auth.signOut()
                    _emailSinVerificar.value = email.trim()
                    _error.value = "Verificá tu email antes de entrar. Revisá tu bandeja de entrada."
                    return@launch
                }
                guardarTokenFcm(user.uid)
                guardarEmail(email.trim())
                onExito()
            } catch (e: Exception) {
                CrashLogger.log(e, "login")
                _error.value = when (e) {
                    is FirebaseAuthInvalidCredentialsException -> "Contraseña incorrecta"
                    is FirebaseAuthInvalidUserException -> "No encontramos una cuenta con ese email"
                    else -> "No se pudo conectar. Revisá tu internet e intentá de nuevo"
                }
            } finally {
                _cargando.value = false
            }
        }
    }

    fun registrar(nombre: String, email: String, password: String, onNecesitaVerificacion: () -> Unit) {
        viewModelScope.launch {
            _cargando.value = true
            _error.value = null
            try {
                val result = auth.createUserWithEmailAndPassword(email, password).await()
                val user = result.user ?: return@launch
                user.sendEmailVerification().await()
                val usuario = Usuario(uid = user.uid, nombre = nombre, rol = "")
                usuarioRepo.guardarUsuario(usuario)
                auth.signOut()
                onNecesitaVerificacion()
            } catch (e: Exception) {
                CrashLogger.log(e, "registrar")
                _error.value = when (e) {
                    is FirebaseAuthUserCollisionException -> "Ya existe una cuenta con ese email. ¿Querés iniciar sesión?"
                    is FirebaseAuthWeakPasswordException -> "La contraseña es muy débil. Usá al menos 6 caracteres"
                    is FirebaseAuthInvalidCredentialsException -> "El email no es válido"
                    else -> "No se pudo crear la cuenta. Revisá tu internet e intentá de nuevo"
                }
            } finally {
                _cargando.value = false
            }
        }
    }

    fun reenviarVerificacion(email: String, password: String, onExito: () -> Unit, onError: () -> Unit) {
        viewModelScope.launch {
            try {
                val result = auth.signInWithEmailAndPassword(email, password).await()
                result.user?.sendEmailVerification()?.await()
                auth.signOut()
                onExito()
            } catch (e: Exception) {
                CrashLogger.log(e, "reenviarVerificacion")
                onError()
            }
        }
    }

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
                guardarEmail(user.email ?: "")
                onExito()
            } catch (e: Exception) {
                CrashLogger.log(e, "loginConGoogle")
                _error.value = "No se pudo iniciar sesión con Google"
            } finally {
                _cargando.value = false
            }
        }
    }

    fun recuperarPassword(email: String, onExito: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            try {
                auth.sendPasswordResetEmail(email).await()
                onExito()
            } catch (e: Exception) {
                CrashLogger.log(e, "recuperarPassword")
                onError("No encontramos una cuenta con ese email")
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
