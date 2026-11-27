package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.components.StatusBadge
import com.example.ui.viewmodel.WorkspaceViewModel
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

private data class Vec3(val x: Float, val y: Float, val z: Float)

private data class MeshBox(
    val name: String,
    val center: Vec3,
    val halfSize: Vec3,
    val explodeDir: Vec3,
    val tintFactor: Float = 1f,
    val essentialForLowPoly: Boolean = true
)

private val MECHA_PARTS = listOf(
    MeshBox("Core Reactor", Vec3(0f, 0.1f, 0f), Vec3(0.45f, 0.55f, 0.35f), Vec3(0f, 0f, 0f), 1.0f, true),
    MeshBox("Helm Visor", Vec3(0f, 0.92f, 0.05f), Vec3(0.28f, 0.24f, 0.28f), Vec3(0f, 0.7f, 0f), 1.2f, true),
    MeshBox("Left Pauldron", Vec3(-0.72f, 0.35f, 0f), Vec3(0.22f, 0.38f, 0.24f), Vec3(-0.8f, 0.2f, 0f), 0.85f, true),
    MeshBox("Right Pauldron", Vec3(0.72f, 0.35f, 0f), Vec3(0.22f, 0.38f, 0.24f), Vec3(0.8f, 0.2f, 0f), 0.85f, true),
    MeshBox("Thruster Pack", Vec3(0f, 0.15f, -0.52f), Vec3(0.32f, 0.42f, 0.16f), Vec3(0f, 0.1f, -0.9f), 0.75f, false)
)

private val CRYSTAL_PARTS = listOf(
    MeshBox("Forge Plinth", Vec3(0f, -0.55f, 0f), Vec3(0.85f, 0.18f, 0.85f), Vec3(0f, -0.6f, 0f), 0.75f, true),
    MeshBox("Runic Spire", Vec3(0f, 0.25f, 0f), Vec3(0.26f, 0.68f, 0.26f), Vec3(0f, 0.6f, 0f), 1.25f, true),
    MeshBox("Orbit Pylon W", Vec3(-0.78f, 0.05f, 0f), Vec3(0.14f, 0.42f, 0.14f), Vec3(-0.7f, 0.2f, 0f), 1.0f, true),
    MeshBox("Orbit Pylon E", Vec3(0.78f, 0.05f, 0f), Vec3(0.14f, 0.42f, 0.14f), Vec3(0.7f, 0.2f, 0f), 1.0f, true),
    MeshBox("Crown Halo", Vec3(0f, 1.05f, 0f), Vec3(0.45f, 0.08f, 0.45f), Vec3(0f, 1.0f, 0f), 1.15f, false)
)

private val KART_PARTS = listOf(
    MeshBox("Monocoque Chassis", Vec3(0f, 0f, 0f), Vec3(0.46f, 0.2f, 0.95f), Vec3(0f, 0f, 0f), 1.0f, true),
    MeshBox("Aero Spoiler", Vec3(0f, 0.42f, -0.82f), Vec3(0.58f, 0.1f, 0.18f), Vec3(0f, 0.8f, -0.5f), 1.2f, false),
    MeshBox("Front Wheel L", Vec3(-0.66f, -0.15f, 0.62f), Vec3(0.14f, 0.22f, 0.22f), Vec3(-0.6f, 0f, 0.3f), 0.7f, true),
    MeshBox("Front Wheel R", Vec3(0.66f, -0.15f, 0.62f), Vec3(0.14f, 0.22f, 0.22f), Vec3(0.6f, 0f, 0.3f), 0.7f, true),
    MeshBox("Rear Wheel L", Vec3(-0.7f, -0.14f, -0.62f), Vec3(0.18f, 0.25f, 0.25f), Vec3(-0.6f, 0f, -0.3f), 0.7f, true),
    MeshBox("Rear Wheel R", Vec3(0.7f, -0.14f, -0.62f), Vec3(0.18f, 0.25f, 0.25f), Vec3(0.6f, 0f, -0.3f), 0.7f, true)
)

private class Reusable3DBuffers {
    val path = Path()
    val cornerX = FloatArray(8)
    val cornerY = FloatArray(8)
    val cornerZ = FloatArray(8)
    val faceOrder = mutableListOf<FaceRenderCommand>()

    fun reset() {
        path.reset()
        faceOrder.clear()
    }
}

private data class FaceRenderCommand(
    val depth: Float,
    val x0: Float, val y0: Float,
    val x1: Float, val y1: Float,
    val x2: Float, val y2: Float,
    val x3: Float, val y3: Float,
    val fillColor: Color,
    val strokeColor: Color,
    val strokeWidthPx: Float
)

@Composable
fun Scene3DScreen(
    viewModel: WorkspaceViewModel
) {
    val density = LocalDensity.current.density
    val cappedPixelRatio = density.coerceAtMost(2f)

    val modelNames = listOf("Cyber Mecha Guardian", "Arcane Crystal Forge", "Hyper-Kart Racer")
    val finishes = listOf("Cobalt", "Crimson", "Gold")
    val lightingModes = listOf("Studio", "Sunset", "Cyber")

    var selectedModel by remember { mutableStateOf(modelNames[0]) }
    var selectedFinish by remember { mutableStateOf(finishes[0]) }
    var selectedLighting by remember { mutableStateOf(lightingModes[2]) }
    var yaw by remember { mutableFloatStateOf(0.55f) }
    var pitch by remember { mutableFloatStateOf(0.35f) }
    var zoom by remember { mutableFloatStateOf(1.0f) }
    var exploded by remember { mutableFloatStateOf(0f) }
    // On-demand rendering ("demand" frameloop) by default to prevent CPU/GPU drain & jank
    var autoRotate by remember { mutableStateOf(false) }
    var mobileLowPolyMode by remember { mutableStateOf(true) }
    var selectedPartName by remember { mutableStateOf<String?>(null) }

    // Lazy/deferred 3D mount: wait until main Compose UI frame settles before drawing 3D canvas
    var viewportReady by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        delay(80L)
        viewportReady = true
    }

    val renderBuffers = remember { Reusable3DBuffers() }

    // Explicit disposal of 3D buffers & stop rotation on screen exit to avoid memory leaks
    DisposableEffect(Unit) {
        onDispose {
            autoRotate = false
            renderBuffers.reset()
        }
    }

    LaunchedEffect(autoRotate, viewportReady) {
        if (!autoRotate || !viewportReady) return@LaunchedEffect
        while (autoRotate) {
            delay(48L)
            yaw += 0.022f
        }
    }

    val allParts = when (selectedModel) {
        modelNames[1] -> CRYSTAL_PARTS
        modelNames[2] -> KART_PARTS
        else -> MECHA_PARTS
    }
    val parts = remember(allParts, mobileLowPolyMode) {
        if (mobileLowPolyMode) allParts.filter { it.essentialForLowPoly } else allParts
    }

    val accentColor = when (selectedFinish) {
        "Crimson" -> Color(0xFFEF4444)
        "Gold" -> Color(0xFFF59E0B)
        else -> Color(0xFF06B6D4)
    }

    val bgBrush = when (selectedLighting) {
        "Sunset" -> Brush.verticalGradient(listOf(Color(0xFF2B122A), Color(0xFF0F172A)))
        "Studio" -> Brush.verticalGradient(listOf(Color(0xFF1E293B), Color(0xFF0F172A)))
        else -> Brush.verticalGradient(listOf(Color(0xFF05131F), Color(0xFF07090F)))
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isCompactMobile = maxWidth < 600.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("3D Asset Previewer", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Render on-demand (anti-lag) • Max pixelRatio ${"%.1f".format(cappedPixelRatio)}x",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusBadge(
                    if (autoRotate) "ANIMATED" else "DEMAND",
                    accentColor.copy(alpha = 0.2f),
                    accentColor
                )
            }

            // Performance control row for mobile
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (isCompactMobile) "Mode Performa Mobile (Low-Poly)" else "Mode Hemat Polygon & Memori",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            "Mengurangi polygon & grid otomatis agar bebas patah-patah.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = mobileLowPolyMode,
                        onCheckedChange = { mobileLowPolyMode = it }
                    )
                }
            }

            // Model selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                modelNames.forEach { name ->
                    FilterChip(
                        selected = selectedModel == name,
                        onClick = {
                            selectedModel = name
                            selectedPartName = null
                        },
                        label = { Text(name) }
                    )
                }
            }

            // Deferred Lazy 3D Viewport (waits for main UI frame before rendering 3D)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                color = Color(0xFF07090F)
            ) {
                if (!viewportReady) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(modifier = Modifier.size(32.dp))
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "Memuat Viewport 3D...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF9CA3AF)
                            )
                        }
                    }
                } else {
                    AnimatedVisibility(visible = true, enter = fadeIn()) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("scene_3d_canvas")
                                .pointerInput(Unit) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        autoRotate = false
                                        yaw += dragAmount.x * 0.01f
                                        pitch = (pitch + dragAmount.y * 0.01f).coerceIn(-1.2f, 1.2f)
                                    }
                                }
                        ) {
                            drawRect(brush = bgBrush)
                            drawGridFloor(
                                yaw = yaw,
                                pitch = pitch,
                                zoom = zoom,
                                color = accentColor,
                                gridHalfCount = if (mobileLowPolyMode) 2 else 3
                            )
                            draw3DMeshPartsBuffered(
                                buffers = renderBuffers,
                                parts = parts,
                                yaw = yaw,
                                pitch = pitch,
                                zoom = zoom,
                                exploded = exploded,
                                baseColor = accentColor,
                                highlightedName = selectedPartName,
                                pixelRatioScale = cappedPixelRatio / density.coerceAtLeast(1f),
                                simplifiedShading = mobileLowPolyMode
                            )
                        }
                    }
                }
            }

            // Camera Presets
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = { autoRotate = false; yaw = 0.55f; pitch = 0.35f; zoom = 1.0f }) { Text("Hero") }
                OutlinedButton(onClick = { autoRotate = false; yaw = 0.2f; pitch = 0.15f; zoom = 1.35f }) { Text("Close-Up") }
                OutlinedButton(onClick = { autoRotate = false; yaw = 0f; pitch = 1.15f; zoom = 0.95f }) { Text("Top") }
                OutlinedButton(onClick = { autoRotate = false; yaw = 3.14f; pitch = 0.25f; zoom = 1.0f }) { Text("Rear") }
                FilterChip(
                    selected = autoRotate,
                    onClick = { autoRotate = !autoRotate },
                    label = { Text("Auto-Rotate") }
                )
            }

            // Finishes & Lighting
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                finishes.forEach { fin ->
                    FilterChip(selected = selectedFinish == fin, onClick = { selectedFinish = fin }, label = { Text(fin) })
                }
                lightingModes.forEach { light ->
                    FilterChip(selected = selectedLighting == light, onClick = { selectedLighting = light }, label = { Text(light) })
                }
            }

            // Exploded View Slider
            Column {
                Text(
                    "Exploded View: ${(exploded * 100).toInt()}%",
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(
                    value = exploded,
                    onValueChange = { exploded = it },
                    valueRange = 0f..1f,
                    modifier = Modifier.testTag("exploded_view_slider")
                )
            }

            // Part Inspector chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                parts.forEach { part ->
                    FilterChip(
                        selected = selectedPartName == part.name,
                        onClick = {
                            selectedPartName = if (selectedPartName == part.name) null else part.name
                        },
                        label = { Text(part.name) }
                    )
                }
            }

            Button(
                onClick = {
                    viewModel.save3DPresetSnapshot(selectedModel, selectedFinish, selectedLighting, exploded)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_3d_preset_button")
            ) {
                Icon(Icons.Outlined.CloudUpload, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Save 3D Scene Preset to Cloud")
            }
        }
    }
}

private fun projectCoords(
    x: Float,
    y: Float,
    z: Float,
    cy: Float,
    sy: Float,
    cp: Float,
    sp: Float,
    zoom: Float,
    canvasWidth: Float,
    canvasHeight: Float
): Triple<Float, Float, Float> {
    val x1 = x * cy - z * sy
    val z1 = x * sy + z * cy
    val y2 = y * cp - z1 * sp
    val z2 = y * sp + z1 * cp

    val camDist = 4.2f
    val persp = (camDist / (camDist - z2).coerceAtLeast(1.0f)) * zoom
    val scale = minOf(canvasWidth, canvasHeight) * 0.24f
    val sx = canvasWidth / 2f + x1 * scale * persp
    val syScreen = canvasHeight / 2f - y2 * scale * persp
    return Triple(sx, syScreen, z2)
}

private fun DrawScope.drawGridFloor(
    yaw: Float,
    pitch: Float,
    zoom: Float,
    color: Color,
    gridHalfCount: Int
) {
    val cy = cos(yaw)
    val sy = sin(yaw)
    val cp = cos(pitch)
    val sp = sin(pitch)
    val strokePx = 1.dp.toPx()
    val gridColor = color.copy(alpha = 0.16f)

    for (i in -gridHalfCount..gridHalfCount) {
        val t = i * 0.5f
        val (ax1, ay1, _) = projectCoords(-1.5f, -0.8f, t, cy, sy, cp, sp, zoom, size.width, size.height)
        val (ax2, ay2, _) = projectCoords(1.5f, -0.8f, t, cy, sy, cp, sp, zoom, size.width, size.height)
        drawLine(gridColor, Offset(ax1, ay1), Offset(ax2, ay2), strokeWidth = strokePx)

        val (bx1, by1, _) = projectCoords(t, -0.8f, -1.5f, cy, sy, cp, sp, zoom, size.width, size.height)
        val (bx2, by2, _) = projectCoords(t, -0.8f, 1.5f, cy, sy, cp, sp, zoom, size.width, size.height)
        drawLine(gridColor, Offset(bx1, by1), Offset(bx2, by2), strokeWidth = strokePx)
    }
}

private val QUAD_INDICES = arrayOf(
    intArrayOf(0, 1, 2, 3),
    intArrayOf(4, 5, 6, 7),
    intArrayOf(0, 1, 5, 4),
    intArrayOf(2, 3, 7, 6),
    intArrayOf(0, 3, 7, 4),
    intArrayOf(1, 2, 6, 5)
)

private val QUAD_SHADES = floatArrayOf(0.72f, 0.95f, 0.62f, 1.0f, 0.78f, 0.85f)

private fun DrawScope.draw3DMeshPartsBuffered(
    buffers: Reusable3DBuffers,
    parts: List<MeshBox>,
    yaw: Float,
    pitch: Float,
    zoom: Float,
    exploded: Float,
    baseColor: Color,
    highlightedName: String?,
    pixelRatioScale: Float,
    simplifiedShading: Boolean
) {
    buffers.faceOrder.clear()
    val cy = cos(yaw)
    val sy = sin(yaw)
    val cp = cos(pitch)
    val sp = sin(pitch)

    for (part in parts) {
        val cx = part.center.x + part.explodeDir.x * exploded
        val cyCenter = part.center.y + part.explodeDir.y * exploded
        val cz = part.center.z + part.explodeDir.z * exploded
        val hs = part.halfSize

        for (c in 0 until 8) {
            val sx = if ((c == 1 || c == 2 || c == 5 || c == 6)) hs.x else -hs.x
            val syLocal = if ((c == 2 || c == 3 || c == 6 || c == 7)) hs.y else -hs.y
            val sz = if (c >= 4) hs.z else -hs.z
            val (px, py, pz) = projectCoords(
                cx + sx, cyCenter + syLocal, cz + sz,
                cy, sy, cp, sp, zoom, size.width, size.height
            )
            buffers.cornerX[c] = px
            buffers.cornerY[c] = py
            buffers.cornerZ[c] = pz
        }

        val isHighlighted = highlightedName == part.name
        val partColor = if (isHighlighted) Color.White else baseColor
        val strokePx = ((if (isHighlighted) 2.2f else 1.2f).dp.toPx()) * pixelRatioScale.coerceIn(0.6f, 1.0f)

        val faceCount = if (simplifiedShading && !isHighlighted) 5 else 6
        for (q in 0 until faceCount) {
            val idx = QUAD_INDICES[q]
            val avgDepth = (buffers.cornerZ[idx[0]] + buffers.cornerZ[idx[1]] +
                buffers.cornerZ[idx[2]] + buffers.cornerZ[idx[3]]) / 4f
            val alpha = (0.35f + 0.45f * QUAD_SHADES[q] * part.tintFactor).coerceIn(0.2f, 0.90f)
            buffers.faceOrder += FaceRenderCommand(
                depth = avgDepth,
                x0 = buffers.cornerX[idx[0]], y0 = buffers.cornerY[idx[0]],
                x1 = buffers.cornerX[idx[1]], y1 = buffers.cornerY[idx[1]],
                x2 = buffers.cornerX[idx[2]], y2 = buffers.cornerY[idx[2]],
                x3 = buffers.cornerX[idx[3]], y3 = buffers.cornerY[idx[3]],
                fillColor = partColor.copy(alpha = alpha * 0.42f),
                strokeColor = partColor,
                strokeWidthPx = strokePx
            )
        }
    }

    buffers.faceOrder.sortBy { it.depth }
    val path = buffers.path
    for (cmd in buffers.faceOrder) {
        path.reset()
        path.moveTo(cmd.x0, cmd.y0)
        path.lineTo(cmd.x1, cmd.y1)
        path.lineTo(cmd.x2, cmd.y2)
        path.lineTo(cmd.x3, cmd.y3)
        path.close()
        drawPath(path, color = cmd.fillColor)
        drawPath(path, color = cmd.strokeColor, style = Stroke(width = cmd.strokeWidthPx))
    }
}
