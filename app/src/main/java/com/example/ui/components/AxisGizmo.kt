package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.renderer.CameraPreset
import com.example.ui.theme.AxisXColor
import com.example.ui.theme.AxisYColor
import com.example.ui.theme.AxisZColor
import kotlin.math.cos
import kotlin.math.sin

private data class ProjectedAxis(
    val label: String,
    val sx: Float,
    val sy: Float,
    val depth: Float,
    val color: Color,
    val positive: Boolean
)

/**
 * Real-time Blender-style 3D Orientation Axis Gizmo.
 * Syncs with OrbitCamera yaw/pitch and expands quick orthographic view snaps on tap.
 */
@Composable
fun AxisGizmoWidget(
    yawDeg: Float,
    pitchDeg: Float,
    onSelectPreset: (CameraPreset) -> Unit,
    modifier: Modifier = Modifier
) {
    var showPresets by remember { mutableStateOf(false) }
    val gizmoDesc = stringResource(R.string.cd_axis_gizmo)
    val surfaceBg = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f)
    val outlineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(surfaceBg)
                .border(1.dp, outlineColor, CircleShape)
                .testTag("axis_gizmo_button")
                .semantics { contentDescription = gizmoDesc }
                .clickable { showPresets = !showPresets },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(58.dp)) {
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                val radius = size.minDimension * 0.34f

                val yaw = Math.toRadians(yawDeg.toDouble())
                val pitch = Math.toRadians(pitchDeg.toDouble())
                val cosY = cos(yaw).toFloat()
                val sinY = sin(yaw).toFloat()
                val cosP = cos(pitch).toFloat()
                val sinP = sin(pitch).toFloat()

                fun project(vx: Float, vy: Float, vz: Float, label: String, color: Color, pos: Boolean): ProjectedAxis {
                    // World to Camera basis matching OrbitCamera lookAt
                    val rx = vx * cosY - vz * sinY
                    val rz0 = vx * sinY + vz * cosY
                    val ry = vy * cosP - rz0 * sinP
                    val rz = vy * sinP + rz0 * cosP
                    return ProjectedAxis(
                        label = label,
                        sx = cx + rx * radius,
                        sy = cy - ry * radius,
                        depth = rz,
                        color = color,
                        positive = pos
                    )
                }

                val axes = listOf(
                    project(1f, 0f, 0f, "X", AxisXColor, true),
                    project(-1f, 0f, 0f, "-X", AxisXColor.copy(alpha = 0.40f), false),
                    project(0f, 1f, 0f, "Y", AxisYColor, true),
                    project(0f, -1f, 0f, "-Y", AxisYColor.copy(alpha = 0.40f), false),
                    project(0f, 0f, 1f, "Z", AxisZColor, true),
                    project(0f, 0f, -1f, "-Z", AxisZColor.copy(alpha = 0.40f), false)
                ).sortedBy { it.depth }

                val textPaint = android.graphics.Paint().apply {
                    isAntiAlias = true
                    textAlign = android.graphics.Paint.Align.CENTER
                    textSize = 22f
                    isFakeBoldText = true
                    color = android.graphics.Color.rgb(18, 20, 24)
                }

                for (ax in axes) {
                    if (ax.positive) {
                        drawLine(
                            color = ax.color.copy(alpha = 0.9f),
                            start = Offset(cx, cy),
                            end = Offset(ax.sx, ax.sy),
                            strokeWidth = 3.2f,
                            cap = StrokeCap.Round
                        )
                    }
                    val dotR = if (ax.positive) 9.5f else 5.2f
                    drawCircle(
                        color = ax.color,
                        radius = dotR,
                        center = Offset(ax.sx, ax.sy)
                    )
                    if (ax.positive) {
                        drawContext.canvas.nativeCanvas.drawText(
                            ax.label,
                            ax.sx,
                            ax.sy + 7.5f,
                            textPaint
                        )
                    }
                }
            }
        }

        AnimatedVisibility(visible = showPresets) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.90f))
                    .border(1.dp, outlineColor, RoundedCornerShape(12.dp))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(CameraPreset.ISO, CameraPreset.FRONT, CameraPreset.RIGHT, CameraPreset.TOP).forEach { preset ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                onSelectPreset(preset)
                                showPresets = false
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("camera_preset_${preset.name.lowercase()}")
                    ) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
