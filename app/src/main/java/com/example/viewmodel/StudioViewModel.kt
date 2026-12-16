package com.example.viewmodel

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.model3d.ExplodeMode
import com.example.model3d.MatCapPreset
import com.example.model3d.MeshMaterial
import com.example.model3d.MeshSplitter
import com.example.model3d.MeshTransform
import com.example.model3d.ModelLoader
import com.example.model3d.ObjExporter
import com.example.model3d.PrimitiveType
import com.example.model3d.ProceduralMeshFactory
import com.example.model3d.SceneObject
import com.example.model3d.ShadingMode
import com.example.model3d.ShowcasePreset
import com.example.model3d.SliceAxis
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
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

enum class InspectorTab {
    DISASSEMBLE,
    OUTLINER,
    TRANSFORM,
    APPEARANCE,
    MODELS
}

data class StudioUiState(
    val sceneTitle: String = "Turbo Engine",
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
    // Disassembly ("Bongkar 3D") state
    val explodeAmount: Float = 0f,
    val explodeMode: ExplodeMode = ExplodeMode.RADIAL,
    val sliceAxis: SliceAxis = SliceAxis.NONE,
    val sliceNormalized: Float = 0.55f,
    val sliceFlip: Boolean = false,
    val ghostOthers: Boolean = false,
    val showQuickExplodeBar: Boolean = false,
    val hudMinimal: Boolean = false,
    val activeInspectorTab: InspectorTab? = null,
    val showAddMeshSheet: Boolean = false,
    val isLoading: Boolean = false,
    val statusMessage: String? = null,
    val cameraYawDeg: Float = 38f,
    val cameraPitchDeg: Float = 26f
) {
    val selectedObject: SceneObject?
        get() = objects.firstOrNull { it.id == selectedObjectId } ?: objects.firstOrNull()

    val hiddenCount: Int
        get() = objects.count { !it.visible }

    val totalVertices: Int
        get() = objects.sumOf { if (it.visible) it.geometry.uniqueVertexCount else 0 }

    val totalTriangles: Int
        get() = objects.sumOf { if (it.visible) it.geometry.triangleCount else 0 }

    val isDisassemblyActive: Boolean
        get() = explodeAmount > 0.01f || sliceAxis != SliceAxis.NONE || ghostOthers || hiddenCount > 0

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
        autoRotate = autoRotate,
        explodeAmount = explodeAmount,
        explodeMode = explodeMode,
        sliceAxis = sliceAxis,
        sliceNormalized = sliceNormalized,
        sliceFlip = sliceFlip,
        ghostOthers = ghostOthers
    )
}

class StudioViewModel : ViewModel() {

    val camera = OrbitCamera()

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    init {
        loadShowcase(ShowcasePreset.TURBO_ENGINE, announce = false)
    }

    fun onCameraOrientationChanged(yawDeg: Float, pitchDeg: Float) {
        _uiState.update { it.copy(cameraYawDeg = yawDeg, cameraPitchDeg = pitchDeg) }
    }

    fun onViewportObjectTapped(id: String?) {
        if (id == null) return
        val hitObj = _uiState.value.objects.firstOrNull { it.id == id } ?: return
        _uiState.update {
            it.copy(
                selectedObjectId = hitObj.id,
                statusMessage = "Dipilih: ${hitObj.name}"
            )
        }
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

    fun toggleHudMinimal() {
        _uiState.update {
            it.copy(
                hudMinimal = !it.hudMinimal,
                activeInspectorTab = if (!it.hudMinimal) null else it.activeInspectorTab
            )
        }
    }

    fun toggleQuickExplodeBar() {
        _uiState.update { it.copy(showQuickExplodeBar = !it.showQuickExplodeBar) }
    }

    fun setLightAzimuth(deg: Float) {
        _uiState.update { it.copy(lightAzimuthDeg = deg) }
    }

    fun setLightElevation(deg: Float) {
        _uiState.update { it.copy(lightElevationDeg = deg) }
    }

    // --- Disassembly ("Bongkar 3D") Controls ---

    fun setExplodeAmount(amount: Float) {
        _uiState.update { it.copy(explodeAmount = amount.coerceIn(0f, 1f)) }
    }

    fun setExplodeMode(mode: ExplodeMode) {
        _uiState.update { state ->
            val nextAmount = if (state.explodeAmount < 0.05f && state.objects.size > 1) 0.45f else state.explodeAmount
            state.copy(explodeMode = mode, explodeAmount = nextAmount)
        }
    }

    fun setSliceAxis(axis: SliceAxis) {
        _uiState.update { it.copy(sliceAxis = axis) }
    }

    fun setSliceNormalized(value: Float) {
        _uiState.update { it.copy(sliceNormalized = value.coerceIn(0f, 1f)) }
    }

    fun toggleSliceFlip() {
        _uiState.update { it.copy(sliceFlip = !it.sliceFlip) }
    }

    fun toggleGhostOthers() {
        _uiState.update { state ->
            if (state.objects.size <= 1) {
                state.copy(statusMessage = "Mode Ghost butuh minimal 2 bagian. Pakai 'Pisah Mesh' dulu!")
            } else {
                state.copy(ghostOthers = !state.ghostOthers)
            }
        }
    }

    fun isolateSelected() {
        val state = _uiState.value
        val target = state.selectedObject ?: return
        if (state.objects.size <= 1) {
            _uiState.update { it.copy(statusMessage = "Model hanya memiliki 1 bagian. Coba 'Pisah Mesh'.") }
            return
        }
        val alreadyIsolated = state.objects.count { it.visible } == 1 && target.visible
        if (alreadyIsolated) {
            _uiState.update { s ->
                s.copy(
                    objects = s.objects.map { it.copy(visible = true) },
                    statusMessage = "Semua bagian ditampilkan kembali"
                )
            }
        } else {
            _uiState.update { s ->
                s.copy(
                    objects = s.objects.map { it.copy(visible = it.id == target.id) },
                    ghostOthers = false,
                    statusMessage = "Isolasi: ${target.name}"
                )
            }
        }
    }

    fun peelSelectedPart() {
        val state = _uiState.value
        val target = state.selectedObject ?: return
        val visibleOthers = state.objects.filter { it.visible && it.id != target.id }
        if (visibleOthers.isEmpty()) {
            _uiState.update { it.copy(statusMessage = "Ini bagian terakhir yang terlihat.") }
            return
        }
        _uiState.update { s ->
            s.copy(
                objects = s.objects.map { if (it.id == target.id) it.copy(visible = false) else it },
                selectedObjectId = visibleOthers.first().id,
                statusMessage = "Dikupas: ${target.name}"
            )
        }
    }

    fun reassembleAll() {
        _uiState.update { state ->
            state.copy(
                objects = state.objects.map { it.copy(visible = true) },
                explodeAmount = 0f,
                sliceAxis = SliceAxis.NONE,
                sliceFlip = false,
                ghostOthers = false,
                showQuickExplodeBar = false,
                statusMessage = "Model dipasang kembali utuh"
            )
        }
        frameScene(_uiState.value.objects)
    }

    fun splitSelectedMesh() {
        val state = _uiState.value
        val target = state.selectedObject ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val result = withContext(Dispatchers.Default) {
                val loose = MeshSplitter.splitLooseParts(target)
                if (loose.size > 1) {
                    loose to "Berhasil dipisah jadi ${loose.size} komponen lepas!"
                } else {
                    val chunks = MeshSplitter.splitSpatialChunks(target)
                    if (chunks.size > 1) {
                        chunks to "Mesh utuh dibelah jadi ${chunks.size} bagian siap bongkar!"
                    } else {
                        listOf(target) to "Mesh terlalu kecil untuk dipisah."
                    }
                }
            }
            val (parts, message) = result
            _uiState.update { current ->
                if (parts.size <= 1) {
                    current.copy(isLoading = false, statusMessage = message)
                } else {
                    val updatedList = current.objects.flatMap { obj ->
                        if (obj.id == target.id) parts else listOf(obj)
                    }
                    current.copy(
                        objects = updatedList,
                        selectedObjectId = parts.first().id,
                        explodeAmount = max(current.explodeAmount, 0.35f),
                        isLoading = false,
                        statusMessage = message
                    )
                }
            }
        }
    }

    // --- Inspector & Scene Actions ---

    fun selectInspectorTab(tab: InspectorTab?) {
        _uiState.update { current ->
            val next = if (current.activeInspectorTab == tab) null else tab
            current.copy(activeInspectorTab = next, hudMinimal = false)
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
                explodeAmount = 0f,
                sliceAxis = SliceAxis.NONE,
                ghostOthers = false,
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
                explodeAmount = 0f,
                sliceAxis = SliceAxis.NONE,
                ghostOthers = false,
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
                        explodeAmount = 0f,
                        sliceAxis = SliceAxis.NONE,
                        ghostOthers = false,
                        isLoading = false,
                        statusMessage = "Terbuka: ${loaded.title} (${loaded.objects.size} bagian • ${formatCompactCount(totalTris)} tris)"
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
            val sx = abs(t.scaleX).coerceAtLeast(0.1f)
            val sy = abs(t.scaleY).coerceAtLeast(0.1f)
            val sz = abs(t.scaleZ).coerceAtLeast(0.1f)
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
