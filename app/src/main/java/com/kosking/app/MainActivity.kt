package com.kosking.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import dagger.hilt.android.AndroidEntryPoint
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.runtime.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.kosking.app.datos.PreferenciasRepository
import com.kosking.app.navegacion.KoskingNavHost
import com.kosking.app.ajustes.PantallaBloqueo
import com.kosking.app.ui.theme.KoskingTheme
import java.util.Calendar

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val pedirPermisoNotif = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* si acepta, las notificaciones ya funcionan automáticamente */ }

    private val _accionWidget = mutableStateOf<String?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        _accionWidget.value = intent.getStringExtra("accion")
    }

    private var startupCompleto by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen().setKeepOnScreenCondition { !startupCompleto }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        habilitarPersistenciaOffline()
        pedirPermisoNotificacionSiNecesario()
        _accionWidget.value = intent?.getStringExtra("accion")
        setContent {
            val context = this
            var tema by remember { mutableStateOf(PreferenciasRepository.getTema(context)) }
            val esDark = when (tema) {
                "claro" -> false
                "oscuro" -> true
                else -> isSystemInDarkTheme()
            }
            // Bloqueo por PIN: se activa al iniciar y al volver desde segundo plano
            var bloqueado by remember {
                mutableStateOf(PreferenciasRepository.isPinHabilitado(context))
            }
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_STOP &&
                        PreferenciasRepository.isPinHabilitado(context)) {
                        bloqueado = true
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }
            val accion by _accionWidget
            KoskingTheme(darkTheme = esDark) {
                // Surface raíz: da el color de texto del tema a todas las pantallas
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    if (bloqueado) {
                        PantallaBloqueo(onDesbloqueado = { bloqueado = false })
                    } else {
                        KoskingNavHost(
                            onTemaChanged = { tema = it },
                            abrirEscaner = accion == "escaner",
                            onEscanerConsumido = { _accionWidget.value = null },
                            onStartupCompleto = { startupCompleto = true }
                        )
                    }
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun habilitarPersistenciaOffline() {
        // setPersistenceEnabled es deprecated en Firestore 25+ pero sigue funcionando
        // La API nueva (memoryCacheSettings / persistentCacheSettings) requiere SDK 24.4+
        val settings = FirebaseFirestoreSettings.Builder()
            .setPersistenceEnabled(true)
            .build()
        FirebaseFirestore.getInstance().firestoreSettings = settings
    }

    private fun pedirPermisoNotificacionSiNecesario() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                pedirPermisoNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

}
