package com.example.ui.chat.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.withSaveLayer

@Composable
fun CompactIcon(icon: ImageVector, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(34.dp).clip(CircleShape).clickable(onClick = onClick),
    ) {
        Icon(icon, null, tint = Color(0xFFCFCFCF), modifier = Modifier.size(20.dp))
    }
}

val gradientColors = listOf(
    Color(0xFF4285F4), Color(0xFF9B72CB), Color(0xFFD96570),
    Color(0xFFF9AB55), Color(0xFF4285F4), // loop back to the first color
)

fun Modifier.aiGlow(
    glowColor: Color = Color(0xFF8AB4F8),
    blurRadius: Dp = 18.dp,
    cornerRadius: Dp = 28.dp,
) = this.drawBehind {
    val blurPx = blurRadius.toPx()
    val frameworkPaint = Paint().asFrameworkPaint().apply {
        isAntiAlias = true
        color = android.graphics.Color.TRANSPARENT
        setShadowLayer(blurPx, 0f, 0f, glowColor.toArgb()) // the soft halo
    }
    try {
        drawIntoCanvas { canvas ->
            canvas.nativeCanvas.drawRoundRect(
                0f, 0f, size.width, size.height,
                cornerRadius.toPx(), cornerRadius.toPx(), frameworkPaint,
            )
        }
    } catch (e: Throwable) {
        // Safe fallback to prevent crash on emulators with limited/no canvas shadow support
    }
}

fun Modifier.gradientGlow(
    colors: List<Color>,
    blurRadius: Dp = 22.dp,
    cornerRadius: Dp = 28.dp,
    alpha: Float = 0.45f,
) = this.drawWithCache {
    val blurPx = blurRadius.toPx()
    val radiusPx = cornerRadius.toPx()
    
    val paint = if (blurPx > 0f) {
        android.graphics.Paint().apply {
            isAntiAlias = true
            shader = android.graphics.SweepGradient(
                size.width / 2f,
                size.height / 2f,
                colors.map { it.copy(alpha = alpha).toArgb() }.toIntArray(),
                null
            )
            maskFilter = android.graphics.BlurMaskFilter(blurPx, android.graphics.BlurMaskFilter.Blur.NORMAL)
        }
    } else null

    onDrawBehind {
        if (paint != null) {
            try {
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawRoundRect(
                        0f, 0f, size.width, size.height,
                        radiusPx, radiusPx, paint
                    )
                }
            } catch (e: Throwable) {
                // Safe fallback to prevent crash on emulators with limited/no BlurMaskFilter hardware acceleration
            }
        }
    }
}

fun Modifier.drawAnimatedBorder(
    strokeWidth: Dp,
    shape: Shape,
    brush: Brush = Brush.sweepGradient(gradientColors),
    durationMillis: Int = 4000,
) = composed {
    val transition = rememberInfiniteTransition(label = "border")
    val angle by transition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "angle",
    )
    
    Modifier.drawWithCache {
        val strokeWidthPx = strokeWidth.toPx()
        val paint = Paint().apply {
            style = PaintingStyle.Stroke
            this.strokeWidth = strokeWidthPx * 2
        }
        val saveLayerPaint = Paint()
        val shaderPaint = Paint().apply {
            blendMode = BlendMode.SrcIn
        }
        
        onDrawWithContent {
            drawContent()
            try {
                drawIntoCanvas { canvas ->
                    val outline = shape.createOutline(size, layoutDirection, this)
                    canvas.withSaveLayer(size.toRect(), saveLayerPaint) {
                        // Destination: Draw the shape outline
                        canvas.drawOutline(outline, paint)
                        
                        // Source: Draw the sweep gradient with BlendMode.SrcIn
                        canvas.save()
                        canvas.translate(size.width / 2f, size.height / 2f)
                        canvas.rotate(angle)
                        canvas.translate(-size.width / 2f, -size.height / 2f)
                        
                        brush.applyTo(size, shaderPaint, 1f)
                        canvas.drawRect(size.toRect(), shaderPaint)
                        canvas.restore()
                    }
                }
            } catch (e: Throwable) {
                // Safe fallback to prevent crash on older APIs or limited graphics drivers
            }
        }
    }
}

@Composable
fun GlowingBorderBox(content: @Composable () -> Unit) {
    val transition = rememberInfiniteTransition(label = "glow")
    val angle by transition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(4000, easing = LinearEasing)),
        label = "angle",
    )
    val brush = Brush.sweepGradient(
        listOf(Color(0xFF4285F4), Color(0xFF9B72CB), Color(0xFFD96570), Color(0xFF4285F4))
    )
    Box(
        Modifier
            .drawBehind { rotate(angle) { drawCircle(brush, radius = size.maxDimension) } }
            .padding(2.dp)                  // thickness of the glowing edge
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF171717)),
    ) { content() }
}

@Composable
fun BloomContainer(
    isActive: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    if (isActive) {
        Box(
            modifier = modifier
                .padding(8.dp)
                .drawBehind {
                    // Thin and subtle modern silver-white bloom/glow rings
                    drawCircle(
                        color = Color(0xFFFFFFFF).copy(alpha = 0.04f),
                        radius = size.minDimension / 2f + 6.dp.toPx()
                    )
                    drawCircle(
                        color = Color(0xFFE2E8F0).copy(alpha = 0.10f),
                        radius = size.minDimension / 2f + 4.dp.toPx()
                    )
                    drawCircle(
                        color = Color(0xFFCBD5E1).copy(alpha = 0.20f),
                        radius = size.minDimension / 2f + 2.dp.toPx()
                    )
                    drawCircle(
                        color = Color(0xFFFFFFFF).copy(alpha = 0.60f),
                        radius = size.minDimension / 2f + 0.5.dp.toPx()
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    } else {
        Box(
            modifier = modifier.padding(8.dp),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}
