package com.kosking.app.scanner.components

import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

@androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
@Composable
internal fun CamaraEscaner(
    onCodigo: (String) -> Unit,
    isYaDetecto: () -> Boolean,
    pausado: Boolean,
    buscandoProducto: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Referencias estables para no recrear objetos por frame
    val exec = remember { Executors.newSingleThreadExecutor() }
    val scanner = remember { BarcodeScanning.getClient() }
    val analysisHolder = remember { arrayOfNulls<ImageAnalysis>(1) }
    val onCodigoState = rememberUpdatedState(onCodigo)
    val isYaDetectoState = rememberUpdatedState(isYaDetecto)

    fun activarAnalyzer(ia: ImageAnalysis) {
        ia.setAnalyzer(exec) { proxy ->
            @androidx.camera.core.ExperimentalGetImage
            val media = proxy.image
            if (media != null && !isYaDetectoState.value()) {
                val img = InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees)
                scanner.process(img)
                    .addOnSuccessListener { codes ->
                        codes.firstOrNull { it.rawValue != null }
                            ?.rawValue?.let { onCodigoState.value(it) }
                    }
                    .addOnCompleteListener { proxy.close() }
            } else {
                proxy.close()
            }
        }
    }

    // Al salir de la pantalla se libera el lector de códigos y su hilo
    DisposableEffect(Unit) {
        onDispose {
            analysisHolder[0]?.clearAnalyzer()
            scanner.close()
            exec.shutdown()
        }
    }

    // Pausa/reanuda el analyzer según el estado — sin tocar la preview de cámara
    LaunchedEffect(pausado) {
        val ia = analysisHolder[0] ?: return@LaunchedEffect
        if (pausado) ia.clearAnalyzer() else activarAnalyzer(ia)
    }

    Box(modifier = modifier) {
        AndroidView(
            factory = { ctx ->
                val pv = PreviewView(ctx)
                val future = ProcessCameraProvider.getInstance(ctx)
                future.addListener({
                    val provider = future.get()
                    val preview = Preview.Builder().build()
                        .also { it.setSurfaceProvider(pv.surfaceProvider) }
                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                    analysisHolder[0] = analysis
                    if (!pausado) activarAnalyzer(analysis)
                    try {
                        provider.unbindAll()
                        provider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            analysis
                        )
                    } catch (_: Exception) {}
                }, ContextCompat.getMainExecutor(ctx))
                pv
            },
            modifier = Modifier.fillMaxSize()
        )

        if (buscandoProducto) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Color.White)
            }
        }
    }
}
