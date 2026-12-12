package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R

@Composable
fun LeftToolRail(
    panToolActive: Boolean,
    showWireframeOverlay: Boolean,
    smoothShading: Boolean,
    autoRotate: Boolean,
    onTogglePanTool: () -> Unit,
    onAddMeshClick: () -> Unit,
    onToggleWireframeOverlay: () -> Unit,
    onToggleSmoothShading: () -> Unit,
    onToggleAutoRotate: () -> Unit,
    onFocusCamera: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f)
    val border = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(16.dp))
            .padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ToolRailButton(
            icon = Icons.Filled.AddBox,
            contentDescription = stringResource(R.string.action_add_mesh),
            active = false,
            accent = true,
            tag = "tool_add_mesh",
            onClick = onAddMeshClick
        )
        ToolRailButton(
            icon = if (panToolActive) Icons.Filled.PanTool else Icons.Filled.OpenWith,
            contentDescription = if (panToolActive) {
                stringResource(R.string.action_pan_mode)
            } else {
                stringResource(R.string.action_orbit_mode)
            },
            active = panToolActive,
            tag = "tool_pan_toggle",
            onClick = onTogglePanTool
        )
        ToolRailButton(
            icon = if (showWireframeOverlay) Icons.Filled.GridOn else Icons.Outlined.GridOn,
            contentDescription = stringResource(R.string.action_toggle_wireframe_overlay),
            active = showWireframeOverlay,
            tag = "tool_wireframe_overlay",
            onClick = onToggleWireframeOverlay
        )
        ToolRailButton(
            icon = Icons.Filled.AutoAwesome,
            contentDescription = if (smoothShading) {
                stringResource(R.string.action_smooth_shading)
            } else {
                stringResource(R.string.action_flat_shading)
            },
            active = smoothShading,
            tag = "tool_smooth_toggle",
            onClick = onToggleSmoothShading
        )
        ToolRailButton(
            icon = Icons.Filled.Autorenew,
            contentDescription = stringResource(R.string.action_turntable),
            active = autoRotate,
            tag = "tool_turntable",
            onClick = onToggleAutoRotate
        )
        ToolRailButton(
            icon = Icons.Filled.CenterFocusStrong,
            contentDescription = stringResource(R.string.action_frame_selected),
            active = false,
            tag = "tool_focus_camera",
            onClick = onFocusCamera
        )
    }
}

@Composable
private fun ToolRailButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    accent: Boolean = false,
    tag: String,
    onClick: () -> Unit
) {
    val bg = when {
        active -> MaterialTheme.colorScheme.primary
        accent -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surface.copy(alpha = 0f)
    }
    val tint = when {
        active -> MaterialTheme.colorScheme.onPrimary
        accent -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .testTag(tag)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(21.dp)
        )
    }
}
