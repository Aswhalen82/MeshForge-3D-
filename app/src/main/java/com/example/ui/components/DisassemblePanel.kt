package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.FilterCenterFocus
import androidx.compose.material.icons.filled.LayersClear
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model3d.ExplodeMode
import com.example.model3d.SliceAxis
import com.example.ui.theme.AxisXColor
import com.example.ui.theme.AxisYColor
import com.example.ui.theme.AxisZColor
import com.example.viewmodel.StudioUiState

/**
 * Dedicated "Bongkar 3D" Disassembly Studio panel:
 * - Exploded View (Radial / Vertical / Horizontal)
 * - Real-time Cross-Section Cutaway Plane (X / Y / Z + Flip)
 * - Part Inspection (Tap-to-pick, Isolate, Ghost Shell, Peel Layer, Auto-Split Mesh, Reassemble)
 */
@Composable
fun DisassemblePanel(
    state: StudioUiState,
    onExplodeAmountChange: (Float) -> Unit,
    onExplodeModeSelected: (ExplodeMode) -> Unit,
    onSliceAxisSelected: (SliceAxis) -> Unit,
    onSliceNormalizedChange: (Float) -> Unit,
    onToggleSliceFlip: () -> Unit,
    onIsolateSelected: () -> Unit,
    onToggleGhostOthers: () -> Unit,
    onPeelSelected: () -> Unit,
    onSplitSelectedMesh: () -> Unit,
    onReassembleAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Card 1: Exploded View ("Bongkar Bagian")
        StudioGroupCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.OpenInFull,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.label_explode_view),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "${(state.explodeAmount * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (state.explodeAmount > 0.01f) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            if (state.objects.size <= 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Model ini baru 1 mesh utuh. Pisahkan dulu agar bisa dibongkar:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = onSplitSelectedMesh,
                        enabled = state.selectedObject != null,
                        modifier = Modifier.testTag("bongkar_quick_split_button"),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Filled.CallSplit, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.action_split_mesh), style = MaterialTheme.typography.bodySmall)
                    }
                }
            } else {
                Slider(
                    value = state.explodeAmount,
                    onValueChange = onExplodeAmountChange,
                    valueRange = 0f..1f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bongkar_explode_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExplodeMode.entries.forEach { mode ->
                        val active = state.explodeMode == mode
                        SegmentPillButton(
                            label = mode.label,
                            selected = active,
                            accentColor = MaterialTheme.colorScheme.primary,
                            onClick = { onExplodeModeSelected(mode) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("explode_mode_${mode.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // Card 2: Real-Time 3D Cross-Section Cutaway ("Potong Penampang")
        StudioGroupCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCut,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.label_cutaway_slice),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (state.sliceAxis != SliceAxis.NONE) {
                    Text(
                        text = "${state.sliceAxis.label} • ${(state.sliceNormalized * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SliceAxis.entries.forEach { axis ->
                    val axisColor = when (axis) {
                        SliceAxis.NONE -> MaterialTheme.colorScheme.primary
                        SliceAxis.X -> AxisXColor
                        SliceAxis.Y -> AxisYColor
                        SliceAxis.Z -> AxisZColor
                    }
                    SegmentPillButton(
                        label = axis.label,
                        selected = state.sliceAxis == axis,
                        accentColor = axisColor,
                        onClick = { onSliceAxisSelected(axis) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("slice_axis_${axis.name.lowercase()}")
                    )
                }
            }

            AnimatedVisibility(visible = state.sliceAxis != SliceAxis.NONE) {
                Column(modifier = Modifier.padding(top = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Slider(
                            value = state.sliceNormalized,
                            onValueChange = onSliceNormalizedChange,
                            valueRange = 0f..1f,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("slice_position_slider")
                        )
                        OutlinedButton(
                            onClick = onToggleSliceFlip,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("slice_flip_button")
                        ) {
                            Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Balik", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        // Card 3: Part-by-Part Inspection & Peel ("Inspeksi Bagian")
        StudioGroupCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.label_inspect_part),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = state.selectedObject?.name ?: "-",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "Ketuk langsung bagian 3D di layar untuk memilih lalu kupas atau isolasi.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp, bottom = 8.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DisassembleActionChip(
                    label = stringResource(R.string.action_isolate_part),
                    icon = Icons.Filled.FilterCenterFocus,
                    active = state.objects.size > 1 && state.objects.count { it.visible } == 1,
                    tag = "bongkar_isolate_button",
                    onClick = onIsolateSelected,
                    modifier = Modifier.weight(1f)
                )
                DisassembleActionChip(
                    label = stringResource(R.string.action_ghost_others),
                    icon = Icons.Filled.Visibility,
                    active = state.ghostOthers,
                    tag = "bongkar_ghost_button",
                    onClick = onToggleGhostOthers,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DisassembleActionChip(
                    label = stringResource(R.string.action_peel_part),
                    icon = Icons.Filled.LayersClear,
                    active = false,
                    tag = "bongkar_peel_button",
                    onClick = onPeelSelected,
                    modifier = Modifier.weight(1f)
                )
                DisassembleActionChip(
                    label = stringResource(R.string.action_split_mesh),
                    icon = Icons.Filled.CallSplit,
                    active = false,
                    tag = "bongkar_split_button",
                    onClick = onSplitSelectedMesh,
                    modifier = Modifier.weight(1f)
                )
            }

            if (state.isDisassemblyActive) {
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = onReassembleAll,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bongkar_reassemble_button"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                ) {
                    Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (state.hiddenCount > 0) {
                            "${stringResource(R.string.action_reassemble_all)} (${state.hiddenCount} tersembunyi)"
                        } else {
                            stringResource(R.string.action_reassemble_all)
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
internal fun StudioGroupCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        content()
    }
}

@Composable
private fun SegmentPillButton(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (selected) accentColor else MaterialTheme.colorScheme.surface
    val fg = if (selected) Color(0xFF14161A) else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .border(
                width = 0.75.dp,
                color = if (selected) accentColor else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(9.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
private fun DisassembleActionChip(
    label: String,
    icon: ImageVector,
    active: Boolean,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val fg = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(
                width = 0.75.dp,
                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(10.dp)
            )
            .testTag(tag)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
