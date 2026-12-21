package id.tsi.imip.workcalendar.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import id.tsi.imip.workcalendar.R
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Animasi pembuka logo IMIP (±3,5 detik, ketuk untuk melewati):
 * 1) logo membesar + muncul, sekaligus tersapu dari kiri ke kanan mengikuti lengkung oranye;
 * 2) tulisan "KALENDER" naik dan muncul;
 * 3) layar memudar ke aplikasi.
 */
@Composable
fun SplashOverlay(onFinished: () -> Unit) {
    val finish by rememberUpdatedState(onFinished)
    val logoAlpha = remember { Animatable(0f) }
    val logoScale = remember { Animatable(0.86f) }
    val reveal = remember { Animatable(0f) }
    val wordAlpha = remember { Animatable(0f) }
    val wordShift = remember { Animatable(24f) }
    val screenAlpha = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        val a = launch { logoAlpha.animateTo(1f, tween(700, easing = LinearOutSlowInEasing)) }
        val b = launch { logoScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessVeryLow)) }
        reveal.animateTo(1f, tween(1300, easing = FastOutSlowInEasing))
        val w1 = async { wordAlpha.animateTo(1f, tween(600)) }
        val w2 = async { wordShift.animateTo(0f, tween(700, easing = FastOutSlowInEasing)) }
        w1.await(); w2.await(); a.join(); b.join()
        delay(1100)
        screenAlpha.animateTo(0f, tween(450))
        finish()
    }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = screenAlpha.value }
            .background(MaterialTheme.colorScheme.background)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { finish() },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp)) {
            Image(
                painter = painterResource(R.drawable.imip_logo_header),
                contentDescription = "Logo IMIP – Indonesia Morowali Industrial Park",
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = logoAlpha.value
                        scaleX = logoScale.value
                        scaleY = logoScale.value
                    }
                    .clipToBounds()
                    .drawWithContent {
                        clipRect(right = size.width * reveal.value) { this@drawWithContent.drawContent() }
                    },
            )
            Spacer(Modifier.height(20.dp))
            Image(
                painter = painterResource(R.drawable.imip_word_kalender),
                contentDescription = "Kalender",
                modifier = Modifier
                    .fillMaxWidth(0.5f)
                    .graphicsLayer {
                        alpha = wordAlpha.value
                        translationY = wordShift.value * density
                    },
            )
        }
        Text(
            "Aplikasi pribadi • bukan aplikasi resmi perusahaan",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
                .graphicsLayer { alpha = wordAlpha.value },
        )
    }
}
