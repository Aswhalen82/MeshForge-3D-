package com.example.renderer

import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import com.example.model3d.ExplodeCalculator
import com.example.model3d.ExplodeMode
import com.example.model3d.MatCapPreset
import com.example.model3d.MeshGeometry
import com.example.model3d.SceneObject
import com.example.model3d.ShadingMode
import com.example.model3d.SliceAxis
import com.example.model3d.ViewportTheme
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class ViewportRenderState(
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
    val explodeAmount: Float = 0f,
    val explodeMode: ExplodeMode = ExplodeMode.RADIAL,
    val sliceAxis: SliceAxis = SliceAxis.NONE,
    val sliceNormalized: Float = 0.55f,
    val sliceFlip: Boolean = false,
    val ghostOthers: Boolean = false
)

/**
 * Real-time OpenGL ES 2.0 Blender-style 3D Viewport Renderer with exploded view,
 * real-time X/Y/Z cutaway slicing, ghost-shell isolation, and 3D tap raycasting.
 */
class ViewportRenderer(
    val camera: OrbitCamera,
    private val onCameraUpdated: (yawDeg: Float, pitchDeg: Float) -> Unit
) : GLSurfaceView.Renderer {

    @Volatile
    var renderState: ViewportRenderState = ViewportRenderState()

    private var meshProgram = 0
    private var lineProgram = 0

    // Mesh program handles
    private var uMeshMvp = 0
    private var uMeshModel = 0
    private var uMeshView = 0
    private var uBaseColor = 0
    private var uEmissive = 0
    private var uMetallic = 0
    private var uRoughness = 0
    private var uLightDir = 0
    private var uCameraPos = 0
    private var uShadingMode = 0
    private var uMatCapPreset = 0
    private var uUseTexture = 0
    private var uTexture = 0
    private var uUseVertexColor = 0
    private var uIsSelected = 0
    private var uForceGhost = 0
    private var uMeshSliceAxis = 0
    private var uMeshSliceValue = 0
    private var uMeshSliceFlip = 0

    private var aMeshPos = 0
    private var aMeshNorm = 0
    private var aMeshUv = 0
    private var aMeshCol = 0

    // Line program handles
    private var uLineMvp = 0
    private var uLineModel = 0
    private var uLineOverrideColor = 0
    private var uLineUseOverride = 0
    private var uLineFadeRadius = 0
    private var uLineSliceAxis = 0
    private var uLineSliceValue = 0
    private var uLineSliceFlip = 0
    private var aLinePos = 0
    private var aLineCol = 0

    // Matrices & viewport size (synchronized snapshot for tap raycasting)
    private val matrixLock = Any()
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val identityMatrix = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
    private val eyePos = FloatArray(3)
    @Volatile private var viewportWidth = 1
    @Volatile private var viewportHeight = 1

    // Grid buffers
    private var gridPosBuf: FloatBuffer? = null
    private var gridColBuf: FloatBuffer? = null
    private var gridVertexCount = 0
    private var cachedGridTheme: ViewportTheme? = null

    private class GeometryBuffers(
        val pos: FloatBuffer,
        val smoothNorm: FloatBuffer,
        val flatNorm: FloatBuffer,
        val uv: FloatBuffer?,
        val vertCol: FloatBuffer?,
        val edges: FloatBuffer,
        val vertexCount: Int,
        val edgeVertexCount: Int
    )

    private val geometryCache = HashMap<Int, GeometryBuffers>()
    private val textureCache = HashMap<String, Int>()
    private var lastFrameNanos = 0L
    private var lastReportedYaw = Float.NaN
    private var lastReportedPitch = Float.NaN

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        meshProgram = StudioShaders.createProgram(
            StudioShaders.MESH_VERTEX_SHADER,
            StudioShaders.MESH_FRAGMENT_SHADER
        )
        uMeshMvp = GLES20.glGetUniformLocation(meshProgram, "uMvpMatrix")
        uMeshModel = GLES20.glGetUniformLocation(meshProgram, "uModelMatrix")
        uMeshView = GLES20.glGetUniformLocation(meshProgram, "uViewMatrix")
        uBaseColor = GLES20.glGetUniformLocation(meshProgram, "uBaseColor")
        uEmissive = GLES20.glGetUniformLocation(meshProgram, "uEmissive")
        uMetallic = GLES20.glGetUniformLocation(meshProgram, "uMetallic")
        uRoughness = GLES20.glGetUniformLocation(meshProgram, "uRoughness")
        uLightDir = GLES20.glGetUniformLocation(meshProgram, "uLightDir")
        uCameraPos = GLES20.glGetUniformLocation(meshProgram, "uCameraPos")
        uShadingMode = GLES20.glGetUniformLocation(meshProgram, "uShadingMode")
        uMatCapPreset = GLES20.glGetUniformLocation(meshProgram, "uMatCapPreset")
        uUseTexture = GLES20.glGetUniformLocation(meshProgram, "uUseTexture")
        uTexture = GLES20.glGetUniformLocation(meshProgram, "uTexture")
        uUseVertexColor = GLES20.glGetUniformLocation(meshProgram, "uUseVertexColor")
        uIsSelected = GLES20.glGetUniformLocation(meshProgram, "uIsSelected")
        uForceGhost = GLES20.glGetUniformLocation(meshProgram, "uForceGhost")
        uMeshSliceAxis = GLES20.glGetUniformLocation(meshProgram, "uSliceAxis")
        uMeshSliceValue = GLES20.glGetUniformLocation(meshProgram, "uSliceValue")
        uMeshSliceFlip = GLES20.glGetUniformLocation(meshProgram, "uSliceFlip")

        aMeshPos = GLES20.glGetAttribLocation(meshProgram, "aPosition")
        aMeshNorm = GLES20.glGetAttribLocation(meshProgram, "aNormal")
        aMeshUv = GLES20.glGetAttribLocation(meshProgram, "aTexCoord")
        aMeshCol = GLES20.glGetAttribLocation(meshProgram, "aVertexColor")

        lineProgram = StudioShaders.createProgram(
            StudioShaders.LINE_VERTEX_SHADER,
            StudioShaders.LINE_FRAGMENT_SHADER
        )
        uLineMvp = GLES20.glGetUniformLocation(lineProgram, "uMvpMatrix")
        uLineModel = GLES20.glGetUniformLocation(lineProgram, "uModelMatrix")
        uLineOverrideColor = GLES20.glGetUniformLocation(lineProgram, "uOverrideColor")
        uLineUseOverride = GLES20.glGetUniformLocation(lineProgram, "uUseOverrideColor")
        uLineFadeRadius = GLES20.glGetUniformLocation(lineProgram, "uFadeRadius")
        uLineSliceAxis = GLES20.glGetUniformLocation(lineProgram, "uSliceAxis")
        uLineSliceValue = GLES20.glGetUniformLocation(lineProgram, "uSliceValue")
        uLineSliceFlip = GLES20.glGetUniformLocation(lineProgram, "uSliceFlip")
        aLinePos = GLES20.glGetAttribLocation(lineProgram, "aPosition")
        aLineCol = GLES20.glGetAttribLocation(lineProgram, "aColor")

        textureCache.clear()
        cachedGridTheme = null
        lastFrameNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        viewportWidth = width.coerceAtLeast(1)
        viewportHeight = height.coerceAtLeast(1)
        val aspect = viewportWidth.toFloat() / viewportHeight.toFloat()
        synchronized(matrixLock) {
            Matrix.perspectiveM(projMatrix, 0, 44f, aspect, 0.08f, 160f)
        }
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.1f)
        lastFrameNanos = now

        val state = renderState
        camera.step(dt, state.autoRotate)
        synchronized(matrixLock) {
            camera.computeViewMatrix(viewMatrix, eyePos)
            Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
        }

        val curYaw = camera.yawDeg
        val curPitch = camera.pitchDeg
        if (lastReportedYaw.isNaN() ||
            abs(curYaw - lastReportedYaw) > 0.25f ||
            abs(curPitch - lastReportedPitch) > 0.25f
        ) {
            lastReportedYaw = curYaw
            lastReportedPitch = curPitch
            onCameraUpdated(curYaw, curPitch)
        }

        val theme = state.viewportTheme
        GLES20.glClearColor(theme.bgR, theme.bgG, theme.bgB, 1.0f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        if (state.showGrid) {
            ensureGridForTheme(theme)
            drawGrid()
        }

        // Prune stale geometry buffers
        val activeGeomKeys = HashSet<Int>(state.objects.size + 4)
        for (obj in state.objects) {
            activeGeomKeys.add(System.identityHashCode(obj.geometry))
        }
        if (geometryCache.size > activeGeomKeys.size + 12) {
            geometryCache.keys.retainAll(activeGeomKeys)
        }

        // Compute exploded offsets & cutaway plane world position
        val explodeOffsets = ExplodeCalculator.computeOffsets(state.objects, state.explodeAmount, state.explodeMode)
        val sliceWorldValue = computeSliceWorldValue(state, explodeOffsets)
        val sliceFlipSign = if (state.sliceFlip) -1.0f else 1.0f

        val az = Math.toRadians(state.lightAzimuthDeg.toDouble())
        val el = Math.toRadians(state.lightElevationDeg.toDouble())
        val lx = (cos(el) * sin(az)).toFloat()
        val ly = sin(el).toFloat()
        val lz = (cos(el) * cos(az)).toFloat()

        // Draw Meshes (solid pass first, then ghost/x-ray pass)
        if (state.shadingMode != ShadingMode.WIREFRAME) {
            val isXRay = state.shadingMode == ShadingMode.XRAY
            val useGhostMode = state.ghostOthers && state.selectedObjectId != null && state.objects.size > 1

            if (useGhostMode) {
                // Pass 1: Selected object fully opaque
                for (obj in state.objects) {
                    if (!obj.visible || obj.geometry.vertexCount == 0) continue
                    if (obj.id == state.selectedObjectId) {
                        val modelMat = ExplodeCalculator.effectiveModelMatrix(obj, explodeOffsets[obj.id])
                        drawMeshObject(obj, modelMat, state, lx, ly, lz, forceGhost = false, sliceWorldValue, sliceFlipSign)
                    }
                }
                // Pass 2: All other parts as translucent ghost shell
                GLES20.glDepthMask(false)
                for (obj in state.objects) {
                    if (!obj.visible || obj.geometry.vertexCount == 0) continue
                    if (obj.id != state.selectedObjectId) {
                        val modelMat = ExplodeCalculator.effectiveModelMatrix(obj, explodeOffsets[obj.id])
                        drawMeshObject(obj, modelMat, state, lx, ly, lz, forceGhost = true, sliceWorldValue, sliceFlipSign)
                    }
                }
                GLES20.glDepthMask(true)
            } else {
                if (isXRay) GLES20.glDepthMask(false)
                for (obj in state.objects) {
                    if (!obj.visible || obj.geometry.vertexCount == 0) continue
                    val modelMat = ExplodeCalculator.effectiveModelMatrix(obj, explodeOffsets[obj.id])
                    drawMeshObject(obj, modelMat, state, lx, ly, lz, forceGhost = false, sliceWorldValue, sliceFlipSign)
                }
                if (isXRay) GLES20.glDepthMask(true)
            }
        }

        // Draw Wireframe / Selection Edges
        val shouldDrawWireframe = state.shadingMode == ShadingMode.WIREFRAME ||
            state.shadingMode == ShadingMode.XRAY ||
            state.showWireframeOverlay

        if (shouldDrawWireframe) {
            GLES20.glEnable(GLES20.GL_POLYGON_OFFSET_FILL)
            for (obj in state.objects) {
                if (!obj.visible || obj.geometry.edgeVertexCount == 0) continue
                val isSelected = obj.id == state.selectedObjectId
                val modelMat = ExplodeCalculator.effectiveModelMatrix(obj, explodeOffsets[obj.id])
                drawWireframeObject(obj, modelMat, state, isSelected, sliceWorldValue, sliceFlipSign)
            }
            GLES20.glDisable(GLES20.GL_POLYGON_OFFSET_FILL)
        }
    }

    /**
     * 3D raycast from touch coordinates (x, y) to pick the nearest visible SceneObject
     * (accounting for active Exploded View offsets and object transforms).
     */
    fun pickObjectAt(screenX: Float, screenY: Float): String? {
        val state = renderState
        if (state.objects.isEmpty() || viewportWidth <= 1 || viewportHeight <= 1) return null

        val invVp = FloatArray(16)
        val hasInv = synchronized(matrixLock) {
            Matrix.invertM(invVp, 0, vpMatrix, 0)
        }
        if (!hasInv) return null

        val ndcX = (2f * screenX / viewportWidth) - 1f
        val ndcY = 1f - (2f * screenY / viewportHeight)

        val nearWorld = FloatArray(4)
        val farWorld = FloatArray(4)
        Matrix.multiplyMV(nearWorld, 0, invVp, 0, floatArrayOf(ndcX, ndcY, -1f, 1f), 0)
        Matrix.multiplyMV(farWorld, 0, invVp, 0, floatArrayOf(ndcX, ndcY, 1f, 1f), 0)
        if (abs(nearWorld[3]) < 1e-6f || abs(farWorld[3]) < 1e-6f) return null

        val ox = nearWorld[0] / nearWorld[3]
        val oy = nearWorld[1] / nearWorld[3]
        val oz = nearWorld[2] / nearWorld[3]
        val fx = farWorld[0] / farWorld[3]
        val fy = farWorld[1] / farWorld[3]
        val fz = farWorld[2] / farWorld[3]

        var dx = fx - ox
        var dy = fy - oy
        var dz = fz - oz
        val dLen = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-6f)
        dx /= dLen; dy /= dLen; dz /= dLen

        val explodeOffsets = ExplodeCalculator.computeOffsets(state.objects, state.explodeAmount, state.explodeMode)
        var bestId: String? = null
        var bestDist = Float.POSITIVE_INFINITY
        val invModel = FloatArray(16)

        for (obj in state.objects) {
            if (!obj.visible || obj.geometry.triangleCount == 0) continue
            val modelMat = ExplodeCalculator.effectiveModelMatrix(obj, explodeOffsets[obj.id])
            if (!Matrix.invertM(invModel, 0, modelMat, 0)) continue

            // Transform world ray into object local space
            val lo = FloatArray(4)
            val ld = FloatArray(4)
            Matrix.multiplyMV(lo, 0, invModel, 0, floatArrayOf(ox, oy, oz, 1f), 0)
            Matrix.multiplyMV(ld, 0, invModel, 0, floatArrayOf(dx, dy, dz, 0f), 0)

            val g = obj.geometry
            val aabbHit = rayIntersectsAabb(lo[0], lo[1], lo[2], ld[0], ld[1], ld[2], g.minBounds, g.maxBounds)
            if (aabbHit == null || aabbHit > bestDist) continue

            // Exact triangle intersection for accurate picking on overlapping parts
            val triCount = g.triangleCount
            val stride = max(1, triCount / 2500) // fast even on very dense scans
            val pos = g.positions
            var t = 0
            while (t < triCount) {
                val b = t * 9
                val hitT = rayIntersectsTriangle(
                    lo[0], lo[1], lo[2], ld[0], ld[1], ld[2],
                    pos[b], pos[b + 1], pos[b + 2],
                    pos[b + 3], pos[b + 4], pos[b + 5],
                    pos[b + 6], pos[b + 7], pos[b + 8]
                )
                if (hitT != null && hitT > 0.01f && hitT < bestDist) {
                    bestDist = hitT
                    bestId = obj.id
                }
                t += stride
            }
        }
        return bestId
    }

    private fun computeSliceWorldValue(state: ViewportRenderState, offsets: Map<String, FloatArray>): Float {
        if (state.sliceAxis == SliceAxis.NONE || state.objects.isEmpty()) return 0f
        var minV = Float.POSITIVE_INFINITY
        var maxV = Float.NEGATIVE_INFINITY
        val axisIdx = state.sliceAxis.id - 1 // 0=X, 1=Y, 2=Z
        for (obj in state.objects) {
            if (!obj.visible) continue
            val g = obj.geometry
            val m = ExplodeCalculator.effectiveModelMatrix(obj, offsets[obj.id])
            val t = obj.transform
            val s = when (axisIdx) {
                0 -> abs(t.scaleX).coerceAtLeast(0.1f)
                1 -> abs(t.scaleY).coerceAtLeast(0.1f)
                else -> abs(t.scaleZ).coerceAtLeast(0.1f)
            }
            val shift = m[12 + axisIdx]
            minV = min(minV, g.minBounds[axisIdx] * s + shift)
            maxV = max(maxV, g.maxBounds[axisIdx] * s + shift)
        }
        if (!minV.isFinite()) return 0f
        val pad = (maxV - minV) * 0.06f
        return (minV - pad) + ((maxV + pad) - (minV - pad)) * state.sliceNormalized.coerceIn(0f, 1f)
    }

    private fun drawMeshObject(
        obj: SceneObject,
        modelMatrix: FloatArray,
        state: ViewportRenderState,
        lx: Float,
        ly: Float,
        lz: Float,
        forceGhost: Boolean,
        sliceWorldValue: Float,
        sliceFlipSign: Float
    ) {
        val buffers = getOrCreateGeometryBuffers(obj.geometry)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        // When slicing cutaway is active, render double-sided so hollow interiors stay visible!
        if (obj.material.doubleSided || state.sliceAxis != SliceAxis.NONE || forceGhost) {
            GLES20.glDisable(GLES20.GL_CULL_FACE)
        } else {
            GLES20.glEnable(GLES20.GL_CULL_FACE)
            GLES20.glCullFace(GLES20.GL_BACK)
        }

        GLES20.glUseProgram(meshProgram)
        GLES20.glUniformMatrix4fv(uMeshMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uMeshModel, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uMeshView, 1, false, viewMatrix, 0)

        val mat = obj.material
        GLES20.glUniform4f(uBaseColor, mat.baseColorR, mat.baseColorG, mat.baseColorB, mat.baseColorA)
        GLES20.glUniform3f(uEmissive, mat.emissiveR, mat.emissiveG, mat.emissiveB)
        GLES20.glUniform1f(uMetallic, mat.metallic)
        GLES20.glUniform1f(uRoughness, mat.roughness)
        GLES20.glUniform3f(uLightDir, lx, ly, lz)
        GLES20.glUniform3f(uCameraPos, eyePos[0], eyePos[1], eyePos[2])

        val modeInt = when (state.shadingMode) {
            ShadingMode.SOLID -> 1
            ShadingMode.MATCAP -> 2
            ShadingMode.MATERIAL -> 3
            ShadingMode.XRAY -> 4
            ShadingMode.WIREFRAME -> 1
        }
        GLES20.glUniform1i(uShadingMode, modeInt)
        GLES20.glUniform1i(uMatCapPreset, state.matCapPreset.id)
        GLES20.glUniform1f(
            uIsSelected,
            if (obj.id == state.selectedObjectId && state.objects.size > 1) 1.0f else 0.0f
        )
        GLES20.glUniform1f(uForceGhost, if (forceGhost) 1.0f else 0.0f)
        GLES20.glUniform1i(uMeshSliceAxis, state.sliceAxis.id)
        GLES20.glUniform1f(uMeshSliceValue, sliceWorldValue)
        GLES20.glUniform1f(uMeshSliceFlip, sliceFlipSign)

        GLES20.glEnableVertexAttribArray(aMeshPos)
        GLES20.glVertexAttribPointer(aMeshPos, 3, GLES20.GL_FLOAT, false, 0, buffers.pos)

        val normBuf = if (state.smoothShading) buffers.smoothNorm else buffers.flatNorm
        GLES20.glEnableVertexAttribArray(aMeshNorm)
        GLES20.glVertexAttribPointer(aMeshNorm, 3, GLES20.GL_FLOAT, false, 0, normBuf)

        val texId = if (!forceGhost && state.shadingMode == ShadingMode.MATERIAL && buffers.uv != null) {
            getOrUploadTexture(mat.textureKey, mat.textureBytes)
        } else 0

        if (texId != 0 && buffers.uv != null) {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
            GLES20.glUniform1i(uTexture, 0)
            GLES20.glUniform1f(uUseTexture, 1.0f)
            GLES20.glEnableVertexAttribArray(aMeshUv)
            GLES20.glVertexAttribPointer(aMeshUv, 2, GLES20.GL_FLOAT, false, 0, buffers.uv)
        } else {
            GLES20.glUniform1f(uUseTexture, 0.0f)
            GLES20.glDisableVertexAttribArray(aMeshUv)
            GLES20.glVertexAttrib2f(aMeshUv, 0f, 0f)
        }

        if (buffers.vertCol != null && !forceGhost) {
            GLES20.glUniform1f(uUseVertexColor, 1.0f)
            GLES20.glEnableVertexAttribArray(aMeshCol)
            GLES20.glVertexAttribPointer(aMeshCol, 4, GLES20.GL_FLOAT, false, 0, buffers.vertCol)
        } else {
            GLES20.glUniform1f(uUseVertexColor, 0.0f)
            GLES20.glDisableVertexAttribArray(aMeshCol)
            GLES20.glVertexAttrib4f(aMeshCol, 1f, 1f, 1f, 1f)
        }

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, buffers.vertexCount)

        GLES20.glDisableVertexAttribArray(aMeshPos)
        GLES20.glDisableVertexAttribArray(aMeshNorm)
        if (texId != 0) GLES20.glDisableVertexAttribArray(aMeshUv)
        if (buffers.vertCol != null && !forceGhost) GLES20.glDisableVertexAttribArray(aMeshCol)
    }

    private fun drawWireframeObject(
        obj: SceneObject,
        modelMatrix: FloatArray,
        state: ViewportRenderState,
        isSelected: Boolean,
        sliceWorldValue: Float,
        sliceFlipSign: Float
    ) {
        val buffers = getOrCreateGeometryBuffers(obj.geometry)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUseProgram(lineProgram)
        GLES20.glUniformMatrix4fv(uLineMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uLineModel, 1, false, modelMatrix, 0)
        GLES20.glUniform1f(uLineUseOverride, 1.0f)
        GLES20.glUniform1f(uLineFadeRadius, 0.0f)
        GLES20.glUniform1i(uLineSliceAxis, state.sliceAxis.id)
        GLES20.glUniform1f(uLineSliceValue, sliceWorldValue)
        GLES20.glUniform1f(uLineSliceFlip, sliceFlipSign)

        when {
            isSelected -> GLES20.glUniform4f(uLineOverrideColor, 0.98f, 0.52f, 0.20f, 0.92f)
            state.shadingMode == ShadingMode.WIREFRAME -> GLES20.glUniform4f(uLineOverrideColor, 0.78f, 0.86f, 0.96f, 0.85f)
            state.shadingMode == ShadingMode.XRAY -> GLES20.glUniform4f(uLineOverrideColor, 0.62f, 0.85f, 1.0f, 0.45f)
            else -> GLES20.glUniform4f(uLineOverrideColor, 0.08f, 0.10f, 0.14f, 0.52f)
        }

        GLES20.glLineWidth(if (isSelected && state.shadingMode == ShadingMode.WIREFRAME) 2.2f else 1.4f)
        GLES20.glEnableVertexAttribArray(aLinePos)
        GLES20.glVertexAttribPointer(aLinePos, 3, GLES20.GL_FLOAT, false, 0, buffers.edges)
        GLES20.glDisableVertexAttribArray(aLineCol)
        GLES20.glVertexAttrib4f(aLineCol, 1f, 1f, 1f, 1f)

        GLES20.glDrawArrays(GLES20.GL_LINES, 0, buffers.edgeVertexCount)
        GLES20.glDisableVertexAttribArray(aLinePos)
    }

    private fun ensureGridForTheme(theme: ViewportTheme) {
        if (cachedGridTheme == theme && gridPosBuf != null) return
        cachedGridTheme = theme

        val halfExtent = 12
        val pos = ArrayList<Float>(1024)
        val col = ArrayList<Float>(1024)

        fun addLine(
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            r: Float, g: Float, b: Float, a: Float
        ) {
            pos.add(x1); pos.add(y1); pos.add(z1)
            pos.add(x2); pos.add(y2); pos.add(z2)
            col.add(r); col.add(g); col.add(b); col.add(a)
            col.add(r); col.add(g); col.add(b); col.add(a)
        }

        val minorR = theme.gridR
        val minorG = theme.gridG
        val minorB = theme.gridB

        for (i in -halfExtent..halfExtent) {
            val f = i.toFloat()
            val ext = halfExtent.toFloat()
            if (i == 0) {
                addLine(-ext, 0.001f, 0f, ext, 0.001f, 0f, 0.94f, 0.33f, 0.31f, 0.92f)
                addLine(0f, 0.001f, -ext, 0f, 0.001f, ext, 0.26f, 0.65f, 0.96f, 0.92f)
            } else {
                val isMajor = i % 4 == 0
                val alpha = if (isMajor) 0.58f else 0.26f
                addLine(-ext, 0f, f, ext, 0f, f, minorR, minorG, minorB, alpha)
                addLine(f, 0f, -ext, f, 0f, ext, minorR, minorG, minorB, alpha)
            }
        }
        addLine(0f, 0f, 0f, 0f, 1.3f, 0f, 0.40f, 0.74f, 0.42f, 0.85f)

        gridVertexCount = pos.size / 3
        gridPosBuf = toDirectBuffer(pos.toFloatArray())
        gridColBuf = toDirectBuffer(col.toFloatArray())
    }

    private fun drawGrid() {
        val pBuf = gridPosBuf ?: return
        val cBuf = gridColBuf ?: return

        GLES20.glUseProgram(lineProgram)
        GLES20.glUniformMatrix4fv(uLineMvp, 1, false, vpMatrix, 0)
        GLES20.glUniformMatrix4fv(uLineModel, 1, false, identityMatrix, 0)
        GLES20.glUniform1f(uLineUseOverride, 0.0f)
        GLES20.glUniform1f(uLineFadeRadius, 12.0f)
        GLES20.glUniform1i(uLineSliceAxis, 0)
        GLES20.glUniform1f(uLineSliceValue, 0f)
        GLES20.glUniform1f(uLineSliceFlip, 1f)
        GLES20.glLineWidth(1.5f)

        GLES20.glEnableVertexAttribArray(aLinePos)
        GLES20.glVertexAttribPointer(aLinePos, 3, GLES20.GL_FLOAT, false, 0, pBuf)
        GLES20.glEnableVertexAttribArray(aLineCol)
        GLES20.glVertexAttribPointer(aLineCol, 4, GLES20.GL_FLOAT, false, 0, cBuf)

        GLES20.glDrawArrays(GLES20.GL_LINES, 0, gridVertexCount)

        GLES20.glDisableVertexAttribArray(aLinePos)
        GLES20.glDisableVertexAttribArray(aLineCol)
    }

    private fun getOrCreateGeometryBuffers(geom: MeshGeometry): GeometryBuffers {
        val key = System.identityHashCode(geom)
        return geometryCache.getOrPut(key) {
            GeometryBuffers(
                pos = toDirectBuffer(geom.positions),
                smoothNorm = toDirectBuffer(geom.smoothNormals),
                flatNorm = toDirectBuffer(geom.flatNormals),
                uv = geom.uvs?.let { toDirectBuffer(it) },
                vertCol = geom.vertexColors?.let { toDirectBuffer(it) },
                edges = toDirectBuffer(geom.edgePositions),
                vertexCount = geom.vertexCount,
                edgeVertexCount = geom.edgeVertexCount
            )
        }
    }

    private fun getOrUploadTexture(key: String?, bytes: ByteArray?): Int {
        if (key == null || bytes == null || bytes.isEmpty()) return 0
        textureCache[key]?.let { return it }

        val bitmap = try {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Throwable) {
            null
        } ?: return 0

        val texIds = IntArray(1)
        GLES20.glGenTextures(1, texIds, 0)
        val texId = texIds[0]
        if (texId == 0) {
            bitmap.recycle()
            return 0
        }

        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        bitmap.recycle()

        textureCache[key] = texId
        return texId
    }

    private fun toDirectBuffer(arr: FloatArray): FloatBuffer {
        val bb = ByteBuffer.allocateDirect(arr.size * 4).order(ByteOrder.nativeOrder())
        val fb = bb.asFloatBuffer()
        fb.put(arr)
        fb.position(0)
        return fb
    }

    private fun rayIntersectsAabb(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        minB: FloatArray, maxB: FloatArray
    ): Float? {
        var tMin = Float.NEGATIVE_INFINITY
        var tMax = Float.POSITIVE_INFINITY
        val origins = floatArrayOf(ox, oy, oz)
        val dirs = floatArrayOf(dx, dy, dz)
        for (i in 0..2) {
            if (abs(dirs[i]) < 1e-7f) {
                if (origins[i] < minB[i] || origins[i] > maxB[i]) return null
            } else {
                val inv = 1f / dirs[i]
                var t1 = (minB[i] - origins[i]) * inv
                var t2 = (maxB[i] - origins[i]) * inv
                if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
                tMin = max(tMin, t1)
                tMax = min(tMax, t2)
                if (tMin > tMax) return null
            }
        }
        return if (tMax >= 0f) max(0f, tMin) else null
    }

    private fun rayIntersectsTriangle(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        v0x: Float, v0y: Float, v0z: Float,
        v1x: Float, v1y: Float, v1z: Float,
        v2x: Float, v2y: Float, v2z: Float
    ): Float? {
        val e1x = v1x - v0x; val e1y = v1y - v0y; val e1z = v1z - v0z
        val e2x = v2x - v0x; val e2y = v2y - v0y; val e2z = v2z - v0z
        val px = dy * e2z - dz * e2y
        val py = dz * e2x - dx * e2z
        val pz = dx * e2y - dy * e2x
        val det = e1x * px + e1y * py + e1z * pz
        if (abs(det) < 1e-7f) return null
        val invDet = 1f / det
        val tx = ox - v0x; val ty = oy - v0y; val tz = oz - v0z
        val u = (tx * px + ty * py + tz * pz) * invDet
        if (u < 0f || u > 1f) return null
        val qx = ty * e1z - tz * e1y
        val qy = tz * e1x - tx * e1z
        val qz = tx * e1y - ty * e1x
        val v = (dx * qx + dy * qy + dz * qz) * invDet
        if (v < 0f || u + v > 1f) return null
        val t = (e2x * qx + e2y * qy + e2z * qz) * invDet
        return if (t > 1e-4f) t else null
    }
}
