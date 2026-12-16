package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brightness5
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Grid4x4
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model3d.ShadingMode
import com.example.renderer.CameraPreset

/**
 * Clean, zero-overlap floating Studio Top HUD combining:
 * - Row 1: Compact brand emblem, active scene title + format chip, Import CTA, and Focus-Mode toggle
 * - Row 2: Compact icon-expanding Shading Switcher on left + live 3D XYZ Axis Gizmo cleanly aligned on right
 */
@Composable
fun ViewportTopBar(
    sceneTitle: String,
    formatBadge: String,
    shadingMode: ShadingMode,
    hudMinimal: Boolean,
    cameraYawDeg: Float,
    cameraPitchDeg: Float,
    onShadingModeSelected: (ShadingMode) -> Unit,
    onSelectCameraPreset: (CameraPreset) -> Unit,
    onImportClick: () -> Unit,
    onToggleHudMinimal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val panelBg = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f)
    val borderCol = MaterialTheme.colorScheme.outline.copy(alpha = 0.60f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Row 1: Sleek Top Bar (or single floating exit-fullscreen pill when hudMinimal = true)
        if (hudMinimal) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(panelBg)
                        .border(1.dp, borderCol, CircleShape)
                        .testTag("toggle_hud_button")
                        .clickable(onClick = onToggleHudMinimal),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.FullscreenExit,
                        contentDescription = stringResource(R.string.action_toggle_hud),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(panelBg)
                    .border(0.75.dp, borderCol, RoundedCornerShape(16.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.ViewInAr,
                        contentDescription = stringResource(R.string.cd_app_logo),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = sceneTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = formatBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Text(
                            text = "GLB • OBJ • STL • PLY",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Button(
                    onClick = onImportClick,
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .testTag("import_model_button"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.FolderOpen,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.action_import_3d),
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .testTag("toggle_hud_button")
                        .clickable(onClick = onToggleHudMinimal),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Fullscreen,
                        contentDescription = stringResource(R.string.action_toggle_hud),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            // Row 2: Tidy Compact Shading Pill (left) + Live 3D Axis Gizmo (right) — ZERO overlap!
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(panelBg)
                        .border(0.75.dp, borderCol, RoundedCornerShape(14.dp))
                        .padding(4.dp)
                        .animateContentSize(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CompactShadingPill(
                        label = stringResource(R.string.shading_wireframe),
                        icon = Icons.Filled.Grid4x4,
                        selected = shadingMode == ShadingMode.WIREFRAME,
                        tag = "shading_wireframe",
                        onClick = { onShadingModeSelected(ShadingMode.WIREFRAME) }
                    )
                    CompactShadingPill(
                        label = stringResource(R.string.shading_solid),
                        icon = Icons.Filled.Circle,
                        selected = shadingMode == ShadingMode.SOLID,
                        tag = "shading_solid",
                        onClick = { onShadingModeSelected(ShadingMode.SOLID) }
                    )
                    CompactShadingPill(
                        label = stringResource(R.string.shading_matcap),
                        icon = Icons.Filled.Contrast,
                        selected = shadingMode == ShadingMode.MATCAP,
                        tag = "shading_matcap",
                        onClick = { onShadingModeSelected(ShadingMode.MATCAP) }
                    )
                    CompactShadingPill(
                        label = stringResource(R.string.shading_material),
                        icon = Icons.Filled.Brightness5,
                        selected = shadingMode == ShadingMode.MATERIAL,
                        tag = "shading_material",
                        onClick = { onShadingModeSelected(ShadingMode.MATERIAL) }
                    )
                    CompactShadingPill(
                        label = stringResource(R.string.shading_xray),
                        icon = Icons.Filled.Layers,
                        selected = shadingMode == ShadingMode.XRAY,
                        tag = "shading_xray",
                        onClick = { onShadingModeSelected(ShadingMode.XRAY) }
                    )
                }

                AxisGizmoWidget(
                    yawDeg = cameraYawDeg,
                    pitchDeg = cameraPitchDeg,
                    onSelectPreset = onSelectCameraPreset
                )
            }
        }
    }
}

@Composable
private fun CompactShadingPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface.copy(alpha = 0f)
    val content = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .testTag(tag)
            .clickable(onClick = onClick)
            .padding(horizontal = if (selected) 10.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = content,
            modifier = Modifier.size(16.dp)
        )
        AnimatedVisibility(visible = selected) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = content
            )
        }
    }
}
