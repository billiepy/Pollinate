package com.music.bitchord.ui.chats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class BlobPalette(
    val bgTop: Color,
    val bgBottom: Color,
    val bodyTop: Color,
    val bodyBottom: Color,
    val accent: Color,
)

private val BlobPalettes = listOf(
    BlobPalette(
        bgTop = Color(0xFFE7EEFF),
        bgBottom = Color(0xFFCDE0FF),
        bodyTop = Color(0xFF4F8CFF),
        bodyBottom = Color(0xFF2855D6),
        accent = Color(0xFF9AC0FF),
    ),
    BlobPalette(
        bgTop = Color(0xFFFFEAF2),
        bgBottom = Color(0xFFFFD0E0),
        bodyTop = Color(0xFFFF5E8E),
        bodyBottom = Color(0xFFD8275D),
        accent = Color(0xFFFFA9C3),
    ),
    BlobPalette(
        bgTop = Color(0xFFE6FAEE),
        bgBottom = Color(0xFFC3F2D6),
        bodyTop = Color(0xFF34C77B),
        bodyBottom = Color(0xFF148C50),
        accent = Color(0xFF8BE8B5),
    ),
    BlobPalette(
        bgTop = Color(0xFFF3EBFF),
        bgBottom = Color(0xFFDFCCFF),
        bodyTop = Color(0xFFA259FF),
        bodyBottom = Color(0xFF6B2AD6),
        accent = Color(0xFFCFB0FF),
    ),
    BlobPalette(
        bgTop = Color(0xFFFFF3E0),
        bgBottom = Color(0xFFFFDFB5),
        bodyTop = Color(0xFFFF952B),
        bodyBottom = Color(0xFFD65E09),
        accent = Color(0xFFFFC480),
    ),
    BlobPalette(
        bgTop = Color(0xFFE3F8FC),
        bgBottom = Color(0xFFBDECF7),
        bodyTop = Color(0xFF20B9D6),
        bodyBottom = Color(0xFF0A7D9B),
        accent = Color(0xFF84E0F2),
    ),
)

private class SeededRng(seed: String) {
    private var state: Long = fnv1a64(seed)

    fun nextLong(): Long {
        state += -7046029254386353131L // 0x9E3779B97F4A7C15
        var z = state
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -7723592293110705685L
        return z xor (z ushr 31)
    }

    fun nextFloat(): Float = ((nextLong() ushr 40).toInt() and 0xFFFFFF) / 16777216f

    fun nextRange(min: Float, max: Float): Float = min + (max - min) * nextFloat()

    fun nextInt(bound: Int): Int = (((nextLong() ushr 1) % bound).toInt()).let {
        if (it < 0) it + bound else it
    }

    companion object {
        private fun fnv1a64(text: String): Long {
            var h = -3750763034362895579L
            for (ch in text) {
                h = (h xor ch.code.toLong()) * 1099511628211L
            }
            return if (h == 0L) 0x517CC1B727220A95L else h
        }
    }
}

private data class BlobSpec(
    val palette: BlobPalette,
    val lobes: Int,
    val radii: List<Float>,
    val rotationRad: Float,
    val eyeSpread: Float,
    val eyeYOffset: Float,
    val eyeRadius: Float,
    val smileWidth: Float,
    val smileCurve: Float,
    val hasBlush: Boolean,
)

private fun buildBlobSpec(seed: String): BlobSpec {
    val rng = SeededRng(seed.ifBlank { "Pollinate" })
    val palette = BlobPalettes[rng.nextInt(BlobPalettes.size)]
    val lobes = 6 + rng.nextInt(4) // 6..9 lobes
    val radii = List(lobes) { rng.nextRange(0.76f, 1.0f) }
    return BlobSpec(
        palette = palette,
        lobes = lobes,
        radii = radii,
        rotationRad = rng.nextRange(0f, (2f * PI).toFloat()),
        eyeSpread = rng.nextRange(0.15f, 0.21f),
        eyeYOffset = rng.nextRange(-0.08f, 0.02f),
        eyeRadius = rng.nextRange(0.062f, 0.082f),
        smileWidth = rng.nextRange(0.11f, 0.17f),
        smileCurve = rng.nextRange(0.05f, 0.11f),
        hasBlush = rng.nextFloat() > 0.35f,
    )
}

/**
 * Deterministic offline Blobatar-style avatar rendered purely on a Compose [Canvas]
 * from [seed]. Performs zero network calls.
 */
@Composable
fun BlobAvatar(
    seed: String,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
) {
    val spec = remember(seed) { buildBlobSpec(seed) }
    val dark = isChatDarkTheme()
    val borderColor = if (dark) {
        Color.White.copy(alpha = 0.14f)
    } else {
        Color.Black.copy(alpha = 0.10f)
    }

    Canvas(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .border(0.6.dp, borderColor, CircleShape),
    ) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val baseRadius = minOf(w, h) * 0.38f

        // Background gradient
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(spec.palette.bgTop, spec.palette.bgBottom),
            ),
        )

        // Smooth closed organic blob using Catmull-Rom -> cubic Bezier conversion
        val points = List(spec.lobes) { i ->
            val angle = spec.rotationRad + (2f * PI.toFloat() * i / spec.lobes)
            val r = baseRadius * spec.radii[i]
            Offset(
                x = cx + cos(angle) * r,
                y = cy + sin(angle) * r,
            )
        }
        val blobPath = smoothClosedBlobPath(points)
        drawPath(
            path = blobPath,
            brush = Brush.verticalGradient(
                colors = listOf(spec.palette.bodyTop, spec.palette.bodyBottom),
                startY = cy - baseRadius,
                endY = cy + baseRadius,
            ),
        )

        // Subtle inner highlight blob
        drawCircle(
            color = spec.palette.accent.copy(alpha = 0.35f),
            radius = baseRadius * 0.34f,
            center = Offset(cx - baseRadius * 0.24f, cy - baseRadius * 0.28f),
        )

        // Expressive eyes + optional blush + smile
        val eyeY = cy + h * spec.eyeYOffset
        val dx = w * spec.eyeSpread
        val er = minOf(w, h) * spec.eyeRadius

        if (spec.hasBlush && minOf(w, h) >= 36f) {
            val blushColor = Color(0xFFFF7A9A).copy(alpha = 0.38f)
            drawCircle(blushColor, radius = er * 1.1f, center = Offset(cx - dx * 1.4f, eyeY + er * 1.55f))
            drawCircle(blushColor, radius = er * 1.1f, center = Offset(cx + dx * 1.4f, eyeY + er * 1.55f))
        }

        val eyeColor = Color(0xFF16161A)
        drawCircle(color = eyeColor, radius = er, center = Offset(cx - dx, eyeY))
        drawCircle(color = eyeColor, radius = er, center = Offset(cx + dx, eyeY))

        if (minOf(w, h) >= 32f) {
            val shineR = (er * 0.34f).coerceAtLeast(1f)
            drawCircle(Color.White, radius = shineR, center = Offset(cx - dx - er * 0.25f, eyeY - er * 0.28f))
            drawCircle(Color.White, radius = shineR, center = Offset(cx + dx - er * 0.25f, eyeY - er * 0.28f))
        }

        if (minOf(w, h) >= 34f) {
            val smileHalf = w * spec.smileWidth * 0.5f
            val smileY = eyeY + er * 1.65f
            val smilePath = Path().apply {
                moveTo(cx - smileHalf, smileY)
                quadraticTo(cx, smileY + h * spec.smileCurve, cx + smileHalf, smileY)
            }
            drawPath(
                path = smilePath,
                color = eyeColor,
                style = Stroke(
                    width = (minOf(w, h) * 0.042f).coerceAtLeast(1.4f),
                    cap = StrokeCap.Round,
                ),
            )
        }
    }
}

private fun smoothClosedBlobPath(points: List<Offset>): Path {
    val path = Path()
    val n = points.size
    if (n < 3) return path

    fun at(index: Int): Offset = points[((index % n) + n) % n]

    path.moveTo(points[0].x, points[0].y)
    for (i in 0 until n) {
        val p0 = at(i - 1)
        val p1 = at(i)
        val p2 = at(i + 1)
        val p3 = at(i + 2)
        val c1 = Offset(
            x = p1.x + (p2.x - p0.x) / 6f,
            y = p1.y + (p2.y - p0.y) / 6f,
        )
        val c2 = Offset(
            x = p2.x - (p3.x - p1.x) / 6f,
            y = p2.y - (p3.y - p1.y) / 6f,
        )
        path.cubicTo(c1.x, c1.y, c2.x, c2.y, p2.x, p2.y)
    }
    path.close()
    return path
}
