package com.example.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import com.example.domain.PistonType
import com.example.domain.RodType
import com.example.domain.SimulationResult
import com.example.domain.ValveSpringType
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TelemetryCyan
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Shared layout metrics mapping real millimeter dimensions proportionally into Canvas pixels.
 */
private data class EngineDrawLayout(
    val centerX: Float,
    val crankY: Float,
    val crankRadiusPx: Float,
    val rodLenPx: Float,
    val boreWidthPx: Float,
    val halfBorePx: Float,
    val sleevePx: Float,
    val blockOuterHalfW: Float,
    val pistonHeightPx: Float,
    val wristToCrownPx: Float,
    val tdcCrownY: Float,
    val bdcCrownY: Float,
    val deckY: Float,
    val chamberTopY: Float,
    val headTopY: Float,
    val spacerPx: Float,
    val crankcaseRadiusPx: Float,
    val valveMaxLiftPx: Float,
    val scalePxPerMm: Float,
    val pistonWristY: Float,
    val pistonCrownY: Float,
    val crankPinX: Float,
    val crankPinY: Float
)

/**
 * Renders the complete animated 4-stroke engine cross-section inside the provided viewport region.
 */
fun DrawScope.drawRealisticEngineCutaway(
    simulation: SimulationResult,
    snap: EngineCycleSnapshot,
    viewportWidth: Float = size.width,
    xrayMode: Boolean = false,
    showVectors: Boolean = true
) {
    val cfg = simulation.config
    val platform = simulation.platform
    val boreMm = cfg.boreMm.coerceIn(42f, 92f)
    val strokeMm = simulation.totalStrokeMm.coerceIn(40f, 88f)
    val rodMm = simulation.rodLengthMm.coerceIn(72f, 145f)
    val sleeveMm = simulation.sleeveWallMm.coerceIn(0.6f, 6.5f)
    val spacerMm = cfg.headSpacerMm.coerceIn(0f, 4.5f)

    // Compute vertical scale so any combination of bore/stroke/rod fits crisply inside the viewport
    val h = size.height
    val centerX = viewportWidth * 0.50f
    val crankY = h * 0.775f

    // Real piston geometry heights (mm) relative to stroke/rod
    val clearanceH_Mm = (strokeMm * 0.145f + spacerMm * 0.9f).coerceIn(7.5f, 17f)
    val wristToCrownMm = (boreMm * 0.34f).coerceIn(16f, 28f)
    val headStackMm = (boreMm * 0.62f).coerceIn(28f, 46f)
    val crankBottomMm = strokeMm * 0.5f + 16f
    val totalEngineH_Mm = crankBottomMm + (strokeMm * 0.5f) + rodMm + wristToCrownMm + clearanceH_Mm + headStackMm

    val scale = ((h * 0.90f) / totalEngineH_Mm).coerceIn(0.85f, 2.35f)
    val pxPerMm = scale

    val crankRadiusPx = (strokeMm / 2f) * pxPerMm
    val rodLenPx = rodMm * pxPerMm
    val boreW = (boreMm * pxPerMm).coerceIn(viewportWidth * 0.25f, viewportWidth * 0.52f)
    val halfBore = boreW / 2f
    val sleevePx = (sleeveMm * pxPerMm).coerceIn(3.5f, 12f)
    val blockOuterHalfW = halfBore + sleevePx + (if (platform.isLiquidCooled) 22f else 28f)
    val spacerPx = spacerMm * pxPerMm * 1.4f

    val wristToCrownPx = (wristToCrownMm * pxPerMm).coerceIn(18f, 34f)
    val pistonHeightPx = (wristToCrownPx + (boreMm * 0.30f * pxPerMm)).coerceIn(34f, 62f)
    val tdcWristY = crankY - crankRadiusPx - rodLenPx
    val tdcCrownY = tdcWristY - wristToCrownPx
    val bdcCrownY = tdcCrownY + crankRadiusPx * 2f
    val chamberTopY = (tdcCrownY - (clearanceH_Mm * pxPerMm).coerceIn(14f, 30f)).coerceAtLeast(h * 0.20f)
    val deckY = tdcCrownY - 2f - spacerPx * 0.4f
    val headTopY = (chamberTopY - 46f).coerceAtLeast(10f)
    val crankcaseR = (crankRadiusPx + 24f).coerceAtLeast(42f)

    // Exact rotating crankpin position (clockwise rotation: 0° = TDC straight up)
    val crankPinX = centerX + (sin(snap.crankRad) * crankRadiusPx).toFloat()
    val crankPinY = crankY - (cos(snap.crankRad) * crankRadiusPx).toFloat()

    // Exact wrist pin position along vertical axis derived straight from circle-line intersection
    // Guaranteeing ZERO gap or drift between crankpin, connecting rod, and wrist pin!
    val dx = crankPinX - centerX
    val dyRod = sqrt((rodLenPx * rodLenPx - dx * dx).coerceAtLeast(1f))
    val pistonWristY = crankPinY - dyRod
    val pistonCrownY = pistonWristY - wristToCrownPx

    val valveMaxLiftPx = (cfg.camProfile.liftMm * pxPerMm * 1.15f).coerceIn(8f, 18f)

    val layout = EngineDrawLayout(
        centerX = centerX,
        crankY = crankY,
        crankRadiusPx = crankRadiusPx,
        rodLenPx = rodLenPx,
        boreWidthPx = boreW,
        halfBorePx = halfBore,
        sleevePx = sleevePx,
        blockOuterHalfW = blockOuterHalfW,
        pistonHeightPx = pistonHeightPx,
        wristToCrownPx = wristToCrownPx,
        tdcCrownY = tdcCrownY,
        bdcCrownY = bdcCrownY,
        deckY = deckY,
        chamberTopY = chamberTopY,
        headTopY = headTopY,
        spacerPx = spacerPx,
        crankcaseRadiusPx = crankcaseR,
        valveMaxLiftPx = valveMaxLiftPx,
        scalePxPerMm = pxPerMm,
        pistonWristY = pistonWristY,
        pistonCrownY = pistonCrownY,
        crankPinX = crankPinX,
        crankPinY = crankPinY
    )

    // Layer 0: Precision dark workshop blueprint grid & ambient glow behind firing chamber
    drawCutawayBackdrop(layout, snap, viewportWidth)

    // Layer 1: Crankcase housing, oil sump mist & outer aluminum block/cooling jacket or fins
    if (!xrayMode) {
        drawCrankcaseAndBlock(layout, simulation, snap)
    } else {
        drawXrayHousingOverlay(layout, simulation)
    }

    // Layer 2: Inside cylinder bore wall honing & oil film sheen
    if (!xrayMode) {
        drawCylinderBoreInterior(layout, snap)
    } else {
        drawLine(
            color = TelemetryCyan.copy(alpha = 0.45f),
            start = Offset(layout.centerX - layout.halfBorePx, layout.chamberTopY),
            end = Offset(layout.centerX - layout.halfBorePx, layout.crankY - layout.crankcaseRadiusPx * 0.35f),
            strokeWidth = 1.4f
        )
        drawLine(
            color = TelemetryCyan.copy(alpha = 0.45f),
            start = Offset(layout.centerX + layout.halfBorePx, layout.chamberTopY),
            end = Offset(layout.centerX + layout.halfBorePx, layout.crankY - layout.crankcaseRadiusPx * 0.35f),
            strokeWidth = 1.4f
        )
    }

    // Layer 3: Intake & Exhaust curved ports + animated air/fuel mist or exhaust plumes
    drawPortsAndGasFlow(layout, simulation, snap)

    // Layer 4: Live combustion chamber gases, compression glow, spark flame front, pressure rings
    drawCombustionChamberGas(layout, simulation, snap)

    // Layer 5: Piston oil-jet spray inside crankcase arcing onto underside of piston
    drawOilJetAndMist(layout, snap)

    // Layer 6: Rotating counterweighted crankshaft & crankpin bearing
    drawCrankshaft(layout, snap)

    // Layer 7: Articulated forged I-beam connecting rod
    drawConnectingRod(layout, simulation, snap)

    // Layer 8: 3D-shaded reciprocating Piston assembly + rings + wrist pin + crown shape
    drawPistonAssembly(layout, simulation, snap)

    // Layer 9: Cylinder head deck gasket/spacer + machined head walls
    if (!xrayMode) {
        drawCylinderHead(layout, simulation, snap)
    }

    // Layer 10: Animated Intake & Exhaust Valves, dynamically compressing coil springs & Cam Lobes
    drawValvetrainAndCams(layout, simulation, snap)

    // Layer 11: Central Spark Plug + high-voltage electric ignition arc flash
    drawSparkPlugAndArc(layout, snap)

    // Layer 12: Engineering CAD reference lines (TDC / BDC ticks & PTV warning pulse)
    drawCadAnnotations(layout, simulation, snap)

    // Layer 13: Optional dynamic force & gas-flow vector arrows
    if (showVectors) {
        drawForceAndFlowVectors(layout, snap)
    }
}

private fun DrawScope.drawCutawayBackdrop(
    l: EngineDrawLayout,
    snap: EngineCycleSnapshot,
    viewportWidth: Float
) {
    // Subtle dark slate metallic radial backdrop
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF192231), Color(0xFF0E121A), Color(0xFF090C12)),
            center = Offset(l.centerX, l.tdcCrownY + 24f),
            radius = viewportWidth * 0.85f
        )
    )

    // Faint engineering CAD grid
    val gridStep = 24f
    val gridColor = Color(0xFF334155).copy(alpha = 0.14f)
    var gx = 0f
    while (gx <= viewportWidth) {
        drawLine(gridColor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 0.7f)
        gx += gridStep
    }
    var gy = 0f
    while (gy <= size.height) {
        drawLine(gridColor, Offset(0f, gy), Offset(viewportWidth, gy), strokeWidth = 0.7f)
        gy += gridStep
    }

    // Center cylinder axis hairline
    drawLine(
        color = Color.White.copy(alpha = 0.08f),
        start = Offset(l.centerX, 6f),
        end = Offset(l.centerX, size.height - 6f),
        strokeWidth = 1f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
    )

    // Ambient warm light bleed behind the cylinder during power/ignition stroke
    if (snap.combustionGlowAlpha > 0.02f) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    RacingOrange.copy(alpha = snap.combustionGlowAlpha * 0.30f),
                    Color(0xFFF59E0B).copy(alpha = snap.combustionGlowAlpha * 0.10f),
                    Color.Transparent
                ),
                center = Offset(l.centerX, l.chamberTopY + 18f),
                radius = l.blockOuterHalfW * 2.1f
            ),
            center = Offset(l.centerX, l.chamberTopY + 18f),
            radius = l.blockOuterHalfW * 2.1f
        )
    }
}

private fun DrawScope.drawCrankcaseAndBlock(
    l: EngineDrawLayout,
    simulation: SimulationResult,
    snap: EngineCycleSnapshot
) {
    val platform = simulation.platform
    val sleeveCrit = simulation.config.boreMm > platform.maxBoreMm
    val sleeveWarn = simulation.sleeveWallMm < 2.0f

    // Outer Crankcase circular shell
    val caseOuterR = l.crankcaseRadiusPx + 14f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF283241), Color(0xFF1A212C), Color(0xFF0E131B)),
            center = Offset(l.centerX, l.crankY),
            radius = caseOuterR
        ),
        radius = caseOuterR,
        center = Offset(l.centerX, l.crankY)
    )
    drawCircle(
        color = Color(0xFF475569).copy(alpha = 0.65f),
        radius = caseOuterR,
        center = Offset(l.centerX, l.crankY),
        style = Stroke(width = 2.5f)
    )

    // Machined inner dark crankcase cavity
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF151B24), Color(0xFF0A0D13)),
            center = Offset(l.centerX, l.crankY - 8f),
            radius = l.crankcaseRadiusPx + 3f
        ),
        radius = l.crankcaseRadiusPx + 3f,
        center = Offset(l.centerX, l.crankY)
    )

    // Sump oil level shimmering at very bottom of crankcase
    val oilLevelY = l.crankY + l.crankcaseRadiusPx * 0.62f
    val oilPath = Path().apply {
        addOval(
            Rect(
                left = l.centerX - l.crankcaseRadiusPx,
                top = l.crankY - l.crankcaseRadiusPx,
                right = l.centerX + l.crankcaseRadiusPx,
                bottom = l.crankY + l.crankcaseRadiusPx
            )
        )
    }
    clipPath(oilPath) {
        val waveShift = sin(snap.crankRad * 2.0).toFloat() * 3.5f
        val oilWave = Path().apply {
            moveTo(l.centerX - l.crankcaseRadiusPx - 5f, l.crankY + l.crankcaseRadiusPx + 6f)
            lineTo(l.centerX - l.crankcaseRadiusPx - 5f, oilLevelY + waveShift)
            quadraticTo(
                l.centerX,
                oilLevelY - waveShift * 1.4f,
                l.centerX + l.crankcaseRadiusPx + 5f,
                oilLevelY + waveShift
            )
            lineTo(l.centerX + l.crankcaseRadiusPx + 5f, l.crankY + l.crankcaseRadiusPx + 6f)
            close()
        }
        drawPath(
            path = oilWave,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFD97706).copy(alpha = 0.42f), Color(0xFF78350F).copy(alpha = 0.58f)),
                startY = oilLevelY - 6f,
                endY = l.crankY + l.crankcaseRadiusPx
            )
        )
    }

    // Outer Cylinder Block walls (connecting head deck down into crankcase)
    val blockTopY = l.deckY
    val blockBottomY = l.crankY - l.crankcaseRadiusPx * 0.45f
    val blockH = (blockBottomY - blockTopY).coerceAtLeast(30f)

    if (platform.isLiquidCooled) {
        // Liquid-cooled aluminum cylinder block body
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color(0xFF2D3748),
                    Color(0xFF475569),
                    Color(0xFF1F2733),
                    Color(0xFF475569),
                    Color(0xFF2D3748)
                ),
                startX = l.centerX - l.blockOuterHalfW,
                endX = l.centerX + l.blockOuterHalfW
            ),
            topLeft = Offset(l.centerX - l.blockOuterHalfW, blockTopY),
            size = Size(l.blockOuterHalfW * 2f, blockH),
            cornerRadius = CornerRadius(6f, 6f)
        )
        // Animated coolant water jacket channels on both sides of the sleeve
        val jacketW = 10f
        val jacketTop = blockTopY + 7f
        val jacketH = (blockH - 16f).coerceAtLeast(18f)
        val flowShift = ((snap.cycleDeg / 720f) * 36f)
        val coolantBrush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF0EA5E9).copy(alpha = 0.72f),
                Color(0xFF38BDF8).copy(alpha = 0.88f),
                Color(0xFF0284C7).copy(alpha = 0.65f)
            ),
            startY = jacketTop - flowShift * 0.4f,
            endY = jacketTop + jacketH
        )
        val leftJacketX = l.centerX - l.halfBorePx - l.sleevePx - jacketW - 3f
        val rightJacketX = l.centerX + l.halfBorePx + l.sleevePx + 3f
        listOf(leftJacketX, rightJacketX).forEach { jx ->
            drawRoundRect(
                brush = coolantBrush,
                topLeft = Offset(jx, jacketTop),
                size = Size(jacketW, jacketH),
                cornerRadius = CornerRadius(4f, 4f)
            )
            // Animated coolant flow bubbles
            for (b in 0..2) {
                val frac = ((snap.cycleDeg / 360f) + b * 0.33f) % 1f
                val by = jacketTop + jacketH * (1f - frac)
                drawCircle(
                    color = Color.White.copy(alpha = 0.55f),
                    radius = 1.8f,
                    center = Offset(jx + jacketW * 0.5f, by)
                )
            }
        }
    } else {
        // Air-cooled cast aluminum barrel + realistic horizontal cooling fins
        val coreHalfW = l.halfBorePx + l.sleevePx + 8f
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color(0xFF283241), Color(0xFF475569), Color(0xFF283241)),
                startX = l.centerX - coreHalfW,
                endX = l.centerX + coreHalfW
            ),
            topLeft = Offset(l.centerX - coreHalfW, blockTopY),
            size = Size(coreHalfW * 2f, blockH)
        )
        val finCount = 6
        val finSpacing = blockH / (finCount + 0.5f)
        for (i in 0 until finCount) {
            val fy = blockTopY + 5f + i * finSpacing
            val finExtra = if (i < 4) 17f else 12f
            val heatTint = if (i < 2) lerp(Color(0xFF64748B), RacingOrange, snap.combustionGlowAlpha * 0.25f) else Color(0xFF64748B)
            // Left fin
            drawRoundRect(
                color = heatTint,
                topLeft = Offset(l.centerX - coreHalfW - finExtra, fy),
                size = Size(finExtra + 3f, 5f),
                cornerRadius = CornerRadius(2f, 2f)
            )
            // Right fin
            drawRoundRect(
                color = heatTint,
                topLeft = Offset(l.centerX + coreHalfW - 3f, fy),
                size = Size(finExtra + 3f, 5f),
                cornerRadius = CornerRadius(2f, 2f)
            )
            // Fin top specular edge
            drawLine(
                color = Color.White.copy(alpha = 0.22f),
                start = Offset(l.centerX - coreHalfW - finExtra + 2f, fy + 1f),
                end = Offset(l.centerX - coreHalfW, fy + 1f),
                strokeWidth = 1f
            )
            drawLine(
                color = Color.White.copy(alpha = 0.22f),
                start = Offset(l.centerX + coreHalfW, fy + 1f),
                end = Offset(l.centerX + coreHalfW + finExtra - 2f, fy + 1f),
                strokeWidth = 1f
            )
        }
    }

    // Cast-iron Cylinder Sleeve walls (ปลอกสูบ) — turns amber/red if dangerously thin!
    val sleeveColorLeft = when {
        sleeveCrit -> StatusCritical
        sleeveWarn -> StatusWarning
        else -> Color(0xFF94A3B8)
    }
    val sleeveColorDark = when {
        sleeveCrit -> Color(0xFF7F1D1D)
        sleeveWarn -> Color(0xFF78350F)
        else -> Color(0xFF475569)
    }
    val sleeveBrush = Brush.verticalGradient(
        colors = listOf(sleeveColorLeft, sleeveColorDark, sleeveColorLeft),
        startY = blockTopY,
        endY = blockBottomY + 12f
    )
    // Left sleeve
    drawRect(
        brush = sleeveBrush,
        topLeft = Offset(l.centerX - l.halfBorePx - l.sleevePx, blockTopY),
        size = Size(l.sleevePx, blockH + 10f)
    )
    // Right sleeve
    drawRect(
        brush = sleeveBrush,
        topLeft = Offset(l.centerX + l.halfBorePx, blockTopY),
        size = Size(l.sleevePx, blockH + 10f)
    )
}

private fun DrawScope.drawCylinderBoreInterior(
    l: EngineDrawLayout,
    snap: EngineCycleSnapshot
) {
    val boreTop = l.chamberTopY
    val boreBottom = l.crankY - l.crankcaseRadiusPx * 0.35f
    val boreH = (boreBottom - boreTop).coerceAtLeast(30f)

    // Machined honed steel interior cylinder wall gradient (concave 3D illusion)
    drawRect(
        brush = Brush.horizontalGradient(
            0.0f to Color(0xFF0A0D12),
            0.16f to Color(0xFF202938),
            0.42f to Color(0xFF334155),
            0.78f to Color(0xFF1E2633),
            1.0f to Color(0xFF0A0D12),
            startX = l.centerX - l.halfBorePx,
            endX = l.centerX + l.halfBorePx
        ),
        topLeft = Offset(l.centerX - l.halfBorePx, boreTop),
        size = Size(l.boreWidthPx, boreH)
    )

    // Subtle 45° cross-hatch honing marks visible below piston rings
    val hatchColor = Color.White.copy(alpha = 0.045f)
    var hy = l.pistonCrownY + l.pistonHeightPx * 0.65f
    while (hy < boreBottom - 4f) {
        drawLine(
            color = hatchColor,
            start = Offset(l.centerX - l.halfBorePx + 2f, hy),
            end = Offset(l.centerX + l.halfBorePx - 2f, hy + 10f),
            strokeWidth = 0.8f
        )
        hy += 9f
    }

    // Side-thrust pressure sheen on cylinder wall when connecting rod pushes laterally
    if (snap.sideThrustFactor > 0.25f) {
        val thrustLeft = snap.rodAngleRad > 0f
        val tx = if (thrustLeft) l.centerX - l.halfBorePx + 1.5f else l.centerX + l.halfBorePx - 3.5f
        drawRect(
            color = RacingOrange.copy(alpha = (snap.sideThrustFactor - 0.25f) * 0.55f),
            topLeft = Offset(tx, l.pistonCrownY + 8f),
            size = Size(2.5f, l.pistonHeightPx * 0.72f)
        )
    }
}

private fun DrawScope.drawPortsAndGasFlow(
    l: EngineDrawLayout,
    simulation: SimulationResult,
    snap: EngineCycleSnapshot
) {
    val portTopY = l.chamberTopY - 26f
    val portBottomY = l.chamberTopY - 2f
    val intakeValveX = l.centerX - l.halfBorePx * 0.48f
    val exhaustValveX = l.centerX + l.halfBorePx * 0.48f
    val outerLeftX = l.centerX - l.blockOuterHalfW - 22f
    val outerRightX = l.centerX + l.blockOuterHalfW + 22f

    // Intake curved runner (LEFT - Cool Cyan-Blue air/fuel side)
    val intakePath = Path().apply {
        moveTo(outerLeftX, portTopY - 8f)
        cubicTo(
            outerLeftX + 26f, portTopY - 6f,
            intakeValveX - 18f, portTopY + 2f,
            intakeValveX - 11f, portBottomY + 2f
        )
        lineTo(intakeValveX + 12f, portBottomY + 2f)
        cubicTo(
            intakeValveX + 8f, portTopY - 10f,
            outerLeftX + 34f, portTopY - 24f,
            outerLeftX, portTopY - 26f
        )
        close()
    }
    drawPath(
        path = intakePath,
        brush = Brush.horizontalGradient(
            colors = listOf(Color(0xFF0B1926), Color(0xFF132C42), Color(0xFF0E1D2B)),
            startX = outerLeftX,
            endX = intakeValveX + 12f
        )
    )
    drawPath(
        path = intakePath,
        color = TelemetryCyan.copy(alpha = 0.25f + snap.intakeMistAlpha * 0.50f),
        style = Stroke(width = 1.6f)
    )

    // Animated swirling Intake air-fuel mist droplets rushing in when intake valve opens
    if (snap.intakeMistAlpha > 0.04f) {
        val count = 10
        for (i in 0 until count) {
            val t = ((snap.phaseFraction * 2.2f + i.toFloat() / count) % 1f)
            val px = outerLeftX + (intakeValveX - outerLeftX) * t
            val py = (portTopY - 17f) + (portBottomY - (portTopY - 17f)) * (t * t) + sin(t * 10f + i).toFloat() * 3f
            drawCircle(
                color = TelemetryCyan.copy(alpha = snap.intakeMistAlpha * (1f - t * 0.35f) * 0.85f),
                radius = 2.0f + (i % 3) * 0.7f,
                center = Offset(px, py)
            )
        }
    }

    // Exhaust curved runner (RIGHT - Hot Amber-Orange side)
    val exhaustPath = Path().apply {
        moveTo(outerRightX, portTopY - 8f)
        cubicTo(
            outerRightX - 26f, portTopY - 6f,
            exhaustValveX + 18f, portTopY + 2f,
            exhaustValveX + 11f, portBottomY + 2f
        )
        lineTo(exhaustValveX - 12f, portBottomY + 2f)
        cubicTo(
            exhaustValveX - 8f, portTopY - 10f,
            outerRightX - 34f, portTopY - 24f,
            outerRightX, portTopY - 26f
        )
        close()
    }
    drawPath(
        path = exhaustPath,
        brush = Brush.horizontalGradient(
            colors = listOf(Color(0xFF28180E), Color(0xFF3E200F), Color(0xFF1A120D)),
            startX = exhaustValveX - 12f,
            endX = outerRightX
        )
    )
    drawPath(
        path = exhaustPath,
        color = RacingOrange.copy(alpha = 0.20f + snap.exhaustPlumeAlpha * 0.55f),
        style = Stroke(width = 1.6f)
    )

    // Animated hot exhaust embers/gas plumes shooting outward when exhaust valve opens
    if (snap.exhaustPlumeAlpha > 0.04f) {
        val count = 11
        for (i in 0 until count) {
            val t = ((snap.phaseFraction * 2.5f + i.toFloat() / count) % 1f)
            val px = exhaustValveX + (outerRightX + 10f - exhaustValveX) * t
            val py = (portBottomY - 2f) - (portBottomY - (portTopY - 17f)) * sqrt(t) + cos(t * 9f + i).toFloat() * 3.5f
            val emberColor = lerp(RacingOrange, Color(0xFFFDE047), (1f - t) * 0.7f)
            drawCircle(
                color = emberColor.copy(alpha = snap.exhaustPlumeAlpha * (1f - t * 0.45f) * 0.85f),
                radius = 2.4f + (1f - t) * 1.4f,
                center = Offset(px, py)
            )
        }
    }

    // Subtle label ticks for intake/exhaust size (shows tuned valve scale!)
    val portBoost = simulation.config.portingLevel.ordinal > 0
    if (portBoost) {
        drawCircle(
            color = TelemetryCyan.copy(alpha = 0.35f),
            radius = 2f,
            center = Offset(outerLeftX + 6f, portTopY - 17f)
        )
        drawCircle(
            color = RacingOrange.copy(alpha = 0.35f),
            radius = 2f,
            center = Offset(outerRightX - 6f, portTopY - 17f)
        )
    }
}

private fun DrawScope.drawCombustionChamberGas(
    l: EngineDrawLayout,
    simulation: SimulationResult,
    snap: EngineCycleSnapshot
) {
    val chamberH = (l.pistonCrownY - l.chamberTopY).coerceAtLeast(4f)
    val chamberLeft = l.centerX - l.halfBorePx + 1f
    val chamberRect = Rect(
        left = chamberLeft,
        top = l.chamberTopY,
        right = l.centerX + l.halfBorePx - 1f,
        bottom = l.pistonCrownY + 2f
    )
    val clipChamber = Path().apply { addRect(chamberRect) }

    clipPath(clipChamber) {
        when (snap.phase) {
            StrokePhase.INTAKE -> {
                // Cool cyan air-fuel charge filling down behind descending piston
                val alpha = 0.22f + snap.phaseFraction * 0.28f
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            TelemetryCyan.copy(alpha = alpha * 1.1f),
                            Color(0xFF0284C7).copy(alpha = alpha * 0.45f)
                        ),
                        startY = l.chamberTopY,
                        endY = l.pistonCrownY
                    ),
                    topLeft = Offset(chamberLeft, l.chamberTopY),
                    size = Size(l.boreWidthPx - 2f, chamberH + 2f)
                )
                // Swirling vortex droplets tumbling inside cylinder
                val swirlCount = 12
                for (i in 0 until swirlCount) {
                    val angle = snap.crankRad * 1.6 + i * (2.0 * PI / swirlCount)
                    val radiusX = l.halfBorePx * 0.62f * (0.4f + (i % 3) * 0.25f)
                    val px = l.centerX + (cos(angle) * radiusX).toFloat()
                    val py = l.chamberTopY + chamberH * (0.2f + 0.65f * ((sin(angle) + 1.0) / 2.0).toFloat())
                    drawCircle(
                        color = TelemetryCyan.copy(alpha = 0.55f),
                        radius = 2.1f,
                        center = Offset(px, py)
                    )
                }
            }

            StrokePhase.COMPRESSION -> {
                // Rising pressure shifts gas from cool blue -> electric indigo -> white-amber before ignition
                val compRatio = snap.phaseFraction
                val highCrBoost = ((simulation.staticCompressionRatio - 9.5f) / 6f).coerceIn(0f, 1f)
                val topColor = lerp(Color(0xFF38BDF8), Color(0xFFFDE68A), compRatio * (0.65f + highCrBoost * 0.35f))
                val botColor = lerp(Color(0xFF1E3A8A), RacingOrange, compRatio * 0.55f)
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            topColor.copy(alpha = 0.35f + compRatio * 0.50f),
                            botColor.copy(alpha = 0.28f + compRatio * 0.42f)
                        ),
                        startY = l.chamberTopY,
                        endY = l.pistonCrownY
                    ),
                    topLeft = Offset(chamberLeft, l.chamberTopY),
                    size = Size(l.boreWidthPx - 2f, chamberH + 2f)
                )

                // Compressed particles packed tighter as piston approaches TDC
                val particleCount = 14
                for (i in 0 until particleCount) {
                    val jitter = sin(snap.cycleDeg * 0.14f + i * 2.1f) * 3.5f
                    val px = chamberLeft + ((i + 0.5f) / particleCount) * (l.boreWidthPx - 2f) + jitter
                    val py = l.chamberTopY + (chamberH * (0.25f + (i % 3) * 0.25f))
                    drawCircle(
                        color = topColor.copy(alpha = 0.5f + compRatio * 0.4f),
                        radius = 1.6f + compRatio * 0.9f,
                        center = Offset(px, py)
                    )
                }

                // Expanding ignition flame kernel if spark just fired BTDC!
                if (snap.flameFrontNorm > 0.01f) {
                    drawFlameFront(l, snap.flameFrontNorm, 1f)
                }
            }

            StrokePhase.POWER -> {
                // Blazing combustion plasma pushing piston downward with force streaks
                val fade = (1f - snap.phaseFraction * 0.62f).coerceIn(0.28f, 1f)
                val coreColor = lerp(Color(0xFFFDE047), Color.White, fade * 0.65f)
                val midColor = lerp(Color(0xFFEA580C), RacingOrange, fade)
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            coreColor.copy(alpha = fade * 0.95f),
                            midColor.copy(alpha = fade * 0.85f),
                            Color(0xFF9A3412).copy(alpha = fade * 0.55f)
                        ),
                        startY = l.chamberTopY,
                        endY = l.pistonCrownY
                    ),
                    topLeft = Offset(chamberLeft, l.chamberTopY),
                    size = Size(l.boreWidthPx - 2f, chamberH + 2f)
                )

                // Expanding plasma flame front early in power stroke
                if (snap.flameFrontNorm in 0.05f..0.99f) {
                    drawFlameFront(l, snap.flameFrontNorm, fade)
                }

                // Downward force pressure wave arcs pushing on the piston crown
                val waveCount = 3
                for (w in 0 until waveCount) {
                    val wf = ((snap.phaseFraction * 2.2f + w * 0.33f) % 1f)
                    val wy = l.chamberTopY + chamberH * wf
                    drawLine(
                        color = Color(0xFFFEF08A).copy(alpha = fade * (1f - wf) * 0.55f),
                        start = Offset(chamberLeft + 6f, wy),
                        end = Offset(chamberLeft + l.boreWidthPx - 8f, wy),
                        strokeWidth = 2.0f
                    )
                }
            }

            StrokePhase.EXHAUST -> {
                // Smoky amber-grey burnt gas being pushed out the open exhaust valve
                val fade = (1f - snap.phaseFraction * 0.55f).coerceIn(0.20f, 0.72f)
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFF59E0B).copy(alpha = fade * 0.58f),
                            Color(0xFF57534E).copy(alpha = fade * 0.42f)
                        ),
                        startY = l.chamberTopY,
                        endY = l.pistonCrownY
                    ),
                    topLeft = Offset(chamberLeft, l.chamberTopY),
                    size = Size(l.boreWidthPx - 2f, chamberH + 2f)
                )
                // Rising exhaust wisps drifting toward right-hand exhaust port
                val exhaustValveX = l.centerX + l.halfBorePx * 0.48f
                for (i in 0..7) {
                    val t = ((snap.phaseFraction * 1.8f + i * 0.125f) % 1f)
                    val startX = chamberLeft + (l.boreWidthPx * ((i + 0.5f) / 8f))
                    val px = startX + (exhaustValveX - startX) * t
                    val py = l.pistonCrownY - chamberH * t
                    drawCircle(
                        color = lerp(Color(0xFFF59E0B), Color(0xFF94A3B8), t).copy(alpha = fade * 0.55f),
                        radius = 3.0f + (i % 2) * 1.2f,
                        center = Offset(px, py)
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawFlameFront(
    l: EngineDrawLayout,
    norm: Float,
    intensity: Float
) {
    val origin = Offset(l.centerX, l.chamberTopY + 3f)
    val maxR = l.halfBorePx * 1.38f
    val r = maxR * norm
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = intensity * 0.96f),
                Color(0xFFFEF08A).copy(alpha = intensity * 0.85f),
                RacingOrange.copy(alpha = intensity * 0.52f),
                Color.Transparent
            ),
            center = origin,
            radius = r.coerceAtLeast(8f)
        ),
        radius = r.coerceAtLeast(8f),
        center = origin
    )
    drawCircle(
        color = Color(0xFFFFFBEB).copy(alpha = intensity * 0.55f * (1f - norm * 0.6f)),
        radius = r.coerceAtLeast(6f),
        center = origin,
        style = Stroke(width = 2.0f)
    )
}

private fun DrawScope.drawOilJetAndMist(
    l: EngineDrawLayout,
    snap: EngineCycleSnapshot
) {
    // Piston Oil Jet nozzle located at lower left crankcase spraying upward to cool piston skirt/crown underside
    val jetOrigin = Offset(l.centerX - l.halfBorePx * 0.72f, l.crankY - l.crankcaseRadiusPx * 0.58f)
    val targetY = l.pistonWristY + l.pistonHeightPx * 0.25f
    val targetX = l.centerX - l.halfBorePx * 0.12f

    for (i in 0..4) {
        val f = ((snap.cycleDeg / 180f) + i * 0.2f) % 1f
        val x = jetOrigin.x + (targetX - jetOrigin.x) * f
        val y = jetOrigin.y + (targetY - jetOrigin.y) * f
        drawCircle(
            color = Color(0xFFFBBF24).copy(alpha = (1f - f * 0.55f) * 0.42f),
            radius = 1.6f,
            center = Offset(x, y)
        )
    }
}

private fun DrawScope.drawCrankshaft(
    l: EngineDrawLayout,
    snap: EngineCycleSnapshot
) {
    val degCw = (snap.cycleDeg % 360f)

    // Rotating Counterweighted Crank Web (rotated exact crank angle!)
    rotate(degrees = degCw, pivot = Offset(l.centerX, l.crankY)) {
        val webR = (l.crankRadiusPx * 1.48f).coerceAtLeast(28f)
        val counterweightPath = Path().apply {
            // Heavy half-moon counterweight on the opposite side of crankpin (bottom)
            moveTo(l.centerX - webR * 0.48f, l.crankY - l.crankRadiusPx * 1.15f)
            lineTo(l.centerX + webR * 0.48f, l.crankY - l.crankRadiusPx * 1.15f)
            lineTo(l.centerX + webR * 0.92f, l.crankY + webR * 0.12f)
            arcTo(
                rect = Rect(
                    l.centerX - webR * 0.92f,
                    l.crankY - webR * 0.85f,
                    l.centerX + webR * 0.92f,
                    l.crankY + webR * 0.98f
                ),
                startAngleDegrees = 0f,
                sweepAngleDegrees = 180f,
                forceMoveTo = false
            )
            close()
        }
        drawPath(
            path = counterweightPath,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF64748B), Color(0xFF334155), Color(0xFF1E293B)),
                startY = l.crankY - l.crankRadiusPx,
                endY = l.crankY + webR
            )
        )
        drawPath(
            path = counterweightPath,
            color = Color(0xFF94A3B8).copy(alpha = 0.52f),
            style = Stroke(width = 1.6f, join = StrokeJoin.Round)
        )

        // Subtle machined balance pockets on counterweight
        drawCircle(
            color = Color(0xFF0F172A).copy(alpha = 0.65f),
            radius = webR * 0.16f,
            center = Offset(l.centerX - webR * 0.36f, l.crankY + webR * 0.48f)
        )
        drawCircle(
            color = Color(0xFF0F172A).copy(alpha = 0.65f),
            radius = webR * 0.16f,
            center = Offset(l.centerX + webR * 0.36f, l.crankY + webR * 0.48f)
        )
        // Bright steel ridge toward crankpin throw
        drawLine(
            color = Color.White.copy(alpha = 0.25f),
            start = Offset(l.centerX, l.crankY - 4f),
            end = Offset(l.centerX, l.crankY - l.crankRadiusPx + 5f),
            strokeWidth = 3f,
            cap = StrokeCap.Round
        )
    }

    // Orbit track hint circle showing crank throw diameter (visualizes stroke length!)
    drawCircle(
        color = TelemetryCyan.copy(alpha = 0.12f),
        radius = l.crankRadiusPx,
        center = Offset(l.centerX, l.crankY),
        style = Stroke(width = 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 5f), 0f))
    )

    // Main crankshaft center bearing hub
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFCBD5E1), Color(0xFF64748B), Color(0xFF334155)),
            center = Offset(l.centerX - 2f, l.crankY - 2f),
            radius = 12f
        ),
        radius = 9.5f,
        center = Offset(l.centerX, l.crankY)
    )
    drawCircle(
        color = Color(0xFF0F172A),
        radius = 4.2f,
        center = Offset(l.centerX, l.crankY)
    )
}

private fun DrawScope.drawConnectingRod(
    l: EngineDrawLayout,
    simulation: SimulationResult,
    snap: EngineCycleSnapshot
) {
    val rodType = simulation.config.rodType
    val isForged = rodType != RodType.STOCK
    val start = Offset(l.crankPinX, l.crankPinY)
    val end = Offset(l.centerX, l.pistonWristY)
    val dx = end.x - start.x
    val dy = end.y - start.y
    val len = hypot(dx, dy).coerceAtLeast(1f)
    val nx = -dy / len // perpendicular unit vector
    val ny = dx / len

    val bigW = if (isForged) 9.5f else 10.5f
    val smallW = if (isForged) 5.8f else 6.4f

    val rodBodyColor = if (isForged) {
        listOf(Color(0xFFCBD5E1), Color(0xFF64748B), Color(0xFF94A3B8))
    } else {
        listOf(Color(0xFF94A3B8), Color(0xFF475569), Color(0xFF64748B))
    }

    // Tapered I-beam connecting rod outline
    val rodPath = Path().apply {
        moveTo(start.x + nx * bigW, start.y + ny * bigW)
        lineTo(end.x + nx * smallW, end.y + ny * smallW)
        lineTo(end.x - nx * smallW, end.y - ny * smallW)
        lineTo(start.x - nx * bigW, start.y - ny * bigW)
        close()
    }
    drawPath(
        path = rodPath,
        brush = Brush.linearGradient(
            colors = rodBodyColor,
            start = Offset(start.x + nx * bigW, start.y + ny * bigW),
            end = Offset(start.x - nx * bigW, start.y - ny * bigW)
        )
    )
    drawPath(
        path = rodPath,
        color = Color(0xFFE2E8F0).copy(alpha = 0.48f),
        style = Stroke(width = 1.2f)
    )

    // Machined I-beam center recessed flute (huge realism detail!)
    val fluteInset = 0.14f
    val fluteEnd = 0.85f
    val fs = Offset(start.x + dx * fluteInset, start.y + dy * fluteInset)
    val fe = Offset(start.x + dx * fluteEnd, start.y + dy * fluteEnd)
    drawLine(
        color = Color(0xFF1E293B).copy(alpha = 0.72f),
        start = fs,
        end = fe,
        strokeWidth = if (isForged) 5.0f else 4.2f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = if (isForged) TelemetryCyan.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.15f),
        start = fs,
        end = fe,
        strokeWidth = 1.2f,
        cap = StrokeCap.Round
    )

    // Crankpin big-end journal & brass needle-bearing glow
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFE2E8F0), Color(0xFF64748B), Color(0xFF334155)),
            center = Offset(l.crankPinX - 2f, l.crankPinY - 2f),
            radius = 12f
        ),
        radius = 10.5f,
        center = start
    )
    drawCircle(
        color = Color(0xFFF59E0B).copy(alpha = 0.65f),
        radius = 6.2f,
        center = start,
        style = Stroke(width = 1.8f)
    )
    drawCircle(
        color = Color(0xFF0F172A),
        radius = 4.6f,
        center = start
    )

    // Subtle force flash on power stroke pushing down the connecting rod
    if (snap.phase == StrokePhase.POWER && snap.phaseFraction < 0.5f) {
        drawLine(
            color = RacingOrange.copy(alpha = (1f - snap.phaseFraction * 2f) * 0.45f),
            start = end,
            end = start,
            strokeWidth = 2.4f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawPistonAssembly(
    l: EngineDrawLayout,
    simulation: SimulationResult,
    snap: EngineCycleSnapshot
) {
    val pistonType = simulation.config.pistonType
    val left = l.centerX - l.halfBorePx + 2.2f
    val right = l.centerX + l.halfBorePx - 2.2f
    val w = right - left
    val top = l.pistonCrownY
    val bottom = top + l.pistonHeightPx

    // Crown profile height varies visually by PistonType!
    val domeRise = when (pistonType) {
        PistonType.STOCK_CAST -> 0f
        PistonType.FLAT_TOP_OEM -> 1.5f
        PistonType.HI_COMP_CAST -> 6.5f
        PistonType.FORGED_FLAT -> 2.5f
        PistonType.FORGED_DOME -> 9.0f
    }

    val pistonBody = Path().apply {
        moveTo(left, top + 2f)
        if (domeRise >= 5f) {
            // High-compression racing dome with valve-relief eyebrows
            lineTo(left + w * 0.14f, top + 2f)
            lineTo(left + w * 0.24f, top - domeRise)
            lineTo(left + w * 0.76f, top - domeRise)
            lineTo(left + w * 0.86f, top + 2f)
        } else {
            lineTo(left + w * 0.08f, top - domeRise)
            lineTo(left + w * 0.92f, top - domeRise)
        }
        lineTo(right, top + 2f)
        lineTo(right, bottom - 4f)
        lineTo(right - 4f, bottom)
        // Slight arched skirt cut-out at bottom exposing wrist pin/rod
        lineTo(l.centerX + w * 0.28f, bottom)
        quadraticTo(l.centerX, bottom - 10f, l.centerX - w * 0.28f, bottom)
        lineTo(left + 4f, bottom)
        lineTo(left, bottom - 4f)
        close()
    }

    // Brushed forged aluminum 3D cylindrical gradient
    val crownHeatGlow = if (snap.combustionGlowAlpha > 0.15f) {
        lerp(Color(0xFF94A3B8), Color(0xFFFDE68A), snap.combustionGlowAlpha * 0.35f)
    } else {
        Color(0xFF94A3B8)
    }
    val metalColors = if (pistonType == PistonType.FORGED_FLAT || pistonType == PistonType.FORGED_DOME) {
        listOf(Color(0xFF475569), Color(0xFFE2E8F0), Color(0xFFF8FAFC), Color(0xFF94A3B8), Color(0xFF334155))
    } else {
        listOf(Color(0xFF3B4758), Color(0xFFB4C0CE), crownHeatGlow, Color(0xFF7B8797), Color(0xFF2D3748))
    }
    drawPath(
        path = pistonBody,
        brush = Brush.horizontalGradient(
            0.0f to metalColors[0],
            0.22f to metalColors[1],
            0.40f to metalColors[2],
            0.74f to metalColors[3],
            1.0f to metalColors[4],
            startX = left,
            endX = right
        )
    )
    drawPath(
        path = pistonBody,
        color = Color(0xFFE2E8F0).copy(alpha = 0.55f),
        style = Stroke(width = 1.3f, join = StrokeJoin.Round)
    )

    // Glowing thermal rim along piston crown during power stroke
    if (snap.combustionGlowAlpha > 0.08f) {
        drawLine(
            color = lerp(RacingOrange, Color(0xFFFEF08A), snap.combustionGlowAlpha).copy(alpha = snap.combustionGlowAlpha * 0.9f),
            start = Offset(left + w * 0.10f, top - domeRise * 0.85f),
            end = Offset(right - w * 0.10f, top - domeRise * 0.85f),
            strokeWidth = 2.8f,
            cap = StrokeCap.Round
        )
    }

    // 3 Machined Piston Rings + dark ring lands (Top comp, 2nd scraper, Oil control ring)
    val ringYs = listOf(top + 6.5f, top + 12.0f, top + 18.0f)
    val ringColors = listOf(Color(0xFFE2E8F0), Color(0xFF94A3B8), Color(0xFFD97706))
    ringYs.forEachIndexed { idx, ry ->
        // Dark recessed groove
        drawRect(
            color = Color(0xFF0F172A),
            topLeft = Offset(left + 0.5f, ry - 1.3f),
            size = Size(w - 1f, 3.0f)
        )
        // Metallic ring outer edge
        drawLine(
            color = ringColors[idx],
            start = Offset(left - 0.5f, ry),
            end = Offset(right + 0.5f, ry),
            strokeWidth = if (idx == 0) 1.8f else 1.4f
        )
    }

    // Small-end connecting rod overlap shadow + Machined Wrist Pin (สลักลูกสูบ) + C-Clip
    val pinR = (w * 0.135f).coerceIn(6.5f, 11.5f)
    drawCircle(
        color = Color(0xFF0F172A).copy(alpha = 0.52f),
        radius = pinR + 2.5f,
        center = Offset(l.centerX, l.pistonWristY)
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFF8FAFC), Color(0xFF94A3B8), Color(0xFF475569)),
            center = Offset(l.centerX - 2f, l.pistonWristY - 2f),
            radius = pinR
        ),
        radius = pinR,
        center = Offset(l.centerX, l.pistonWristY)
    )
    // Hollow center bore of floating wrist pin
    drawCircle(
        color = Color(0xFF0F172A),
        radius = pinR * 0.54f,
        center = Offset(l.centerX, l.pistonWristY)
    )
    // Retaining circlip notch
    drawCircle(
        color = TelemetryCyan.copy(alpha = 0.6f),
        radius = pinR * 0.78f,
        center = Offset(l.centerX, l.pistonWristY),
        style = Stroke(width = 1.0f)
    )
}

private fun DrawScope.drawCylinderHead(
    l: EngineDrawLayout,
    simulation: SimulationResult,
    snap: EngineCycleSnapshot
) {
    // Head gasket / spacer stack proportional to config.headSpacerMm
    val gasketH = (3.5f + l.spacerPx).coerceIn(3.5f, 10f)
    drawRect(
        brush = Brush.horizontalGradient(
            colors = if (simulation.config.headSpacerMm > 0.1f) {
                listOf(Color(0xFFB45309), Color(0xFFF59E0B), Color(0xFFB45309))
            } else {
                listOf(Color(0xFF334155), Color(0xFF64748B), Color(0xFF334155))
            },
            startX = l.centerX - l.blockOuterHalfW,
            endX = l.centerX + l.blockOuterHalfW
        ),
        topLeft = Offset(l.centerX - l.blockOuterHalfW, l.deckY - gasketH),
        size = Size(l.blockOuterHalfW * 2f, gasketH)
    )

    // Cylinder head solid roof framing the combustion dome & sealing left/right shoulders
    val headShoulderW = l.blockOuterHalfW - l.halfBorePx + 4f
    val roofH = (l.chamberTopY - l.headTopY).coerceAtLeast(18f)
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF475569), Color(0xFF283241), Color(0xFF1E293B)),
            startY = l.headTopY,
            endY = l.chamberTopY + 8f
        ),
        topLeft = Offset(l.centerX - l.blockOuterHalfW, l.headTopY),
        size = Size(headShoulderW, l.deckY - l.headTopY - gasketH + 2f),
        cornerRadius = CornerRadius(4f, 4f)
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF475569), Color(0xFF283241), Color(0xFF1E293B)),
            startY = l.headTopY,
            endY = l.chamberTopY + 8f
        ),
        topLeft = Offset(l.centerX + l.halfBorePx - 4f, l.headTopY),
        size = Size(headShoulderW, l.deckY - l.headTopY - gasketH + 2f),
        cornerRadius = CornerRadius(4f, 4f)
    )

    // Combustion chamber roof dome highlight line
    val roofHighlight = lerp(Color(0xFF64748B), RacingOrange, snap.combustionGlowAlpha * 0.45f)
    drawLine(
        color = roofHighlight,
        start = Offset(l.centerX - l.halfBorePx, l.chamberTopY),
        end = Offset(l.centerX + l.halfBorePx, l.chamberTopY),
        strokeWidth = 3.0f
    )
    // Valve cover upper rim
    drawLine(
        color = Color(0xFF94A3B8).copy(alpha = 0.35f),
        start = Offset(l.centerX - l.blockOuterHalfW, l.headTopY),
        end = Offset(l.centerX + l.blockOuterHalfW, l.headTopY),
        strokeWidth = 2.0f
    )
    // Left/Right top frame edges (subtle valve chamber enclosure)
    drawRect(
        color = Color(0xFF1E293B).copy(alpha = 0.38f),
        topLeft = Offset(l.centerX - l.halfBorePx, l.headTopY),
        size = Size(l.boreWidthPx, roofH * 0.55f)
    )
}

private fun DrawScope.drawValvetrainAndCams(
    l: EngineDrawLayout,
    simulation: SimulationResult,
    snap: EngineCycleSnapshot
) {
    val springType = simulation.config.valveSpringType
    val intakeValveX = l.centerX - l.halfBorePx * 0.48f
    val exhaustValveX = l.centerX + l.halfBorePx * 0.48f
    val valveHeadHalfW = (l.halfBorePx * 0.28f + simulation.config.addedValveMm * 0.6f).coerceIn(10f, 21f)

    // Camshaft rotates at EXACT HALF crankshaft speed!
    val camDeg = snap.cycleDeg * 0.5f

    drawSingleValveAssembly(
        x = intakeValveX,
        seatY = l.chamberTopY + 1f,
        topRetainerRestY = l.headTopY + 14f,
        liftPx = snap.intakeValveLiftNorm * l.valveMaxLiftPx,
        valveHeadHalfW = valveHeadHalfW,
        stemAngleDeg = -8f,
        accentColor = TelemetryCyan,
        camDeg = camDeg - 52f, // Peak intake lift at crank 104° (cam 52°) -> lobe nose points straight down!
        springType = springType,
        isFloating = snap.isValveFloating && snap.intakeValveLiftNorm > 0.05f
    )

    drawSingleValveAssembly(
        x = exhaustValveX,
        seatY = l.chamberTopY + 1f,
        topRetainerRestY = l.headTopY + 14f,
        liftPx = snap.exhaustValveLiftNorm * l.valveMaxLiftPx,
        valveHeadHalfW = valveHeadHalfW * 0.88f,
        stemAngleDeg = 8f,
        accentColor = RacingOrange,
        camDeg = camDeg - 308f, // Peak exhaust lift at crank 616° (cam 308°) -> lobe nose points straight down!
        springType = springType,
        isFloating = snap.isValveFloating && snap.exhaustValveLiftNorm > 0.05f
    )
}

private fun DrawScope.drawSingleValveAssembly(
    x: Float,
    seatY: Float,
    topRetainerRestY: Float,
    liftPx: Float,
    valveHeadHalfW: Float,
    stemAngleDeg: Float,
    accentColor: Color,
    camDeg: Float,
    springType: ValveSpringType,
    isFloating: Boolean
) {
    rotate(degrees = stemAngleDeg, pivot = Offset(x, seatY)) {
        val currentHeadY = seatY + liftPx
        val retainerY = topRetainerRestY + liftPx
        val springBottomY = seatY - 6f

        // Dynamic coil spring compressing smoothly as retainer pushes downward!
        val springColor = when {
            isFloating -> StatusCritical
            springType == ValveSpringType.TITANIUM_DUAL -> Color(0xFF38BDF8)
            springType == ValveSpringType.STIFF -> RacingOrange
            else -> Color(0xFFCBD5E1)
        }
        drawValveSpringCoils(
            cx = x,
            topY = retainerY + 3f,
            bottomY = springBottomY,
            halfWidth = 6.2f,
            coils = 4,
            color = springColor,
            strokeW = if (springType == ValveSpringType.STOCK) 1.7f else 2.2f
        )
        // Inner dual spring for TITANIUM_DUAL
        if (springType == ValveSpringType.TITANIUM_DUAL) {
            drawValveSpringCoils(
                cx = x,
                topY = retainerY + 4f,
                bottomY = springBottomY,
                halfWidth = 3.8f,
                coils = 4,
                color = Color(0xFFE2E8F0).copy(alpha = 0.85f),
                strokeW = 1.2f
            )
        }

        // Valve guide sleeve
        drawRect(
            color = Color(0xFF334155),
            topLeft = Offset(x - 3.6f, seatY - 17f),
            size = Size(7.2f, 14f)
        )

        // Valve stem
        drawLine(
            color = Color(0xFFE2E8F0),
            start = Offset(x, retainerY),
            end = Offset(x, currentHeadY),
            strokeWidth = 3.1f,
            cap = StrokeCap.Round
        )

        // Valve retainer cap
        drawRoundRect(
            color = if (springType == ValveSpringType.TITANIUM_DUAL) Color(0xFF7DD3FC) else Color(0xFF94A3B8),
            topLeft = Offset(x - 7.5f, retainerY - 3f),
            size = Size(15f, 4.5f),
            cornerRadius = CornerRadius(2f, 2f)
        )

        // Valve tulip head
        val headPath = Path().apply {
            moveTo(x - valveHeadHalfW, currentHeadY + 1.5f)
            lineTo(x + valveHeadHalfW, currentHeadY + 1.5f)
            lineTo(x + valveHeadHalfW * 0.35f, currentHeadY - 4.2f)
            lineTo(x - valveHeadHalfW * 0.35f, currentHeadY - 4.2f)
            close()
        }
        drawPath(
            path = headPath,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFCBD5E1), Color(0xFF475569)),
                startY = currentHeadY - 4f,
                endY = currentHeadY + 2f
            )
        )
        drawLine(
            color = if (isFloating) StatusCritical else accentColor.copy(alpha = if (liftPx > 1.5f) 0.9f else 0.35f),
            start = Offset(x - valveHeadHalfW + 1f, currentHeadY + 1.2f),
            end = Offset(x + valveHeadHalfW - 1f, currentHeadY + 1.2f),
            strokeWidth = 2.0f
        )

        // Rotating Camshaft lobe sitting above the retainer bucket (syncs at 0.5x crank speed!)
        val camCenterY = topRetainerRestY - 10f
        rotate(degrees = camDeg, pivot = Offset(x, camCenterY)) {
            val lobePath = Path().apply {
                addOval(Rect(x - 7.2f, camCenterY - 7.2f, x + 7.2f, camCenterY + 7.2f))
                moveTo(x - 5.8f, camCenterY)
                quadraticTo(x, camCenterY + 14.5f, x + 5.8f, camCenterY)
                close()
            }
            drawPath(
                path = lobePath,
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFE2E8F0), Color(0xFF475569)),
                    center = Offset(x, camCenterY),
                    radius = 12f
                )
            )
            drawPath(
                path = lobePath,
                color = Color(0xFFCBD5E1).copy(alpha = 0.65f),
                style = Stroke(width = 1.0f)
            )
        }
        // Cam shaft center pin
        drawCircle(color = Color(0xFF0F172A), radius = 3.0f, center = Offset(x, camCenterY))
        drawCircle(color = accentColor.copy(alpha = 0.65f), radius = 1.4f, center = Offset(x, camCenterY))
    }
}

private fun DrawScope.drawValveSpringCoils(
    cx: Float,
    topY: Float,
    bottomY: Float,
    halfWidth: Float,
    coils: Int,
    color: Color,
    strokeW: Float
) {
    val span = (bottomY - topY).coerceAtLeast(6f)
    val path = Path()
    val segs = coils * 2
    path.moveTo(cx - halfWidth, topY)
    for (i in 1..segs) {
        val frac = i.toFloat() / segs
        val y = topY + span * frac
        val x = if (i % 2 == 1) cx + halfWidth else cx - halfWidth
        path.lineTo(x, y)
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawSparkPlugAndArc(
    l: EngineDrawLayout,
    snap: EngineCycleSnapshot
) {
    val cx = l.centerX
    val tipY = l.chamberTopY + 5f
    val bodyTopY = l.headTopY - 4f

    // Ribbed white ceramic insulator
    drawRoundRect(
        brush = Brush.horizontalGradient(
            colors = listOf(Color(0xFF94A3B8), Color(0xFFF8FAFC), Color(0xFF64748B)),
            startX = cx - 4.5f,
            endX = cx + 4.5f
        ),
        topLeft = Offset(cx - 4.2f, bodyTopY),
        size = Size(8.4f, 18f),
        cornerRadius = CornerRadius(2f, 2f)
    )
    // Ceramic insulator ribs
    for (r in 0..2) {
        val ry = bodyTopY + 4f + r * 4.5f
        drawLine(Color(0xFFCBD5E1), Offset(cx - 5f, ry), Offset(cx + 5f, ry), strokeWidth = 1.6f)
    }

    // Steel hex nut & threaded body descending into combustion roof
    drawRect(
        brush = Brush.horizontalGradient(
            colors = listOf(Color(0xFF334155), Color(0xFFCBD5E1), Color(0xFF475569)),
            startX = cx - 6f,
            endX = cx + 6f
        ),
        topLeft = Offset(cx - 6f, bodyTopY + 17f),
        size = Size(12f, (l.chamberTopY - (bodyTopY + 17f)).coerceAtLeast(8f))
    )

    // Center electrode + curved ground strap
    drawLine(Color(0xFFE2E8F0), Offset(cx, l.chamberTopY), Offset(cx, tipY - 1f), strokeWidth = 2.0f)
    val strap = Path().apply {
        moveTo(cx + 3.5f, l.chamberTopY)
        lineTo(cx + 3.5f, tipY + 3.5f)
        lineTo(cx - 1.2f, tipY + 3.5f)
    }
    drawPath(strap, color = Color(0xFF94A3B8), style = Stroke(width = 1.5f, join = StrokeJoin.Round))

    // High-voltage electric spark arc flash right before TDC!
    if (snap.isSparkFiring) {
        // Intense radial blue-white plasma bloom
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White,
                    Color(0xFF38BDF8).copy(alpha = 0.85f),
                    Color(0xFF818CF8).copy(alpha = 0.35f),
                    Color.Transparent
                ),
                center = Offset(cx, tipY + 1.5f),
                radius = 18f
            ),
            radius = 18f,
            center = Offset(cx, tipY + 1.5f)
        )
        // Jagged lightning arc bolts across spark gap
        val bolt = Path().apply {
            moveTo(cx, tipY - 1f)
            lineTo(cx - 2.6f, tipY + 0.8f)
            lineTo(cx + 1.8f, tipY + 2.0f)
            lineTo(cx - 0.8f, tipY + 3.5f)
        }
        drawPath(bolt, color = Color.White, style = Stroke(width = 2.2f, cap = StrokeCap.Round))
        drawPath(bolt, color = Color(0xFF7DD3FC).copy(alpha = 0.7f), style = Stroke(width = 4.2f, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawCadAnnotations(
    l: EngineDrawLayout,
    simulation: SimulationResult,
    snap: EngineCycleSnapshot
) {
    // TDC & BDC hairline ticks on left side of cylinder bore
    val tickX1 = l.centerX - l.blockOuterHalfW - 14f
    val tickX2 = l.centerX - l.blockOuterHalfW - 4f

    drawLine(
        color = TelemetryCyan.copy(alpha = if (snap.pistonNormFromTdc < 0.08f) 0.95f else 0.38f),
        start = Offset(tickX1, l.tdcCrownY),
        end = Offset(tickX2, l.tdcCrownY),
        strokeWidth = if (snap.pistonNormFromTdc < 0.08f) 2.2f else 1.2f
    )
    drawLine(
        color = RacingOrange.copy(alpha = if (snap.pistonNormFromTdc > 0.92f) 0.95f else 0.38f),
        start = Offset(tickX1, l.bdcCrownY),
        end = Offset(tickX2, l.bdcCrownY),
        strokeWidth = if (snap.pistonNormFromTdc > 0.92f) 2.2f else 1.2f
    )

    // Piston-to-Valve (PTV) clearance pulsing danger ring if valve comes dangerously close to piston crown!
    if (snap.ptvWarningActive) {
        drawCircle(
            color = StatusCritical.copy(alpha = 0.65f),
            radius = 16f,
            center = Offset(l.centerX, l.tdcCrownY - 2f),
            style = Stroke(width = 2.5f)
        )
    }

    // Critical bore-exceeds-crankcase glowing warning edges
    if (simulation.config.boreMm > simulation.platform.maxBoreMm) {
        drawRect(
            color = StatusCritical.copy(alpha = 0.35f + abs(sin(snap.crankRad)).toFloat() * 0.35f),
            topLeft = Offset(l.centerX - l.halfBorePx - l.sleevePx, l.deckY),
            size = Size(l.sleevePx, 36f),
            style = Stroke(width = 2f)
        )
        drawRect(
            color = StatusCritical.copy(alpha = 0.35f + abs(sin(snap.crankRad)).toFloat() * 0.35f),
            topLeft = Offset(l.centerX + l.halfBorePx, l.deckY),
            size = Size(l.sleevePx, 36f),
            style = Stroke(width = 2f)
        )
    }
}

private fun DrawScope.drawXrayHousingOverlay(
    l: EngineDrawLayout,
    simulation: SimulationResult
) {
    val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
    val wireColor = TelemetryCyan.copy(alpha = 0.38f)

    // Wireframe crankcase silhouette
    drawCircle(
        color = wireColor,
        radius = l.crankcaseRadiusPx + 10f,
        center = Offset(l.centerX, l.crankY),
        style = Stroke(width = 1.4f, pathEffect = dash)
    )
    // Wireframe cylinder block outer boundary
    val blockBottomY = l.crankY - l.crankcaseRadiusPx * 0.45f
    drawRoundRect(
        color = wireColor,
        topLeft = Offset(l.centerX - l.blockOuterHalfW, l.headTopY),
        size = Size(l.blockOuterHalfW * 2f, (blockBottomY - l.headTopY).coerceAtLeast(30f)),
        cornerRadius = CornerRadius(6f, 6f),
        style = Stroke(width = 1.2f, pathEffect = dash)
    )
    // Highlight sleeve thickness even in X-Ray mode
    val sleeveColor = when {
        simulation.config.boreMm > simulation.platform.maxBoreMm -> StatusCritical.copy(alpha = 0.6f)
        simulation.sleeveWallMm < 2.0f -> StatusWarning.copy(alpha = 0.55f)
        else -> Color(0xFF94A3B8).copy(alpha = 0.32f)
    }
    drawRect(
        color = sleeveColor,
        topLeft = Offset(l.centerX - l.halfBorePx - l.sleevePx, l.deckY),
        size = Size(l.sleevePx, (blockBottomY - l.deckY + 8f).coerceAtLeast(24f))
    )
    drawRect(
        color = sleeveColor,
        topLeft = Offset(l.centerX + l.halfBorePx, l.deckY),
        size = Size(l.sleevePx, (blockBottomY - l.deckY + 8f).coerceAtLeast(24f))
    )
}

private fun DrawScope.drawForceAndFlowVectors(
    l: EngineDrawLayout,
    snap: EngineCycleSnapshot
) {
    // 1. Downward Combustion / Compression Force Vector on piston crown
    val pNorm = ((snap.cylinderPressureBar - 2.0f) / 70f).coerceIn(0f, 1f)
    if (pNorm > 0.10f) {
        val len = 14f + pNorm * 28f
        val topY = (l.pistonCrownY - len - 4f).coerceAtLeast(l.chamberTopY + 4f)
        val endY = l.pistonCrownY - 2f
        if (endY - topY > 8f) {
            val vecColor = lerp(Color(0xFFFDE047), RacingOrange, pNorm)
            drawVectorArrow(
                start = Offset(l.centerX, topY),
                end = Offset(l.centerX, endY),
                color = vecColor.copy(alpha = 0.90f),
                strokeW = 2.6f + pNorm * 1.4f,
                headSize = 7f
            )
        }
    }

    // 2. Lateral Side-Thrust Vector pushing piston skirt against cylinder wall
    if (snap.sideThrustFactor > 0.18f) {
        val pushLeft = snap.rodAngleRad > 0f
        val startX = if (pushLeft) l.centerX - l.halfBorePx + 3f else l.centerX + l.halfBorePx - 3f
        val dir = if (pushLeft) -1f else 1f
        val len = 12f + snap.sideThrustFactor * 20f
        val vy = l.pistonWristY
        drawVectorArrow(
            start = Offset(startX, vy),
            end = Offset(startX + dir * len, vy),
            color = RacingOrange.copy(alpha = 0.55f + snap.sideThrustFactor * 0.4f),
            strokeW = 2.4f,
            headSize = 6f
        )
    }

    // 3. Intake Air-Fuel Flow Arrow
    if (snap.intakeMistAlpha > 0.15f) {
        val portY = l.chamberTopY - 20f
        val leftOuter = l.centerX - l.blockOuterHalfW - 20f
        drawVectorArrow(
            start = Offset(leftOuter + 2f, portY - 8f),
            end = Offset(leftOuter + 28f, portY + 2f),
            color = TelemetryCyan.copy(alpha = snap.intakeMistAlpha * 0.95f),
            strokeW = 2.4f,
            headSize = 6.5f
        )
    }

    // 4. Exhaust Gas Flow Arrow
    if (snap.exhaustPlumeAlpha > 0.15f) {
        val portY = l.chamberTopY - 20f
        val rightOuter = l.centerX + l.blockOuterHalfW + 20f
        drawVectorArrow(
            start = Offset(rightOuter - 28f, portY + 2f),
            end = Offset(rightOuter - 2f, portY - 8f),
            color = RacingOrange.copy(alpha = snap.exhaustPlumeAlpha * 0.95f),
            strokeW = 2.4f,
            headSize = 6.5f
        )
    }
}

private fun DrawScope.drawVectorArrow(
    start: Offset,
    end: Offset,
    color: Color,
    strokeW: Float,
    headSize: Float
) {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val len = hypot(dx, dy).coerceAtLeast(1f)
    val ux = dx / len
    val uy = dy / len
    val px = -uy
    val py = ux

    drawLine(color = color, start = start, end = end, strokeWidth = strokeW, cap = StrokeCap.Round)
    val wing1 = Offset(end.x - ux * headSize + px * (headSize * 0.58f), end.y - uy * headSize + py * (headSize * 0.58f))
    val wing2 = Offset(end.x - ux * headSize - px * (headSize * 0.58f), end.y - uy * headSize - py * (headSize * 0.58f))
    drawLine(color = color, start = end, end = wing1, strokeWidth = strokeW, cap = StrokeCap.Round)
    drawLine(color = color, start = end, end = wing2, strokeWidth = strokeW, cap = StrokeCap.Round)
}
