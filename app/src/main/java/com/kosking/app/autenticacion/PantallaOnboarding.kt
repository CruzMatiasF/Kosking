package com.kosking.app.autenticacion

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import kotlinx.coroutines.launch

private data class SlideOnboarding(
    val emoji: String,
    val titulo: String,
    val descripcion: String
)

private val slides = listOf(
    SlideOnboarding(
        emoji = "📒",
        titulo = "Chau cuaderno",
        descripcion = "Con el cuaderno siempre hay dudas: quién pagó, cuánto falta, qué se borró. Con Kosking ves la deuda de cada cliente en segundos, siempre actualizada."
    ),
    SlideOnboarding(
        emoji = "✍️",
        titulo = "Anotar es fácil",
        descripcion = "Buscás al cliente, escribís el monto y listo. En segundos queda registrado. Sin errores, sin hojas perdidas."
    ),
    SlideOnboarding(
        emoji = "🏪",
        titulo = "Tu negocio, en orden",
        descripcion = "Empezás gratis, con hasta 5 clientes con fiado. Si querés más, probá Premium 90 días sin tarjeta y después elegís si seguís."
    )
)

@Composable
fun PantallaOnboarding(
    onLoginExitoso: () -> Unit,
    onSaltar: () -> Unit,
    vm: AuthViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val cargando by vm.cargando.collectAsState()
    val error by vm.error.collectAsState()
    val pagerState = rememberPagerState(pageCount = { slides.size })
    val scope = rememberCoroutineScope()
    val esUltimaSlide = pagerState.currentPage == slides.size - 1

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { pagina ->
            SlideContent(slide = slides[pagina])
        }

        // Saltar — arriba a la derecha
        if (!esUltimaSlide) {
            TextButton(
                onClick = onSaltar,
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 48.dp, end = 16.dp)
            ) {
                Text("Saltar", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // Dots + botón — abajo
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Dots indicador
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(slides.size) { i ->
                    val color by animateColorAsState(
                        if (i == pagerState.currentPage) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant,
                        label = "dot_color"
                    )
                    val width = if (i == pagerState.currentPage) 24.dp else 8.dp
                    Box(
                        modifier = Modifier
                            .height(8.dp)
                            .width(width)
                            .clip(CircleShape)
                            .background(color)
                    )
                }
            }

            // Botón acción
            Button(
                onClick = {
                    if (esUltimaSlide) {
                        vm.loginConGoogle(context) { onLoginExitoso() }
                    } else {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    }
                },
                enabled = !cargando,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (cargando) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                else Text(
                    if (esUltimaSlide) "Continuar con Google" else "Siguiente",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            if (esUltimaSlide) {
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun SlideContent(slide: SlideOnboarding) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            slide.emoji,
            fontSize = 80.sp,
            modifier = Modifier.padding(bottom = 32.dp)
        )
        Text(
            slide.titulo,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = 16.dp)
        )
        Text(
            slide.descripcion,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            lineHeight = 26.sp
        )
    }
}
