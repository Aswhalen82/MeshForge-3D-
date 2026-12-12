package com.example.viewmodel

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.model3d.MatCapPreset
import com.example.model3d.MeshMaterial
import com.example.model3d.MeshTransform
import com.example.model3d.ModelLoader
import com.example.model3d.ObjExporter
import com.example.model3d.PrimitiveType
import com.example.model3d.ProceduralMeshFactory
import com.example.model3d.SceneObject
import com.example.model3d.ShadingMode
import com.example.model3d.ShowcasePreset
import com.example.model3d.ViewportTheme
import com.example.renderer.CameraPreset
import com.example.renderer.OrbitCamera
import com.example.renderer.ViewportRenderState
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

enum class InspectorTab {
    OUTLINER,
    TRANSFORM,
    MATERIAL,
    VIEWPORT,
    MODELS
}

data class StudioUiState(
    val sceneTitle: String = "Studio Rocket",
    val formatBadge: String = "STUDIO",
    val objects: List<SceneObject> = emptyList(),
    val selectedObjectId: String? = null,
    val shadingMode: ShadingMode = ShadingMode.MATERIAL,
    val matCapPreset: MatCapPreset = MatCapPreset.STUDIO_CLAY,
    val viewportTheme: ViewportTheme = ViewportTheme.BLENDER_DARK,
    val smoothShading: Boolean = true,
    val showGrid: Boolean = true,
    val showWireframeOverlay: Boolean = false,
    val lightAzimuthDeg: Float = 42f,
    val lightElevationDeg: Float = 52f,
    val autoRotate: Boolean = false,
    val panToolActive: Boolean = false,
    val activeInspectorTab: InspectorTab? = null,
    val showAddMeshSheet: Boolean = false,
    val isLoading: Boolean = false,
    val statusMessage: String? = null,
    val cameraYawDeg: Float = 38f,
    val cameraPitchDeg: Float = 26f
) {
    val selectedObject: SceneObject?
        get() = objects.firstOrNull { it.id == selectedObjectId } ?: objects.firstOrNull()

    val totalVertices: Int
        get() = objects.sumOf { if (it.visible) it.geometry.uniqueVertexCount else 0 }

    val totalTriangles: Int
        get() = objects.sumOf { if (it.visible) it.geometry.triangleCount else 0 }

    fun toRenderState(): ViewportRenderState = ViewportRenderState(
        objects = objects,
        selectedObjectId = selectedObjectId,
        shadingMode = shadingMode,
        matCapPreset = matCapPreset,
        viewportTheme = viewportTheme,
        smoothShading = smoothShading,
        showGrid = showGrid,
        showWireframeOverlay = showWireframeOverlay,
        lightAzimuthDeg = lightAzimuthDeg,
        lightElevationDeg = lightElevationDeg,
        autoRotate = autoRotate
    )
}

class StudioViewModel : ViewModel() {

    val camera = OrbitCamera()

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    init {
        loadShowcase(ShowcasePreset.LOW_POLY_ROCKET, announce = false)
    }

    fun onCameraOrientationChanged(yawDeg: Float, pitchDeg: Float) {
        _uiState.update { it.copy(cameraYawDeg = yawDeg, cameraPitchDeg = pitchDeg) }
    }

    fun setShadingMode(mode: ShadingMode) {
        _uiState.update { it.copy(shadingMode = mode) }
    }

    fun setMatCapPreset(preset: MatCapPreset) {
        _uiState.update { it.copy(matCapPreset = preset, shadingMode = ShadingMode.MATCAP) }
    }

    fun setViewportTheme(theme: ViewportTheme) {
        _uiState.update { it.copy(viewportTheme = theme) }
    }

    fun toggleSmoothShading() {
        _uiState.update { it.copy(smoothShading = !it.smoothShading) }
    }

    fun toggleGrid() {
        _uiState.update { it.copy(showGrid = !it.showGrid) }
    }

    fun toggleWireframeOverlay() {
        _uiState.update { it.copy(showWireframeOverlay = !it.showWireframeOverlay) }
    }

    fun toggleAutoRotate() {
        _uiState.update { it.copy(autoRotate = !it.autoRotate) }
    }

    fun togglePanTool() {
        _uiState.update { it.copy(panToolActive = !it.panToolActive) }
    }

    fun setLightAzimuth(deg: Float) {
        _uiState.update { it.copy(lightAzimuthDeg = deg) }
    }

    fun setLightElevation(deg: Float) {
        _uiState.update { it.copy(lightElevationDeg = deg) }
    }

    fun selectInspectorTab(tab: InspectorTab?) {
        _uiState.update { current ->
            val next = if (current.activeInspectorTab == tab) null else tab
            current.copy(activeInspectorTab = next)
        }
    }

    fun closeInspector() {
        _uiState.update { it.copy(activeInspectorTab = null) }
    }

    fun setAddMeshSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showAddMeshSheet = visible) }
    }

    fun consumeStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun selectObject(id: String) {
        _uiState.update { it.copy(selectedObjectId = id) }
    }

    fun toggleObjectVisibility(id: String) {
        _uiState.update { state ->
            state.copy(
                objects = state.objects.map { obj ->
                    if (obj.id == id) obj.copy(visible = !obj.visible) else obj
                }
            )
        }
    }

    fun addPrimitive(type: PrimitiveType) {
        val existingCount = _uiState.value.objects.size
        val offset = if (existingCount == 0) 0f else ((existingCount % 4) * 0.65f - 0.65f)
        val created = ProceduralMeshFactory.createPrimitive(type, offset)
        val uniqueName = if (_uiState.value.objects.any { it.name == created.name }) {
            "${created.name}.${String.format("%03d", existingCount)}"
        } else created.name
        val obj = created.copy(name = uniqueName)
        _uiState.update { state ->
            state.copy(
                objects = state.objects + obj,
                selectedObjectId = obj.id,
                showAddMeshSheet = false,
                statusMessage = "Ditambahkan: $uniqueName"
            )
        }
    }

    fun duplicateSelected() {
        val selected = _uiState.value.selectedObject ?: return
        val copy = selected.copy(
            id = UUID.randomUUID().toString(),
            name = "${selected.name}_Copy",
            transform = selected.transform.copy(posX = selected.transform.posX + 0.65f)
        )
        _uiState.update { state ->
            state.copy(
                objects = state.objects + copy,
                selectedObjectId = copy.id,
                statusMessage = "Duplikat: ${copy.name}"
            )
        }
    }

    fun deleteObject(id: String) {
        _uiState.update { state ->
            val remaining = state.objects.filterNot { it.id == id }
            val nextSelected = if (state.selectedObjectId == id) remaining.firstOrNull()?.id else state.selectedObjectId
            state.copy(objects = remaining, selectedObjectId = nextSelected)
        }
    }

    fun clearScene() {
        _uiState.update { state ->
            state.copy(
                sceneTitle = "Scene Kosong",
                formatBadge = "STUDIO",
                objects = emptyList(),
                selectedObjectId = null,
                statusMessage = "Scene dibersihkan"
            )
        }
    }

    fun updateSelectedTransform(transform: MeshTransform) {
        val targetId = _uiState.value.selectedObject?.id ?: return
        _uiState.update { state ->
            state.copy(
                objects = state.objects.map { obj ->
                    if (obj.id == targetId) obj.copy(transform = transform) else obj
                }
            )
        }
    }

    fun resetSelectedTransform() {
        updateSelectedTransform(MeshTransform())
    }

    fun updateSelectedMaterial(transformFn: (MeshMaterial) -> MeshMaterial) {
        val targetId = _uiState.value.selectedObject?.id ?: return
        _uiState.update { state ->
            state.copy(
                objects = state.objects.map { obj ->
                    if (obj.id == targetId) obj.copy(material = transformFn(obj.material)) else obj
                }
            )
        }
    }

    fun loadShowcase(preset: ShowcasePreset, announce: Boolean = true) {
        val loaded = ProceduralMeshFactory.createShowcase(preset)
        _uiState.update { state ->
            state.copy(
                sceneTitle = loaded.title,
                formatBadge = loaded.formatBadge,
                objects = loaded.objects,
                selectedObjectId = loaded.objects.firstOrNull()?.id,
                statusMessage = if (announce) "Model dimuat: ${loaded.title}" else null
            )
        }
        frameScene(loaded.objects)
    }

    fun applyCameraPreset(preset: CameraPreset) {
        camera.applyPreset(preset)
    }

    fun focusSelectedOrScene() {
        val state = _uiState.value
        val targetList = state.selectedObject?.let { listOf(it) } ?: state.objects
        if (targetList.isEmpty()) {
            camera.reset()
        } else {
            frameScene(targetList)
        }
    }

    fun resetCamera() {
        camera.reset()
        frameScene(_uiState.value.objects)
    }

    fun importModelFromUri(contentResolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, statusMessage = null) }
            try {
                val fileName = resolveFileName(contentResolver, uri) ?: "model.glb"
                val loaded = withContext(Dispatchers.IO) {
                    val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalArgumentException("Tidak bisa membaca file dari penyimpanan.")
                    ModelLoader.load(bytes, fileName)
                }
                val totalTris = loaded.objects.sumOf { it.geometry.triangleCount }
                _uiState.update { state ->
                    state.copy(
                        sceneTitle = loaded.title,
                        formatBadge = loaded.formatBadge,
                        objects = loaded.objects,
                        selectedObjectId = loaded.objects.firstOrNull()?.id,
                        shadingMode = ShadingMode.MATERIAL,
                        isLoading = false,
                        statusMessage = "Terbuka: ${loaded.title} (${formatCompactCount(totalTris)} tris)"
                    )
                }
                frameScene(loaded.objects)
            } catch (t: Throwable) {
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        statusMessage = "Gagal membuka file: ${t.message ?: "Format tidak didukung"}"
                    )
                }
            }
        }
    }

    fun exportSceneToObj(contentResolver: ContentResolver, uri: Uri) {
        val objs = _uiState.value.objects
        if (objs.isEmpty()) {
            _uiState.update { it.copy(statusMessage = "Tidak ada objek untuk diekspor.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                withContext(Dispatchers.IO) {
                    val content = ObjExporter.exportScene(objs)
                    contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(content.toByteArray(Charsets.UTF_8))
                    } ?: throw IllegalStateException("Gagal membuka tujuan ekspor.")
                }
                _uiState.update {
                    it.copy(isLoading = false, statusMessage = "Scene berhasil diekspor ke file .OBJ")
                }
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(isLoading = false, statusMessage = "Gagal ekspor: ${t.message}")
                }
            }
        }
    }

    private fun frameScene(objects: List<SceneObject>) {
        if (objects.isEmpty()) {
            camera.reset()
            return
        }
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var minZ = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var maxZ = Float.NEGATIVE_INFINITY

        for (obj in objects) {
            if (!obj.visible) continue
            val g = obj.geometry
            val t = obj.transform
            val sx = kotlin.math.abs(t.scaleX).coerceAtLeast(0.1f)
            val sy = kotlin.math.abs(t.scaleY).coerceAtLeast(0.1f)
            val sz = kotlin.math.abs(t.scaleZ).coerceAtLeast(0.1f)
            minX = min(minX, g.minBounds[0] * sx + t.posX)
            minY = min(minY, g.minBounds[1] * sy + t.posY)
            minZ = min(minZ, g.minBounds[2] * sz + t.posZ)
            maxX = max(maxX, g.maxBounds[0] * sx + t.posX)
            maxY = max(maxY, g.maxBounds[1] * sy + t.posY)
            maxZ = max(maxZ, g.maxBounds[2] * sz + t.posZ)
        }
        if (!minX.isFinite()) {
            camera.reset()
            return
        }
        val cx = (minX + maxX) * 0.5f
        val cy = (minY + maxY) * 0.5f
        val cz = (minZ + maxZ) * 0.5f
        val dx = maxX - minX
        val dy = maxY - minY
        val dz = maxZ - minZ
        val radius = (sqrt(dx * dx + dy * dy + dz * dz) * 0.5f).coerceAtLeast(0.8f)
        camera.focusOn(cx, cy, cz, radius)
    }

    private fun resolveFileName(resolver: ContentResolver, uri: Uri): String? {
        try {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val name = cursor.getString(0)
                    if (!name.isNullOrBlank()) return name
                }
            }
        } catch (_: Throwable) {
            // Fall back to URI path segment
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }

    companion object {
        fun formatCompactCount(count: Int): String = when {
            count >= 1_000_000 -> String.format("%.1fM", count / 1_000_000f)
            count >= 1_000 -> String.format("%.1fK", count / 1_000f)
            else -> count.toString()
        }
    }
}
