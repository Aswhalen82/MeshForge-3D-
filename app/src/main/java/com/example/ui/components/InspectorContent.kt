package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model3d.ExplodeMode
import com.example.model3d.MatCapPreset
import com.example.model3d.MeshMaterial
import com.example.model3d.MeshTransform
import com.example.model3d.PrimitiveType
import com.example.model3d.SceneObject
import com.example.model3d.ShowcasePreset
import com.example.model3d.SliceAxis
import com.example.model3d.ViewportTheme
import com.example.ui.theme.AxisXColor
import com.example.ui.theme.AxisYColor
import com.example.ui.theme.AxisZColor
import com.example.viewmodel.InspectorTab
import com.example.viewmodel.StudioUiState
import com.example.viewmodel.StudioViewModel

private val MaterialSwatches = listOf(
    Color(0xFFD6DCE6),
    Color(0xFFF5792A),
    Color(0xFFEF5350),
    Color(0xFF42A5F5),
    Color(0xFF26C6DA),
    Color(0xFF66BB6A),
    Color(0xFFFFCA28),
    Color(0xFFAB47BC),
    Color(0xFF3E4451)
)

@Composable
fun InspectorTabContent(
    tab: InspectorTab,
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
    onSelectObject: (String) -> Unit,
    onToggleVisibility: (String) -> Unit,
    onDuplicateSelected: () -> Unit,
    onDeleteObject: (String) -> Unit,
    onClearScene: () -> Unit,
    onExportObj: () -> Unit,
    onUpdateTransform: (MeshTransform) -> Unit,
    onResetTransform: () -> Unit,
    onUpdateMaterial: ((MeshMaterial) -> MeshMaterial) -> Unit,
    onSelectMatCap: (MatCapPreset) -> Unit,
    onLightAzimuthChange: (Float) -> Unit,
    onLightElevationChange: (Float) -> Unit,
    onToggleGrid: () -> Unit,
    onToggleWireframeOverlay: () -> Unit,
    onToggleSmoothShading: () -> Unit,
    onSelectViewportTheme: (ViewportTheme) -> Unit,
    onLoadShowcase: (ShowcasePreset) -> Unit,
    onAddPrimitive: (PrimitiveType) -> Unit,
    onImportClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (tab) {
        InspectorTab.DISASSEMBLE -> DisassemblePanel(
            state = state,
            onExplodeAmountChange = onExplodeAmountChange,
            onExplodeModeSelected = onExplodeModeSelected,
            onSliceAxisSelected = onSliceAxisSelected,
            onSliceNormalizedChange = onSliceNormalizedChange,
            onToggleSliceFlip = onToggleSliceFlip,
            onIsolateSelected = onIsolateSelected,
            onToggleGhostOthers = onToggleGhostOthers,
            onPeelSelected = onPeelSelected,
            onSplitSelectedMesh = onSplitSelectedMesh,
            onReassembleAll = onReassembleAll,
            modifier = modifier
        )

        InspectorTab.OUTLINER -> OutlinerPanel(
            objects = state.objects,
            selectedId = state.selectedObject?.id,
            onSelectObject = onSelectObject,
            onToggleVisibility = onToggleVisibility,
            onDuplicateSelected = onDuplicateSelected,
            onDeleteObject = onDeleteObject,
            onExportObj = onExportObj,
            onClearScene = onClearScene,
            modifier = modifier
        )

        InspectorTab.TRANSFORM -> TransformPanel(
            selected = state.selectedObject,
            onUpdateTransform = onUpdateTransform,
            onResetTransform = onResetTransform,
            modifier = modifier
        )

        InspectorTab.APPEARANCE -> AppearancePanel(
            state = state,
            onUpdateMaterial = onUpdateMaterial,
            onSelectMatCap = onSelectMatCap,
            onLightAzimuthChange = onLightAzimuthChange,
            onLightElevationChange = onLightElevationChange,
            onToggleGrid = onToggleGrid,
            onToggleWireframeOverlay = onToggleWireframeOverlay,
            onToggleSmoothShading = onToggleSmoothShading,
            onSelectViewportTheme = onSelectViewportTheme,
            modifier = modifier
        )

        InspectorTab.MODELS -> ModelsGalleryPanel(
            onImportClick = onImportClick,
            onLoadShowcase = onLoadShowcase,
            onAddPrimitive = onAddPrimitive,
            modifier = modifier
        )
    }
}

@Composable
private fun OutlinerPanel(
    objects: List<SceneObject>,
    selectedId: String?,
    onSelectObject: (String) -> Unit,
    onToggleVisibility: (String) -> Unit,
    onDuplicateSelected: () -> Unit,
    onDeleteObject: (String) -> Unit,
    onExportObj: () -> Unit,
    onClearScene: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onDuplicateSelected,
                enabled = selectedId != null,
                modifier = Modifier
                    .weight(1f)
                    .testTag("outliner_duplicate_button"),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(5.dp))
                Text(stringResource(R.string.action_duplicate_object), style = MaterialTheme.typography.bodySmall, maxLines = 1)
            }
            OutlinedButton(
                onClick = onExportObj,
                enabled = objects.isNotEmpty(),
                modifier = Modifier
                    .weight(1f)
                    .testTag("outliner_export_obj_button"),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(5.dp))
                Text(stringResource(R.string.action_export_obj), style = MaterialTheme.typography.bodySmall, maxLines = 1)
            }
            IconButton(
                onClick = onClearScene,
                enabled = objects.isNotEmpty(),
                modifier = Modifier.testTag("outliner_clear_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteSweep,
                    contentDescription = stringResource(R.string.action_clear_scene),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }

        if (objects.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.empty_scene_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(bottom = 8.dp)
            ) {
                items(objects, key = { it.id }) { obj ->
                    val isSelected = obj.id == selectedId
                    val rowBg = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.60f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(rowBg)
                            .border(
                                width = if (isSelected) 1.dp else 0.5.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .testTag("outliner_item_${obj.name}")
                            .clickable { onSelectObject(obj.id) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(
                                    Color(
                                        red = obj.material.baseColorR.coerceIn(0f, 1f),
                                        green = obj.material.baseColorG.coerceIn(0f, 1f),
                                        blue = obj.material.baseColorB.coerceIn(0f, 1f)
                                    )
                                )
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = obj.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (obj.visible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${StudioViewModel.formatCompactCount(obj.geometry.triangleCount)} tris • ${obj.material.name}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { onToggleVisibility(obj.id) }) {
                            Icon(
                                imageVector = if (obj.visible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                contentDescription = stringResource(R.string.action_toggle_visibility),
                                tint = if (obj.visible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = { onDeleteObject(obj.id) }) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = stringResource(R.string.action_delete_object),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TransformPanel(
    selected: SceneObject?,
    onUpdateTransform: (MeshTransform) -> Unit,
    onResetTransform: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (selected == null) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.empty_scene_title),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val t = selected.transform
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = selected.name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            OutlinedButton(
                onClick = onResetTransform,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("reset_transform_button")
            ) {
                Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.action_reset_transform), style = MaterialTheme.typography.bodySmall)
            }
        }

        StudioGroupCard {
            SectionHeader(stringResource(R.string.label_location))
            AxisSlider("X", AxisXColor, t.posX, -4f..4f, "m") { onUpdateTransform(t.copy(posX = it)) }
            AxisSlider("Y", AxisYColor, t.posY, -4f..4f, "m") { onUpdateTransform(t.copy(posY = it)) }
            AxisSlider("Z", AxisZColor, t.posZ, -4f..4f, "m") { onUpdateTransform(t.copy(posZ = it)) }
        }

        StudioGroupCard {
            SectionHeader(stringResource(R.string.label_rotation))
            AxisSlider("X", AxisXColor, t.rotX, -180f..180f, "°") { onUpdateTransform(t.copy(rotX = it)) }
            AxisSlider("Y", AxisYColor, t.rotY, -180f..180f, "°") { onUpdateTransform(t.copy(rotY = it)) }
            AxisSlider("Z", AxisZColor, t.rotZ, -180f..180f, "°") { onUpdateTransform(t.copy(rotZ = it)) }
        }

        StudioGroupCard {
            SectionHeader(stringResource(R.string.label_scale))
            val uniformScale = ((t.scaleX + t.scaleY + t.scaleZ) / 3f).coerceIn(0.2f, 3f)
            AxisSlider("S", MaterialTheme.colorScheme.primary, uniformScale, 0.2f..3f, "x") { s ->
                onUpdateTransform(t.copy(scaleX = s, scaleY = s, scaleZ = s))
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun AppearancePanel(
    state: StudioUiState,
    onUpdateMaterial: ((MeshMaterial) -> MeshMaterial) -> Unit,
    onSelectMatCap: (MatCapPreset) -> Unit,
    onLightAzimuthChange: (Float) -> Unit,
    onLightElevationChange: (Float) -> Unit,
    onToggleGrid: () -> Unit,
    onToggleWireframeOverlay: () -> Unit,
    onToggleSmoothShading: () -> Unit,
    onSelectViewportTheme: (ViewportTheme) -> Unit,
    modifier: Modifier = Modifier
) {
    val selected = state.selectedObject
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (selected != null) {
            val mat = selected.material
            StudioGroupCard {
                SectionHeader("${stringResource(R.string.label_base_color)} • ${selected.name}")
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MaterialSwatches.forEach { swatch ->
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                .clickable {
                                    onUpdateMaterial {
                                        it.copy(
                                            baseColorR = swatch.red,
                                            baseColorG = swatch.green,
                                            baseColorB = swatch.blue
                                        )
                                    }
                                }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                StudioSliderRow(
                    label = stringResource(R.string.label_metallic),
                    value = mat.metallic,
                    range = 0f..1f,
                    valueLabel = "${(mat.metallic * 100).toInt()}%"
                ) { v -> onUpdateMaterial { it.copy(metallic = v) } }
                StudioSliderRow(
                    label = stringResource(R.string.label_roughness),
                    value = mat.roughness,
                    range = 0.08f..1f,
                    valueLabel = "${(mat.roughness * 100).toInt()}%"
                ) { v -> onUpdateMaterial { it.copy(roughness = v) } }
            }
        }

        StudioGroupCard {
            SectionHeader(stringResource(R.string.label_matcap_preset))
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MatCapPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = state.matCapPreset == preset,
                        onClick = { onSelectMatCap(preset) },
                        label = { Text(preset.label, style = MaterialTheme.typography.bodySmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
            }
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )
            SectionHeader(stringResource(R.string.label_background))
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ViewportTheme.entries.forEach { theme ->
                    FilterChip(
                        selected = state.viewportTheme == theme,
                        onClick = { onSelectViewportTheme(theme) },
                        label = { Text(theme.label, style = MaterialTheme.typography.bodySmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
            }
        }

        StudioGroupCard {
            SectionHeader(stringResource(R.string.label_lighting))
            StudioSliderRow(
                label = stringResource(R.string.label_light_angle),
                value = state.lightAzimuthDeg,
                range = -180f..180f,
                valueLabel = "${state.lightAzimuthDeg.toInt()}°",
                onValueChange = onLightAzimuthChange
            )
            StudioSliderRow(
                label = stringResource(R.string.label_light_height),
                value = state.lightElevationDeg,
                range = 5f..88f,
                valueLabel = "${state.lightElevationDeg.toInt()}°",
                onValueChange = onLightElevationChange
            )
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 6.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )
            ToggleRow(stringResource(R.string.action_toggle_grid), state.showGrid, onToggleGrid)
            ToggleRow(stringResource(R.string.action_toggle_wireframe_overlay), state.showWireframeOverlay, onToggleWireframeOverlay)
            ToggleRow(stringResource(R.string.action_smooth_shading), state.smoothShading, onToggleSmoothShading)
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun ModelsGalleryPanel(
    onImportClick: () -> Unit,
    onLoadShowcase: (ShowcasePreset) -> Unit,
    onAddPrimitive: (PrimitiveType) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Button(
            onClick = onImportClick,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("gallery_import_button"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Buka File .GLB / .glTF / .OBJ / .STL / .PLY", style = MaterialTheme.typography.labelLarge)
        }

        SectionHeader("Model Studio Siap Bongkar")
        ShowcasePreset.entries.forEach { preset ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                    .testTag("preset_${preset.name.lowercase()}")
                    .clickable { onLoadShowcase(preset) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.ViewInAr,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(preset.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    Text(preset.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        SectionHeader("Tambah Primitif (Shift + A)")
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PrimitiveType.entries.forEach { prim ->
                FilterChip(
                    selected = false,
                    onClick = { onAddPrimitive(prim) },
                    label = { Text(prim.label, style = MaterialTheme.typography.bodySmall) }
                )
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun AxisSlider(
    axisLabel: String,
    axisColor: Color,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    suffix: String,
    onValueChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(axisColor.copy(alpha = 0.22f))
                .border(1.dp, axisColor.copy(alpha = 0.8f), RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = axisLabel,
                style = MaterialTheme.typography.labelMedium,
                color = axisColor
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(
                thumbColor = axisColor,
                activeTrackColor = axisColor
            )
        )
        Text(
            text = String.format("%.2f%s", value, suffix),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(52.dp)
        )
    }
}

@Composable
private fun StudioSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onValueChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(90.dp)
        )
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = valueLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(42.dp)
        )
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Switch(checked = checked, onCheckedChange = { onToggle() })
    }
}
