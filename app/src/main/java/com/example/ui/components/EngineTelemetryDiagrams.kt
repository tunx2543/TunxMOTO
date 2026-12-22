package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.SimulationResult
import com.example.ui.theme.ChassisOutline
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Paired live P–V Indicator Diagram and 720° Cam Timing Degree Wheel synced to the active crank angle.
 */
@Composable
fun EngineTelemetryDiagramsRow(
    simulation: SimulationResult,
    snap: EngineCycleSnapshot,
    rpm: Int,
    modifier: Modifier = Modifier
) {
    val pvLoop = remember(
        simulation.config.boreMm,
        simulation.totalStrokeMm,
        simulation.staticCompressionRatio,
        simulation.config.camProfile,
        simulation.config.fuelType,
        simulation.config.ecuType,
        rpm
    ) {
        EngineKinematics.computePvLoop(simulation, rpm, steps = 72)
    }
    val peakBar = remember(pvLoop) { pvLoop.maxOfOrNull { it.pressureBar } ?: 45f }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PvDiagramCard(
            pvLoop = pvLoop,
            snap = snap,
            peakBar = peakBar,
            modifier = Modifier.weight(1.18f)
        )
        CamTimingWheelCard(
            snap = snap,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun PvDiagramCard(
    pvLoop: List<PvSample>,
    snap: EngineCycleSnapshot,
    peakBar: Float,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = Color(0xFF0E131B),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, ChassisOutline.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "P–V DIAGRAM",
                    fontFamily = MonoFontFamily,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = TelemetryCyan
                )
                Text(
                    text = "MAX ${peakBar.roundToInt()} bar",
                    fontFamily = MonoFontFamily,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = RacingOrange
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(106.dp)
                    .background(Color(0xFF0A0D13), RoundedCornerShape(8.dp))
            ) {
                val padL = 12f
                val padR = 8f
                val padT = 8f
                val padB = 12f
                val gw = (size.width - padL - padR).coerceAtLeast(20f)
                val gh = (size.height - padT - padB).coerceAtLeast(20f)
                val maxP = (peakBar * 1.08f).coerceAtLeast(25f)

                fun mapPt(vol: Float, p: Float): Offset {
                    val x = padL + vol.coerceIn(0f, 1f) * gw
                    val y = padT + (1f - (p / maxP).coerceIn(0f, 1f)) * gh
                    return Offset(x, y)
                }

                // Grid lines
                val gridColor = Color.White.copy(alpha = 0.08f)
                for (i in 0..3) {
                    val gy = padT + (gh * i / 3f)
                    drawLine(gridColor, Offset(padL, gy), Offset(padL + gw, gy), strokeWidth = 0.8f)
                }
                for (i in 0..3) {
                    val gx = padL + (gw * i / 3f)
                    drawLine(gridColor, Offset(gx, padT), Offset(gx, padT + gh), strokeWidth = 0.8f)
                }

                // Axes
                drawLine(Color(0xFF475569), Offset(padL, padT), Offset(padL, padT + gh), strokeWidth = 1.2f)
                drawLine(Color(0xFF475569), Offset(padL, padT + gh), Offset(padL + gw, padT + gh), strokeWidth = 1.2f)

                if (pvLoop.size > 2) {
                    val loopPath = Path().apply {
                        val first = mapPt(pvLoop.first().volumeNorm, pvLoop.first().pressureBar)
                        moveTo(first.x, first.y)
                        for (k in 1 until pvLoop.size) {
                            val pt = mapPt(pvLoop[k].volumeNorm, pvLoop[k].pressureBar)
                            lineTo(pt.x, pt.y)
                        }
                        close()
                    }
                    // Subtle shaded net-work area
                    drawPath(
                        path = loopPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                RacingOrange.copy(alpha = 0.24f),
                                TelemetryCyan.copy(alpha = 0.08f)
                            ),
                            startY = padT,
                            endY = padT + gh
                        )
                    )
                    // Colored loop segments by stroke phase
                    for (k in 1 until pvLoop.size) {
                        val a = mapPt(pvLoop[k - 1].volumeNorm, pvLoop[k - 1].pressureBar)
                        val b = mapPt(pvLoop[k].volumeNorm, pvLoop[k].pressureBar)
                        drawLine(
                            color = pvLoop[k].phase.baseColor.copy(alpha = 0.85f),
                            start = a,
                            end = b,
                            strokeWidth = 2.0f,
                            cap = StrokeCap.Round
                        )
                    }
                }

                // Live animated dot tracking exact V,P state
                val livePt = mapPt(snap.instantVolumeNorm, snap.cylinderPressureBar)
                drawCircle(
                    color = snap.phase.baseColor.copy(alpha = 0.38f),
                    radius = 9f,
                    center = livePt
                )
                drawCircle(
                    color = Color.White,
                    radius = 3.8f,
                    center = livePt
                )
                drawCircle(
                    color = snap.phase.baseColor,
                    radius = 2.2f,
                    center = livePt
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("TDC", fontFamily = MonoFontFamily, fontSize = 8.sp, color = TextMuted)
                Text(
                    text = "${String.format("%.1f", snap.cylinderPressureBar)} bar",
                    fontFamily = DisplayFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = snap.phase.baseColor
                )
                Text("BDC", fontFamily = MonoFontFamily, fontSize = 8.sp, color = TextMuted)
            }
        }
    }
}

@Composable
private fun CamTimingWheelCard(
    snap: EngineCycleSnapshot,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = Color(0xFF0E131B),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, ChassisOutline.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "CAM 720°",
                    fontFamily = MonoFontFamily,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = RacingOrange
                )
                Text(
                    text = "OL ${snap.overlapDeg.roundToInt()}°",
                    fontFamily = MonoFontFamily,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFDE047)
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(106.dp)
            ) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val outerR = (size.minDimension / 2f) - 8f
                val intakeR = outerR - 5f
                val exhaustR = outerR - 14f

                // Outer degree ring
                drawCircle(
                    color = Color.White.copy(alpha = 0.12f),
                    radius = outerR,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.5f)
                )
                // TDC / BDC hairline cross
                drawLine(
                    color = Color.White.copy(alpha = 0.12f),
                    start = Offset(cx, cy - outerR - 3f),
                    end = Offset(cx, cy + outerR + 3f),
                    strokeWidth = 1f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 4f), 0f)
                )

                // Helper mapping 0..720° -> single 360° visual dial (-90° = TDC top)
                fun degToSweepAngle(deg720: Float): Float = (deg720 / 2f) - 90f

                // Intake valve open arc (Cyan)
                val inStart = degToSweepAngle(snap.intakeOpenDeg)
                val inDur = if (snap.intakeOpenDeg < snap.intakeCloseDeg) {
                    snap.intakeCloseDeg - snap.intakeOpenDeg
                } else {
                    (720f - snap.intakeOpenDeg) + snap.intakeCloseDeg
                }
                drawArc(
                    color = TelemetryCyan.copy(alpha = 0.85f),
                    startAngle = inStart,
                    sweepAngle = inDur / 2f,
                    useCenter = false,
                    topLeft = Offset(cx - intakeR, cy - intakeR),
                    size = Size(intakeR * 2f, intakeR * 2f),
                    style = Stroke(width = 6.5f, cap = StrokeCap.Round)
                )

                // Exhaust valve open arc (Orange)
                val exStart = degToSweepAngle(snap.exhaustOpenDeg)
                val exDur = (snap.exhaustCloseDeg - snap.exhaustOpenDeg).coerceIn(60f, 360f)
                drawArc(
                    color = RacingOrange.copy(alpha = 0.85f),
                    startAngle = exStart,
                    sweepAngle = exDur / 2f,
                    useCenter = false,
                    topLeft = Offset(cx - exhaustR, cy - exhaustR),
                    size = Size(exhaustR * 2f, exhaustR * 2f),
                    style = Stroke(width = 6.5f, cap = StrokeCap.Round)
                )

                // Valve overlap glow near TDC (top of wheel)
                if (snap.overlapDeg > 4f) {
                    val olHalf = (snap.overlapDeg / 4f).coerceAtLeast(3f)
                    drawArc(
                        color = Color(0xFFFDE047),
                        startAngle = -90f - olHalf,
                        sweepAngle = olHalf * 2f,
                        useCenter = false,
                        topLeft = Offset(cx - outerR, cy - outerR),
                        size = Size(outerR * 2f, outerR * 2f),
                        style = Stroke(width = 3.0f, cap = StrokeCap.Round)
                    )
                }

                // Spark advance marker near 360° (bottom of 720° wheel!)
                val sparkAngleRad = (degToSweepAngle(360f - snap.sparkAdvanceDeg)) * PI / 180.0
                val sx = cx + (cos(sparkAngleRad) * outerR).toFloat()
                val sy = cy + (sin(sparkAngleRad) * outerR).toFloat()
                drawCircle(color = Color(0xFF7DD3FC), radius = 3.8f, center = Offset(sx, sy))

                // Live spinning needle synced to exact 720° crank angle
                val needleRad = degToSweepAngle(snap.cycleDeg) * PI / 180.0
                val nx = cx + (cos(needleRad) * (outerR + 2f)).toFloat()
                val ny = cy + (sin(needleRad) * (outerR + 2f)).toFloat()
                drawLine(
                    color = Color.White,
                    start = Offset(cx, cy),
                    end = Offset(nx, ny),
                    strokeWidth = 2.2f,
                    cap = StrokeCap.Round
                )
                drawCircle(color = snap.phase.baseColor, radius = 4.5f, center = Offset(cx, cy))
                drawCircle(color = Color.White, radius = 2f, center = Offset(cx, cy))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("IN", fontFamily = MonoFontFamily, fontSize = 8.sp, color = TelemetryCyan, fontWeight = FontWeight.Bold)
                Text("SPARK ${snap.sparkAdvanceDeg.roundToInt()}°", fontFamily = MonoFontFamily, fontSize = 8.sp, color = TextSecondary)
                Text("EX", fontFamily = MonoFontFamily, fontSize = 8.sp, color = RacingOrange, fontWeight = FontWeight.Bold)
            }
        }
    }
}
