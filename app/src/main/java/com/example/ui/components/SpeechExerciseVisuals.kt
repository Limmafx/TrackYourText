package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.ActivePhaseSnapshot
import com.example.domain.ExerciseVisualKind
import com.example.domain.SpeechExercise
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioBg
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioPrimaryBlue
import kotlin.math.PI
import kotlin.math.sin

/**
 * Combines the studio anatomical illustration drawable with a live animated Compose Canvas phase pacer
 * tailored to each exercise type (breathing expansion, smile-tube oscillation, SOVT pitch wave, etc.).
 */
@Composable
fun SpeechExerciseVisualStage(
    exercise: SpeechExercise,
    phase: ActivePhaseSnapshot,
    isRunning: Boolean,
    overallProgress: Float,
    modifier: Modifier = Modifier
) {
    Surface(
        color = StudioBg,
        border = BorderStroke(1.dp, StudioOutline),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
            // 1. Studio Anatomical Technical Diagram (4:3)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                    .background(Color(0xFF141416))
            ) {
                Image(
                    painter = painterResource(id = exercise.illustrationRes),
                    contentDescription = exercise.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                // Subtle bottom vignette + live phase badge overlaid cleanly
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0xE6141416))
                            )
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = phase.phaseLabel.ifBlank { exercise.targetArea },
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            color = phaseAccentColor(exercise.visualKind, phase.phaseIndex).copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, phaseAccentColor(exercise.visualKind, phase.phaseIndex).copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "${phase.phaseRemainingSec}s",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = phaseAccentColor(exercise.visualKind, phase.phaseIndex),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            // 2. Live Animated Rhythm / Breath / Articulation Pacer Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val accent = phaseAccentColor(exercise.visualKind, phase.phaseIndex)
                    val p = if (isRunning) phase.phaseProgress else 0.5f

                    // Track background
                    drawRoundRect(
                        color = Color(0xFF232327),
                        size = size,
                        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                    )

                    when (exercise.visualKind) {
                        ExerciseVisualKind.BREATHING_448 -> {
                            // Smooth expanding (inhale) -> holding -> contracting (exhale) diaphragm bar
                            val level = when (phase.phaseIndex) {
                                0 -> p
                                1 -> 1f
                                else -> 1f - p
                            }.coerceIn(0.08f, 1f)
                            drawRoundRect(
                                brush = Brush.horizontalGradient(listOf(StudioPrimaryBlue, StudioEmerald)),
                                size = Size(size.width * level, size.height),
                                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                            )
                        }
                        ExerciseVisualKind.SMILE_TUBE, ExerciseVisualKind.JAW_RELEASE -> {
                            // Symmetrical outward expansion (Smile/Lion) vs inward contraction (Tube/Lemon)
                            val spread = if (phase.phaseIndex == 0) {
                                0.35f + 0.65f * p
                            } else {
                                1f - 0.65f * p
                            }.coerceIn(0.20f, 1f)
                            val barW = size.width * spread
                            val left = (size.width - barW) / 2f
                            drawRoundRect(
                                color = accent.copy(alpha = 0.35f),
                                topLeft = Offset(left, 4.dp.toPx()),
                                size = Size(barW, size.height - 8.dp.toPx()),
                                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                            )
                            drawRoundRect(
                                color = accent,
                                topLeft = Offset(left, 4.dp.toPx()),
                                size = Size(barW, size.height - 8.dp.toPx()),
                                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                                style = Stroke(width = 2.dp.toPx())
                            )
                        }
                        ExerciseVisualKind.STRAW_SOVT, ExerciseVisualKind.LIP_TRILL -> {
                            // Live acoustic pitch siren / vibration wave
                            val wavePath = Path()
                            val midY = size.height / 2f
                            val amp = if (phase.phaseIndex == 0) size.height * 0.12f else size.height * 0.34f
                            val freq = if (exercise.visualKind == ExerciseVisualKind.LIP_TRILL) 10f else 3.5f
                            val phaseShift = p * 2f * PI.toFloat()
                            val steps = 48
                            for (i in 0..steps) {
                                val frac = i.toFloat() / steps
                                val x = frac * size.width
                                val env = sin(frac * PI.toFloat())
                                val y = midY + sin(frac * freq * PI.toFloat() + phaseShift) * amp * env
                                if (i == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
                            }
                            drawPath(
                                path = wavePath,
                                color = accent,
                                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                        ExerciseVisualKind.CORK_SPEAKING, ExerciseVisualKind.TONGUE_RIDGE, ExerciseVisualKind.TWISTERS -> {
                            // Precision segmented progress bar for active drill phase + overall progress
                            drawRoundRect(
                                color = accent.copy(alpha = 0.25f),
                                size = Size(size.width * overallProgress.coerceIn(0f, 1f), size.height),
                                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                            )
                            drawRoundRect(
                                color = accent,
                                topLeft = Offset(0f, size.height - 5.dp.toPx()),
                                size = Size(size.width * p.coerceIn(0.05f, 1f), 5.dp.toPx()),
                                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun phaseAccentColor(kind: ExerciseVisualKind, phaseIndex: Int): Color = when (kind) {
    ExerciseVisualKind.BREATHING_448 -> when (phaseIndex) {
        0 -> StudioPrimaryBlue
        1 -> StudioAmber
        else -> StudioEmerald
    }
    ExerciseVisualKind.SMILE_TUBE, ExerciseVisualKind.JAW_RELEASE ->
        if (phaseIndex == 0) StudioPrimaryBlue else StudioCyan
    ExerciseVisualKind.CORK_SPEAKING ->
        if (phaseIndex == 0) StudioAmber else StudioEmerald
    else -> StudioPrimaryBlue
}
