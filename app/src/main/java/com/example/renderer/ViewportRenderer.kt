package com.example.renderer

import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import com.example.model3d.MatCapPreset
import com.example.model3d.MeshGeometry
import com.example.model3d.SceneObject
import com.example.model3d.ShadingMode
import com.example.model3d.ViewportTheme
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin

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
    val autoRotate: Boolean = false
)

/**
 * Real-time OpenGL ES 2.0 Blender-style 3D Viewport Renderer.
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
    private var aLinePos = 0
    private var aLineCol = 0

    // Matrices
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val identityMatrix = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
    private val eyePos = FloatArray(3)

    // Grid buffers
    private var gridPosBuf: FloatBuffer? = null
    private var gridColBuf: FloatBuffer? = null
    private var gridVertexCount = 0
    private var cachedGridTheme: ViewportTheme? = null

    // Cached direct FloatBuffers per MeshGeometry instance (keyed by identityHashCode)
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
        aLinePos = GLES20.glGetAttribLocation(lineProgram, "aPosition")
        aLineCol = GLES20.glGetAttribLocation(lineProgram, "aColor")

        // Reset caches whenever EGL context is recreated
        textureCache.clear()
        cachedGridTheme = null
        lastFrameNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 44f, aspect, 0.08f, 160f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.1f)
        lastFrameNanos = now

        val state = renderState
        camera.step(dt, state.autoRotate)
        camera.computeViewMatrix(viewMatrix, eyePos)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // Notify Compose 3D Axis Gizmo only when orientation changed meaningfully
        val curYaw = camera.yawDeg
        val curPitch = camera.pitchDeg
        if (lastReportedYaw.isNaN() ||
            kotlin.math.abs(curYaw - lastReportedYaw) > 0.25f ||
            kotlin.math.abs(curPitch - lastReportedPitch) > 0.25f
        ) {
            lastReportedYaw = curYaw
            lastReportedPitch = curPitch
            onCameraUpdated(curYaw, curPitch)
        }

        val theme = state.viewportTheme
        GLES20.glClearColor(theme.bgR, theme.bgG, theme.bgB, 1.0f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // 1. Draw Blender Studio Grid & XYZ Floor Axes
        if (state.showGrid) {
            ensureGridForTheme(theme)
            drawGrid()
        }

        // Prune stale cached geometry when scene changes
        val activeGeomKeys = HashSet<Int>(state.objects.size + 4)
        for (obj in state.objects) {
            activeGeomKeys.add(System.identityHashCode(obj.geometry))
        }
        if (geometryCache.size > activeGeomKeys.size + 12) {
            geometryCache.keys.retainAll(activeGeomKeys)
        }

        // Light direction from azimuth & elevation
        val az = Math.toRadians(state.lightAzimuthDeg.toDouble())
        val el = Math.toRadians(state.lightElevationDeg.toDouble())
        val lx = (cos(el) * sin(az)).toFloat()
        val ly = sin(el).toFloat()
        val lz = (cos(el) * cos(az)).toFloat()

        // 2. Draw Meshes (unless pure WIREFRAME mode)
        if (state.shadingMode != ShadingMode.WIREFRAME) {
            val isXRay = state.shadingMode == ShadingMode.XRAY
            if (isXRay) {
                GLES20.glDepthMask(false)
            }
            for (obj in state.objects) {
                if (!obj.visible || obj.geometry.vertexCount == 0) continue
                drawMeshObject(obj, state, lx, ly, lz)
            }
            if (isXRay) {
                GLES20.glDepthMask(true)
            }
        }

        // 3. Draw Wireframe (full wireframe mode, X-Ray wireframe ribs, or Wireframe Overlay toggle)
        val shouldDrawWireframe = state.shadingMode == ShadingMode.WIREFRAME ||
            state.shadingMode == ShadingMode.XRAY ||
            state.showWireframeOverlay

        if (shouldDrawWireframe) {
            GLES20.glEnable(GLES20.GL_POLYGON_OFFSET_FILL)
            for (obj in state.objects) {
                if (!obj.visible || obj.geometry.edgeVertexCount == 0) continue
                val isSelected = obj.id == state.selectedObjectId
                drawWireframeObject(obj, state.shadingMode, isSelected)
            }
            GLES20.glDisable(GLES20.GL_POLYGON_OFFSET_FILL)
        }
    }

    private fun drawMeshObject(
        obj: SceneObject,
        state: ViewportRenderState,
        lx: Float,
        ly: Float,
        lz: Float
    ) {
        val buffers = getOrCreateGeometryBuffers(obj.geometry)
        val modelMatrix = obj.transform.toModelMatrix()
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        if (obj.material.doubleSided) {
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

        // Position attribute
        GLES20.glEnableVertexAttribArray(aMeshPos)
        GLES20.glVertexAttribPointer(aMeshPos, 3, GLES20.GL_FLOAT, false, 0, buffers.pos)

        // Normal attribute (smooth vs flat)
        val normBuf = if (state.smoothShading) buffers.smoothNorm else buffers.flatNorm
        GLES20.glEnableVertexAttribArray(aMeshNorm)
        GLES20.glVertexAttribPointer(aMeshNorm, 3, GLES20.GL_FLOAT, false, 0, normBuf)

        // Texture & UVs
        val texId = if (state.shadingMode == ShadingMode.MATERIAL && buffers.uv != null) {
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

        // Vertex colors
        if (buffers.vertCol != null) {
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
        if (buffers.vertCol != null) GLES20.glDisableVertexAttribArray(aMeshCol)
    }

    private fun drawWireframeObject(obj: SceneObject, mode: ShadingMode, isSelected: Boolean) {
        val buffers = getOrCreateGeometryBuffers(obj.geometry)
        val modelMatrix = obj.transform.toModelMatrix()
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUseProgram(lineProgram)
        GLES20.glUniformMatrix4fv(uLineMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uLineModel, 1, false, modelMatrix, 0)
        GLES20.glUniform1f(uLineUseOverride, 1.0f)
        GLES20.glUniform1f(uLineFadeRadius, 0.0f)

        when {
            isSelected -> GLES20.glUniform4f(uLineOverrideColor, 0.98f, 0.52f, 0.20f, 0.92f)
            mode == ShadingMode.WIREFRAME -> GLES20.glUniform4f(uLineOverrideColor, 0.78f, 0.86f, 0.96f, 0.85f)
            mode == ShadingMode.XRAY -> GLES20.glUniform4f(uLineOverrideColor, 0.62f, 0.85f, 1.0f, 0.45f)
            else -> GLES20.glUniform4f(uLineOverrideColor, 0.08f, 0.10f, 0.14f, 0.52f)
        }

        GLES20.glLineWidth(if (isSelected && mode == ShadingMode.WIREFRAME) 2.2f else 1.4f)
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
                // Blender Red X-axis
                addLine(-ext, 0.001f, 0f, ext, 0.001f, 0f, 0.94f, 0.33f, 0.31f, 0.92f)
                // Blender Blue Z-axis
                addLine(0f, 0.001f, -ext, 0f, 0.001f, ext, 0.26f, 0.65f, 0.96f, 0.92f)
            } else {
                val isMajor = i % 4 == 0
                val alpha = if (isMajor) 0.58f else 0.26f
                addLine(-ext, 0f, f, ext, 0f, f, minorR, minorG, minorB, alpha)
                addLine(f, 0f, -ext, f, 0f, ext, minorR, minorG, minorB, alpha)
            }
        }
        // Short Green Y-Up axis marker at world origin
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
}
