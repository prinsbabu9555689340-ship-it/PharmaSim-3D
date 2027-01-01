package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.FormulationRecipe
import com.example.data.roundToOneDecimal
import com.example.domain.WeighingState
import com.example.ui.theme.LabAmber
import com.example.ui.theme.LabCrimson
import com.example.ui.theme.LabEmerald
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PowderApiColor
import com.example.ui.theme.PowderBinderColor
import com.example.ui.theme.PowderDiluentColor
import com.example.ui.theme.PowderDisintegrantColor
import com.example.ui.theme.PowderLubricantColor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun roleColor(role: String): Color = when (role.lowercase()) {
    "api" -> PowderApiColor
    "binder" -> PowderBinderColor
    "diluent" -> PowderDiluentColor
    "disintegrant" -> PowderDisintegrantColor
    "lubricant" -> PowderLubricantColor
    else -> PowderApiColor
}

/**
 * Interactive 3D-styled graduated glass beaker resting on a digital analytical weighing scale.
 * Animates layered powders rising smoothly and pouring particle streams when a jar is held.
 */
@Composable
fun BeakerWeighingScaleCanvas(
    targetRecipe: FormulationRecipe,
    pouredApiMg: Double,
    pouredBinderMg: Double,
    pouredDiluentMg: Double,
    pouredDisintegrantMg: Double,
    pouredLubricantMg: Double,
    activePourRole: String?,
    overallStatus: WeighingState,
    modifier: Modifier = Modifier
) {
    val totalTarget = targetRecipe.totalWeightMg.coerceAtLeast(1.0)
    val maxScale = (totalTarget * 1.25).coerceAtLeast(1.0)

    val animApi by animateFloatAsState(
        targetValue = (pouredApiMg / maxScale).toFloat().coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 260f),
        label = "api_fill"
    )
    val animBinder by animateFloatAsState(
        targetValue = (pouredBinderMg / maxScale).toFloat().coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 260f),
        label = "binder_fill"
    )
    val animDiluent by animateFloatAsState(
        targetValue = (pouredDiluentMg / maxScale).toFloat().coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 260f),
        label = "diluent_fill"
    )
    val animDis by animateFloatAsState(
        targetValue = (pouredDisintegrantMg / maxScale).toFloat().coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 260f),
        label = "dis_fill"
    )
    val animLub by animateFloatAsState(
        targetValue = (pouredLubricantMg / maxScale).toFloat().coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 260f),
        label = "lub_fill"
    )

    val currentTotal = (pouredApiMg + pouredBinderMg + pouredDiluentMg + pouredDisintegrantMg + pouredLubricantMg)
        .roundToOneDecimal()
    val statusColor = when (overallStatus) {
        WeighingState.UNDERFILLED -> LabAmber
        WeighingState.EXACT -> LabEmerald
        WeighingState.OVERFILLED -> LabCrimson
    }

    val infiniteTransition = rememberInfiniteTransition(label = "pour_particles")
    val pourPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(520, easing = LinearEasing), RepeatMode.Restart),
        label = "pour_phase"
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val onSurface = MaterialTheme.colorScheme.onSurface

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 2.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "3D ANALYTICAL BALANCE",
                    style = MaterialTheme.typography.labelSmall,
                    color = primaryColor
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = statusColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = overallStatus.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
            ) {
                val w = size.width
                val h = size.height
                val cx = w / 2f

                // Scale Base (3D Stainless Steel Perspective Platform)
                val baseW = w * 0.72f
                val baseTopY = h * 0.73f
                val baseH = h * 0.23f
                val baseLeft = cx - baseW / 2f

                // Soft bench shadow
                drawOval(
                    color = Color.Black.copy(alpha = 0.10f),
                    topLeft = Offset(baseLeft - 14f, h * 0.90f),
                    size = Size(baseW + 28f, 22f)
                )

                // Top pan plate
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFFE2EBEF), Color(0xFFB5C7CE))
                    ),
                    topLeft = Offset(cx - baseW * 0.42f, baseTopY - 12f),
                    size = Size(baseW * 0.84f, 18f),
                    cornerRadius = CornerRadius(12f, 12f)
                )

                // Scale body front
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF263B44), Color(0xFF132229))
                    ),
                    topLeft = Offset(baseLeft, baseTopY),
                    size = Size(baseW, baseH),
                    cornerRadius = CornerRadius(18f, 18f)
                )

                // Digital LCD bezel inside scale body
                val lcdW = baseW * 0.56f
                val lcdH = baseH * 0.56f
                val lcdLeft = cx - lcdW / 2f
                val lcdTop = baseTopY + baseH * 0.22f
                drawRoundRect(
                    color = Color(0xFF0A161A),
                    topLeft = Offset(lcdLeft, lcdTop),
                    size = Size(lcdW, lcdH),
                    cornerRadius = CornerRadius(8f, 8f)
                )
                // Glowing LCD underline matching status
                drawRoundRect(
                    color = statusColor,
                    topLeft = Offset(lcdLeft + 8f, lcdTop + lcdH - 6f),
                    size = Size(lcdW - 16f, 3.5f),
                    cornerRadius = CornerRadius(2f, 2f)
                )

                // 3D Borosilicate Glass Beaker geometry
                val beakerW = w * 0.42f
                val beakerLeft = cx - beakerW / 2f
                val beakerRight = cx + beakerW / 2f
                val beakerTop = h * 0.14f
                val beakerBottom = baseTopY - 8f
                val beakerH = beakerBottom - beakerTop

                val beakerPath = Path().apply {
                    moveTo(beakerLeft - 6f, beakerTop)
                    lineTo(beakerLeft, beakerTop + 12f)
                    lineTo(beakerLeft + 4f, beakerBottom - 10f)
                    quadraticTo(beakerLeft + 6f, beakerBottom, beakerLeft + 20f, beakerBottom)
                    lineTo(beakerRight - 20f, beakerBottom)
                    quadraticTo(beakerRight - 6f, beakerBottom, beakerRight - 4f, beakerBottom - 10f)
                    lineTo(beakerRight, beakerTop + 12f)
                    lineTo(beakerRight + 6f, beakerTop)
                    close()
                }

                // Back glass fill
                drawPath(
                    path = beakerPath,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xFFD5E9EE).copy(alpha = 0.45f),
                            Color.White.copy(alpha = 0.72f),
                            Color(0xFFBBD7DE).copy(alpha = 0.45f)
                        ),
                        startX = beakerLeft,
                        endX = beakerRight
                    )
                )

                // Stacked powder layers clipped inside beaker
                val layers = listOf(
                    Pair(animApi, PowderApiColor),
                    Pair(animDiluent, PowderDiluentColor),
                    Pair(animBinder, PowderBinderColor),
                    Pair(animDis, PowderDisintegrantColor),
                    Pair(animLub, PowderLubricantColor)
                )

                clipPath(beakerPath) {
                    var currentY = beakerBottom
                    val drawableH = beakerH * 0.88f
                    layers.forEach { (fraction, layerColor) ->
                        if (fraction > 0.002f) {
                            val layerH = (fraction * drawableH).coerceAtLeast(3f)
                            val topY = currentY - layerH
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        layerColor.copy(alpha = 0.88f),
                                        layerColor,
                                        layerColor.copy(alpha = 0.72f)
                                    ),
                                    startX = beakerLeft,
                                    endX = beakerRight
                                ),
                                topLeft = Offset(beakerLeft - 4f, topY),
                                size = Size(beakerW + 8f, layerH + 2f)
                            )
                            // Top 3D meniscus ellipse for top surface depth
                            drawOval(
                                color = Color.White.copy(alpha = 0.25f),
                                topLeft = Offset(beakerLeft + 4f, topY - 4f),
                                size = Size(beakerW - 8f, 8f)
                            )
                            currentY = topY
                        }
                    }

                    // Active powder pouring stream from above
                    if (activePourRole != null) {
                        val streamColor = roleColor(activePourRole)
                        drawLine(
                            color = streamColor.copy(alpha = 0.75f),
                            start = Offset(cx, 0f),
                            end = Offset(cx, currentY),
                            strokeWidth = 10f,
                            cap = StrokeCap.Round
                        )
                        for (i in 0..7) {
                            val t = (pourPhase + i * 0.125f) % 1f
                            val py = t * currentY
                            val px = cx + sin(t * PI * 4 + i).toFloat() * 14f
                            drawCircle(
                                color = streamColor,
                                radius = 4.5f,
                                center = Offset(px, py)
                            )
                        }
                    }
                }

                // Target dashed line at exact 100% total target weight
                val targetLineY = beakerBottom - (totalTarget / maxScale).toFloat() * (beakerH * 0.88f)
                drawLine(
                    color = LabEmerald,
                    start = Offset(beakerLeft - 14f, targetLineY),
                    end = Offset(beakerRight + 14f, targetLineY),
                    strokeWidth = 2.5f
                )
                drawCircle(color = LabEmerald, radius = 4.5f, center = Offset(beakerLeft - 14f, targetLineY))
                drawCircle(color = LabEmerald, radius = 4.5f, center = Offset(beakerRight + 14f, targetLineY))

                // Beaker graduation ticks
                for (step in 1..4) {
                    val ty = beakerBottom - (beakerH * 0.18f * step)
                    val tickLen = if (step % 2 == 0) 24f else 14f
                    drawLine(
                        color = Color(0xFF4B626B).copy(alpha = 0.65f),
                        start = Offset(beakerLeft + 10f, ty),
                        end = Offset(beakerLeft + 10f + tickLen, ty),
                        strokeWidth = 2f
                    )
                }

                // Glass rim & specular highlight
                drawPath(
                    path = beakerPath,
                    color = Color(0xFF4E6E78),
                    style = Stroke(width = 3.2f)
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.85f),
                    start = Offset(beakerLeft + 16f, beakerTop + 20f),
                    end = Offset(beakerLeft + 18f, beakerBottom - 20f),
                    strokeWidth = 5f,
                    cap = StrokeCap.Round
                )
            }

            // Digital Readout Pill overlapping nicely beneath the canvas
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(surfaceVariant.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "NET WEIGHT",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "$currentTotal mg",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "TARGET TOTAL",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${targetRecipe.totalWeightMg} mg",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.titleMedium,
                        color = onSurface
                    )
                }
            }
        }
    }
}

/**
 * Animated visual diagram for each of the 5 tablet manufacturing stages.
 */
@Composable
fun ManufacturingStageDiagram(
    stepIndex: Int,
    method: String,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "stage_anim")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "stage_phase"
    )
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
        label = "stage_spin"
    )

    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(140.dp)
            .background(
                Brush.verticalGradient(
                    listOf(
                        primary.copy(alpha = 0.08f),
                        secondary.copy(alpha = 0.05f)
                    )
                ),
                RoundedCornerShape(16.dp)
            )
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f

        when (stepIndex) {
            0 -> {
                // Stage 1: Weighing & Sieving Mesh Animation
                val sieveW = 180f
                val shake = sin(spin * PI / 180f * 3f).toFloat() * 10f
                drawRoundRect(
                    color = primary,
                    topLeft = Offset(cx - sieveW / 2f + shake, 34f),
                    size = Size(sieveW, 24f),
                    cornerRadius = CornerRadius(10f, 10f)
                )
                for (i in 0..8) {
                    val x = cx - sieveW / 2f + 16f + i * 18f + shake
                    drawLine(Color.White.copy(alpha = 0.7f), Offset(x, 38f), Offset(x, 54f), 2f)
                }
                // Falling sieved particles
                for (i in 0..10) {
                    val x = cx - 68f + i * 13.5f
                    val y = 66f + ((phase * 58f + i * 17f) % 52f)
                    drawCircle(
                        color = if (i % 2 == 0) PowderApiColor else PowderDiluentColor,
                        radius = 4f,
                        center = Offset(x, y)
                    )
                }
                // Collection tray
                drawRoundRect(
                    color = Color(0xFF475569),
                    topLeft = Offset(cx - 105f, size.height - 26f),
                    size = Size(210f, 12f),
                    cornerRadius = CornerRadius(6f, 6f)
                )
            }
            1 -> {
                // Stage 2: Mixing & Granulation (Wet / Dry / Direct)
                val bowlW = 200f
                drawArc(
                    color = Color(0xFF64748B).copy(alpha = 0.35f),
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset(cx - bowlW / 2f, 22f),
                    size = Size(bowlW, 100f)
                )
                val angleRad = spin * PI / 180.0
                for (i in 0..7) {
                    val a = angleRad + i * (PI / 4.0)
                    val px = cx + cos(a).toFloat() * 54f
                    val py = 82f + sin(a).toFloat() * 18f
                    val c = when {
                        method.contains("Wet", true) && i % 3 == 0 -> Color(0xFF38BDF8)
                        method.contains("Dry", true) && i % 2 == 0 -> Color(0xFF334155)
                        else -> PowderApiColor
                    }
                    drawCircle(c, radius = if (method.contains("Wet", true)) 7f else 5.5f, center = Offset(px, py))
                }
                // Rotating mixer paddle
                val paddleX = cx + sin(angleRad).toFloat() * 26f
                drawLine(primary, Offset(cx, 12f), Offset(paddleX, 90f), strokeWidth = 7f, cap = StrokeCap.Round)
                drawCircle(secondary, radius = 9f, center = Offset(paddleX, 90f))
            }
            2 -> {
                // Stage 3: Drying & Lubrication (warm airflow + coating)
                for (i in 0..4) {
                    val x = cx - 80f + i * 40f
                    val waveY = 26f + phase * 18f
                    drawLine(
                        color = tertiary.copy(alpha = 0.7f),
                        start = Offset(x, size.height - 22f),
                        end = Offset(x + sin(phase * PI * 2 + i).toFloat() * 10f, waveY),
                        strokeWidth = 4f,
                        cap = StrokeCap.Round
                    )
                }
                // Granules suspended in fluidized bed
                for (i in 0..8) {
                    val gx = cx - 72f + i * 18f
                    val gy = 72f + sin(phase * PI * 2 + i).toFloat() * 18f
                    drawCircle(PowderLubricantColor, radius = 7.5f, center = Offset(gx, gy))
                    drawCircle(Color.White.copy(alpha = 0.55f), radius = 3f, center = Offset(gx - 2f, gy - 2f))
                }
            }
            3 -> {
                // Stage 4: Tablet Compression Punching Machine Animation
                val dieY = size.height * 0.62f
                val punchTravel = phase * 40f

                // Die table
                drawRect(
                    color = Color(0xFF334155),
                    topLeft = Offset(cx - 120f, dieY),
                    size = Size(70f, 34f)
                )
                drawRect(
                    color = Color(0xFF334155),
                    topLeft = Offset(cx + 50f, dieY),
                    size = Size(70f, 34f)
                )
                // Compressed tablet core inside die cavity
                val tabletH = (28f - phase * 10f).coerceAtLeast(16f)
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFCBD5E1))),
                    topLeft = Offset(cx - 46f, dieY + 32f - tabletH),
                    size = Size(92f, tabletH),
                    cornerRadius = CornerRadius(14f, 14f)
                )
                // Upper steel punch moving down to compress
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(Color(0xFF64748B), Color(0xFFCBD5E1), Color(0xFF475569))),
                    topLeft = Offset(cx - 44f, 10f + punchTravel),
                    size = Size(88f, 36f),
                    cornerRadius = CornerRadius(8f, 8f)
                )
                drawRect(
                    color = Color(0xFF475569),
                    topLeft = Offset(cx - 16f, 0f),
                    size = Size(32f, 14f + punchTravel)
                )
                // Lower punch fixed
                drawRect(
                    color = Color(0xFF475569),
                    topLeft = Offset(cx - 42f, dieY + 32f),
                    size = Size(84f, 22f)
                )
            }
            else -> {
                // Stage 5: Quality Control (Hardness & Disintegration)
                // Left: Disintegration beaker in 37°C fluid
                val leftCx = cx - 72f
                drawRoundRect(
                    color = primary.copy(alpha = 0.22f),
                    topLeft = Offset(leftCx - 42f, 32f),
                    size = Size(84f, 86f),
                    cornerRadius = CornerRadius(12f, 12f)
                )
                drawRoundRect(
                    color = primary,
                    topLeft = Offset(leftCx - 42f, 32f),
                    size = Size(84f, 86f),
                    cornerRadius = CornerRadius(12f, 12f),
                    style = Stroke(width = 3f)
                )
                // Bubbling disintegrating tablet
                for (i in 0..5) {
                    val bx = leftCx - 20f + i * 8f
                    val by = 92f - ((phase * 38f + i * 11f) % 44f)
                    drawCircle(Color.White.copy(alpha = 0.85f), radius = 4f, center = Offset(bx, by))
                }
                // Right: Monsanto Hardness tester gauge pressing tablet
                val rightCx = cx + 72f
                drawCircle(
                    color = secondary.copy(alpha = 0.18f),
                    radius = 38f,
                    center = Offset(rightCx, cy)
                )
                drawCircle(
                    color = secondary,
                    radius = 38f,
                    center = Offset(rightCx, cy),
                    style = Stroke(width = 5f)
                )
                val needleAngle = (-140f + phase * 110f) * PI / 180.0
                drawLine(
                    color = LabEmerald,
                    start = Offset(rightCx, cy),
                    end = Offset(
                        rightCx + cos(needleAngle).toFloat() * 28f,
                        cy + sin(needleAngle).toFloat() * 28f
                    ),
                    strokeWidth = 4.5f,
                    cap = StrokeCap.Round
                )
                drawCircle(primary, radius = 5f, center = Offset(rightCx, cy))
            }
        }
    }
}
