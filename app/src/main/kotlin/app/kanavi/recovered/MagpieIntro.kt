package app.kanavi.recovered

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.math.sin

@Composable
internal fun MagpieIntro(
    body: ImageBitmap,
    wing: ImageBitmap,
    pouch: ImageBitmap,
    modifier: Modifier,
    onFinished: () -> Unit,
) {
    val time = remember { Animatable(0f) }
    val finish by rememberUpdatedState(onFinished)
    LaunchedEffect(Unit) {
        time.animateTo(1f, tween(3400, easing = LinearEasing))
        finish()
    }
    fun progress(start: Float, end: Float) = ((time.value - start) / (end - start)).coerceIn(0f, 1f)
    val reveal = progress(.48f, .71f)
    val expand = progress(.64f, .94f)
    val shape = RoundedCornerShape(22.dp)
    BoxWithConstraints(
        modifier.clip(shape).background(Brush.radialGradient(listOf(Color(0xFFFFFAF8), Color(0xFFF9EAF2)))),
        contentAlignment = Alignment.Center,
    ) {
        val mascot = (maxWidth * .69f).coerceAtMost(260.dp)
        val edge = RoundedCornerShape(10.dp)
        Box(
            Modifier.size(mascot).offset(x = -mascot * .06f).graphicsLayer {
                alpha = 1f - progress(.66f, .92f)
                translationY = sin(time.value * 13f) * 2.dp.toPx()
            },
        ) {
            Image(wing, null, Modifier.fillMaxSize().graphicsLayer {
                scaleX = .36f
                scaleY = .36f
                translationX = size.width * .31f
                translationY = size.height * .18f
                rotationZ = -reveal * 24f
            })
            Image(body, null, Modifier.fillMaxSize())
            Image(pouch, null, Modifier.size(mascot * .29f).align(Alignment.BottomEnd)
                .offset(x = mascot * .12f))
        }
        if (reveal > 0f) {
            val width = mascot * .29f + (maxWidth * .89f - mascot * .29f) * expand
            val height = mascot * .38f + (maxHeight * .88f - mascot * .38f) * expand
            repeat(3) { index ->
                Box(Modifier.offset(x = mascot * .40f * (1f - expand) + (2 - index).dp * 4,
                    y = mascot * (.16f - reveal * .30f) * (1f - expand))
                    .size(width, height)
                    .graphicsLayer {
                        alpha = reveal
                        rotationZ = ((2 - index) * 6 - 4f) * (1f - expand)
                    }
                    .background(Color(0xFFFFFDFC), edge).border(1.dp, Color(0xFFE5D7B6), edge))
            }
        }
    }
}
