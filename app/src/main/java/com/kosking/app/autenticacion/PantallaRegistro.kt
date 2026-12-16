package com.kosking.app.autenticacion

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaRegistro(
    onRegistroExitoso: () -> Unit,
    onVolver: () -> Unit,
    onIrALogin: (() -> Unit)? = null,
    vm: AuthViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val error by vm.error.collectAsState()
    val cargando by vm.cargando.collectAsState()

    var nombre by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordConfirm by remember { mutableStateOf("") }
    var tocadoEmail by remember { mutableStateOf(false) }
    var tocadoPassword by remember { mutableStateOf(false) }
    var tocadoConfirm by remember { mutableStateOf(false) }
    var verificacionEnviada by remember { mutableStateOf(false) }
    var emailRegistrado by remember { mutableStateOf("") }
    var reenvioExitoso by remember { mutableStateOf(false) }
    val emailFocus = remember { FocusRequester() }
    val passwordFocus = remember { FocusRequester() }
    val confirmFocus = remember { FocusRequester() }

    val emailValido = EMAIL_REGEX.matches(email.trim())
    val passwordValida = password.length >= 6
    val passwordsCoinciden = password == passwordConfirm
    val formularioValido = nombre.isNotBlank() && emailValido && passwordValida && passwordsCoinciden

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (verificacionEnviada) "" else "Crear cuenta") },
                navigationIcon = {
                    IconButton(onClick = onVolver) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver")
                    }
                }
            )
        }
    ) { padding ->
        if (verificacionEnviada) {
            // Pantalla post-registro: verificar email
            // Mismo esquema que la Bienvenida: mensaje centrado arriba, botones abajo
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 32.dp)
                    .padding(bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("📧", style = MaterialTheme.typography.displayMedium)
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "Verificá tu email",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Te mandamos un link a $emailRegistrado. Hacé clic en el link para activar tu cuenta y después iniciá sesión.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
                Button(
                    onClick = { onIrALogin?.invoke() ?: onVolver() },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Ir a iniciar sesión", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (reenvioExitoso) {
                        Text(
                            "Email reenviado",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        TextButton(onClick = {
                            vm.reenviarVerificacion(
                                email = emailRegistrado,
                                password = password,
                                onExito = { reenvioExitoso = true },
                                onError = {}
                            )
                        }) {
                            Text("Reenviar email")
                        }
                    }
                }
            }
        } else {
            // Box + scroll: centrado si entra, desplazable en celulares chicos o con el teclado abierto
            Box(
                modifier = Modifier.fillMaxSize().padding(padding).imePadding(),
                contentAlignment = Alignment.Center
            ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                OutlinedTextField(
                    value = nombre,
                    onValueChange = { nombre = it },
                    label = { Text("Tu nombre") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { emailFocus.requestFocus() }),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it; tocadoEmail = true },
                    label = { Text("Email") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { passwordFocus.requestFocus() }),
                    singleLine = true,
                    isError = tocadoEmail && !emailValido,
                    supportingText = if (tocadoEmail && !emailValido) {
                        { Text("Ingresá un email válido") }
                    } else null,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().focusRequester(emailFocus)
                )

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; tocadoPassword = true },
                    label = { Text("Contraseña") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { confirmFocus.requestFocus() }),
                    singleLine = true,
                    isError = tocadoPassword && !passwordValida,
                    supportingText = if (tocadoPassword && !passwordValida) {
                        { Text("Mínimo 6 caracteres") }
                    } else {
                        { Text("Mínimo 6 caracteres", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().focusRequester(passwordFocus)
                )

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = passwordConfirm,
                    onValueChange = { passwordConfirm = it; tocadoConfirm = true },
                    label = { Text("Repetir contraseña") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        if (formularioValido && !cargando) {
                            emailRegistrado = email.trim()
                            vm.registrar(nombre, email.trim(), password) { verificacionEnviada = true }
                        }
                    }),
                    singleLine = true,
                    isError = tocadoConfirm && !passwordsCoinciden,
                    supportingText = if (tocadoConfirm && !passwordsCoinciden) {
                        { Text("Las contraseñas no coinciden") }
                    } else null,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().focusRequester(confirmFocus)
                )

                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall)
                }

                Spacer(Modifier.height(24.dp))

                Button(
                    onClick = {
                        emailRegistrado = email.trim()
                        vm.registrar(nombre, email.trim(), password) { verificacionEnviada = true }
                    },
                    enabled = !cargando && formularioValido,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (cargando) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    else Text("Crear cuenta", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 20.dp))

                OutlinedButton(
                    onClick = { vm.loginConGoogle(context) { onRegistroExitoso() } },
                    enabled = !cargando,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Continuar con Google", style = MaterialTheme.typography.titleSmall)
                }

                if (onIrALogin != null) {
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = onIrALogin) {
                        Text("¿Ya tenés cuenta? Iniciá sesión")
                    }
                }
            }
            } // Box
        }
    }
}
