package com.example.model3d

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

enum class ShadingMode {
    WIREFRAME,
    SOLID,
    MATCAP,
    MATERIAL,
    XRAY
}

enum class MatCapPreset(val id: Int, val label: String) {
    STUDIO_CLAY(0, "Clay"),
    TERRACOTTA(1, "Terracotta"),
    CHROME(2, "Chrome"),
    JADE_PEARL(3, "Jade"),
    NORMAL_MAP(4, "Normal")
}

enum class ViewportTheme(
    val label: String,
    val bgR: Float,
    val bgG: Float,
    val bgB: Float,
    val gridR: Float,
    val gridG: Float,
    val gridB: Float
) {
    BLENDER_DARK("Blender", 0.145f, 0.155f, 0.175f, 0.28f, 0.30f, 0.34f),
    STUDIO_SLATE("Slate", 0.20f, 0.22f, 0.26f, 0.34f, 0.37f, 0.42f),
    VOID_BLACK("Obsidian", 0.055f, 0.060f, 0.075f, 0.18f, 0.20f, 0.24f),
    BLUEPRINT("Blueprint", 0.06f, 0.12f, 0.22f, 0.18f, 0.36f, 0.58f)
}

data class MeshMaterial(
    val name: String = "Default",
    val baseColorR: Float = 0.78f,
    val baseColorG: Float = 0.80f,
    val baseColorB: Float = 0.84f,
    val baseColorA: Float = 1.0f,
    val metallic: Float = 0.15f,
    val roughness: Float = 0.45f,
    val emissiveR: Float = 0f,
    val emissiveG: Float = 0f,
    val emissiveB: Float = 0f,
    val textureBytes: ByteArray? = null,
    val textureKey: String? = null,
    val doubleSided: Boolean = true
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MeshMaterial) return false
        return name == other.name &&
            baseColorR == other.baseColorR &&
            baseColorG == other.baseColorG &&
            baseColorB == other.baseColorB &&
            baseColorA == other.baseColorA &&
            metallic == other.metallic &&
            roughness == other.roughness &&
            emissiveR == other.emissiveR &&
            emissiveG == other.emissiveG &&
            emissiveB == other.emissiveB &&
            textureKey == other.textureKey &&
            doubleSided == other.doubleSided
    }

    override fun hashCode(): Int {
        var result = name.hashCode()
        result = 31 * result + baseColorR.hashCode()
        result = 31 * result + baseColorG.hashCode()
        result = 31 * result + baseColorB.hashCode()
        result = 31 * result + metallic.hashCode()
        result = 31 * result + roughness.hashCode()
        result = 31 * result + (textureKey?.hashCode() ?: 0)
        return result
    }
}

data class MeshTransform(
    val posX: Float = 0f,
    val posY: Float = 0f,
    val posZ: Float = 0f,
    val rotX: Float = 0f,
    val rotY: Float = 0f,
    val rotZ: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val scaleZ: Float = 1f
) {
    fun toModelMatrix(): FloatArray {
        val m = Mat4.identity()
        val t = Mat4.translation(posX, posY, posZ)
        val rx = Mat4.rotationX(Math.toRadians(rotX.toDouble()).toFloat())
        val ry = Mat4.rotationY(Math.toRadians(rotY.toDouble()).toFloat())
        val rz = Mat4.rotationZ(Math.toRadians(rotZ.toDouble()).toFloat())
        val s = Mat4.scale(scaleX, scaleY, scaleZ)
        // T * Rz * Ry * Rx * S
        return Mat4.multiply(t, Mat4.multiply(rz, Mat4.multiply(ry, Mat4.multiply(rx, Mat4.multiply(s, m)))))
    }
}

/**
 * Pure Kotlin 3D mesh container using expanded triangle vertex arrays so any mesh size
 * (even > 65,535 vertices) renders reliably on OpenGL ES 2.0+ via glDrawArrays.
 */
data class MeshGeometry(
    val positions: FloatArray,      // 3 floats * vertexCount (vertexCount = triangleCount * 3)
    val smoothNormals: FloatArray,  // 3 floats * vertexCount
    val flatNormals: FloatArray,    // 3 floats * vertexCount
    val uvs: FloatArray?,           // 2 floats * vertexCount (optional)
    val vertexColors: FloatArray?,  // 4 floats * vertexCount (optional)
    val edgePositions: FloatArray,  // 6 floats per wireframe line segment
    val uniqueVertexCount: Int,
    val minBounds: FloatArray,      // [minX, minY, minZ]
    val maxBounds: FloatArray       // [maxX, maxY, maxZ]
) {
    val vertexCount: Int get() = positions.size / 3
    val triangleCount: Int get() = positions.size / 9
    val edgeVertexCount: Int get() = edgePositions.size / 3

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MeshGeometry) return false
        return positions === other.positions && uniqueVertexCount == other.uniqueVertexCount
    }

    override fun hashCode(): Int = System.identityHashCode(positions)
}

data class SceneObject(
    val id: String,
    val name: String,
    val geometry: MeshGeometry,
    val material: MeshMaterial = MeshMaterial(),
    val transform: MeshTransform = MeshTransform(),
    val visible: Boolean = true
)

data class LoadedScene(
    val title: String,
    val formatBadge: String,
    val objects: List<SceneObject>
)

/**
 * Lightweight column-major 4x4 matrix math (OpenGL convention), zero Android dependencies
 * so it runs identically in JVM unit tests and on Android.
 */
object Mat4 {
    fun identity(): FloatArray = floatArrayOf(
        1f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f,
        0f, 0f, 1f, 0f,
        0f, 0f, 0f, 1f
    )

    fun translation(x: Float, y: Float, z: Float): FloatArray = floatArrayOf(
        1f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f,
        0f, 0f, 1f, 0f,
        x, y, z, 1f
    )

    fun scale(x: Float, y: Float, z: Float): FloatArray = floatArrayOf(
        x, 0f, 0f, 0f,
        0f, y, 0f, 0f,
        0f, 0f, z, 0f,
        0f, 0f, 0f, 1f
    )

    fun rotationX(rad: Float): FloatArray {
        val c = cos(rad)
        val s = sin(rad)
        return floatArrayOf(
            1f, 0f, 0f, 0f,
            0f, c, s, 0f,
            0f, -s, c, 0f,
            0f, 0f, 0f, 1f
        )
    }

    fun rotationY(rad: Float): FloatArray {
        val c = cos(rad)
        val s = sin(rad)
        return floatArrayOf(
            c, 0f, -s, 0f,
            0f, 1f, 0f, 0f,
            s, 0f, c, 0f,
            0f, 0f, 0f, 1f
        )
    }

    fun rotationZ(rad: Float): FloatArray {
        val c = cos(rad)
        val s = sin(rad)
        return floatArrayOf(
            c, s, 0f, 0f,
            -s, c, 0f, 0f,
            0f, 0f, 1f, 0f,
            0f, 0f, 0f, 1f
        )
    }

    fun fromQuaternion(qx: Float, qy: Float, qz: Float, qw: Float): FloatArray {
        val len = sqrt(qx * qx + qy * qy + qz * qz + qw * qw).coerceAtLeast(1e-8f)
        val x = qx / len
        val y = qy / len
        val z = qz / len
        val w = qw / len
        val xx = x * x
        val yy = y * y
        val zz = z * z
        val xy = x * y
        val xz = x * z
        val yz = y * z
        val wx = w * x
        val wy = w * y
        val wz = w * z
        return floatArrayOf(
            1f - 2f * (yy + zz), 2f * (xy + wz), 2f * (xz - wy), 0f,
            2f * (xy - wz), 1f - 2f * (xx + zz), 2f * (yz + wx), 0f,
            2f * (xz + wy), 2f * (yz - wx), 1f - 2f * (xx + yy), 0f,
            0f, 0f, 0f, 1f
        )
    }

    fun multiply(a: FloatArray, b: FloatArray): FloatArray {
        val out = FloatArray(16)
        for (col in 0..3) {
            val b0 = b[col * 4]
            val b1 = b[col * 4 + 1]
            val b2 = b[col * 4 + 2]
            val b3 = b[col * 4 + 3]
            out[col * 4] = a[0] * b0 + a[4] * b1 + a[8] * b2 + a[12] * b3
            out[col * 4 + 1] = a[1] * b0 + a[5] * b1 + a[9] * b2 + a[13] * b3
            out[col * 4 + 2] = a[2] * b0 + a[6] * b1 + a[10] * b2 + a[14] * b3
            out[col * 4 + 3] = a[3] * b0 + a[7] * b1 + a[11] * b2 + a[15] * b3
        }
        return out
    }

    fun transformPoint(m: FloatArray, x: Float, y: Float, z: Float, out: FloatArray, offset: Int) {
        out[offset] = m[0] * x + m[4] * y + m[8] * z + m[12]
        out[offset + 1] = m[1] * x + m[5] * y + m[9] * z + m[13]
        out[offset + 2] = m[2] * x + m[6] * y + m[10] * z + m[14]
    }

    fun transformDirection(m: FloatArray, x: Float, y: Float, z: Float, out: FloatArray, offset: Int) {
        val nx = m[0] * x + m[4] * y + m[8] * z
        val ny = m[1] * x + m[5] * y + m[9] * z
        val nz = m[2] * x + m[6] * y + m[10] * z
        val len = sqrt(nx * nx + ny * ny + nz * nz)
        if (len > 1e-7f) {
            out[offset] = nx / len
            out[offset + 1] = ny / len
            out[offset + 2] = nz / len
        } else {
            out[offset] = 0f
            out[offset + 1] = 1f
            out[offset + 2] = 0f
        }
    }
}

/**
 * Shared geometry builder that computes flat normals, smooth welded normals (if missing),
 * bounding boxes, and deduplicated wireframe edge buffers.
 */
object GeometryBuilder {
    fun buildFromTriangleSoup(
        positions: FloatArray,
        providedNormals: FloatArray? = null,
        uvs: FloatArray? = null,
        vertexColors: FloatArray? = null,
        uniqueVertexCount: Int = positions.size / 3
    ): MeshGeometry {
        val vertCount = (positions.size / 9) * 3
        val cleanPositions = if (positions.size == vertCount * 3) positions else positions.copyOf(vertCount * 3)
        val flatNormals = FloatArray(vertCount * 3)

        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var minZ = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var maxZ = Float.NEGATIVE_INFINITY

        for (i in 0 until vertCount) {
            val x = cleanPositions[i * 3]
            val y = cleanPositions[i * 3 + 1]
            val z = cleanPositions[i * 3 + 2]
            minX = min(minX, x)
            minY = min(minY, y)
            minZ = min(minZ, z)
            maxX = max(maxX, x)
            maxY = max(maxY, y)
            maxZ = max(maxZ, z)
        }
        if (vertCount == 0) {
            minX = 0f; minY = 0f; minZ = 0f
            maxX = 0f; maxY = 0f; maxZ = 0f
        }

        // Compute flat face normals per triangle
        val triCount = vertCount / 3
        for (t in 0 until triCount) {
            val i0 = t * 9
            val ax = cleanPositions[i0]
            val ay = cleanPositions[i0 + 1]
            val az = cleanPositions[i0 + 2]
            val bx = cleanPositions[i0 + 3]
            val by = cleanPositions[i0 + 4]
            val bz = cleanPositions[i0 + 5]
            val cx = cleanPositions[i0 + 6]
            val cy = cleanPositions[i0 + 7]
            val cz = cleanPositions[i0 + 8]

            val e1x = bx - ax
            val e1y = by - ay
            val e1z = bz - az
            val e2x = cx - ax
            val e2y = cy - ay
            val e2z = cz - az

            var nx = e1y * e2z - e1z * e2y
            var ny = e1z * e2x - e1x * e2z
            var nz = e1x * e2y - e1y * e2x
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len > 1e-8f) {
                nx /= len
                ny /= len
                nz /= len
            } else {
                nx = 0f; ny = 1f; nz = 0f
            }
            for (k in 0..2) {
                flatNormals[i0 + k * 3] = nx
                flatNormals[i0 + k * 3 + 1] = ny
                flatNormals[i0 + k * 3 + 2] = nz
            }
        }

        val smoothNormals = if (providedNormals != null && providedNormals.size >= vertCount * 3) {
            if (providedNormals.size == vertCount * 3) providedNormals else providedNormals.copyOf(vertCount * 3)
        } else {
            computeWeldedSmoothNormals(cleanPositions, flatNormals, vertCount)
        }

        val edgePositions = buildEdgeBuffer(cleanPositions, triCount)

        return MeshGeometry(
            positions = cleanPositions,
            smoothNormals = smoothNormals,
            flatNormals = flatNormals,
            uvs = uvs?.let { if (it.size >= vertCount * 2) it.copyOf(vertCount * 2) else null },
            vertexColors = vertexColors?.let { if (it.size >= vertCount * 4) it.copyOf(vertCount * 4) else null },
            edgePositions = edgePositions,
            uniqueVertexCount = uniqueVertexCount.coerceAtLeast(1),
            minBounds = floatArrayOf(minX, minY, minZ),
            maxBounds = floatArrayOf(maxX, maxY, maxZ)
        )
    }

    private fun computeWeldedSmoothNormals(
        positions: FloatArray,
        flatNormals: FloatArray,
        vertCount: Int
    ): FloatArray {
        val acc = HashMap<Long, FloatArray>(vertCount / 2 + 16)
        for (i in 0 until vertCount) {
            val key = quantizePosKey(positions[i * 3], positions[i * 3 + 1], positions[i * 3 + 2])
            val sum = acc.getOrPut(key) { FloatArray(3) }
            sum[0] += flatNormals[i * 3]
            sum[1] += flatNormals[i * 3 + 1]
            sum[2] += flatNormals[i * 3 + 2]
        }
        val smooth = FloatArray(vertCount * 3)
        for (i in 0 until vertCount) {
            val key = quantizePosKey(positions[i * 3], positions[i * 3 + 1], positions[i * 3 + 2])
            val sum = acc[key]
            if (sum != null) {
                val len = sqrt(sum[0] * sum[0] + sum[1] * sum[1] + sum[2] * sum[2])
                if (len > 1e-7f) {
                    smooth[i * 3] = sum[0] / len
                    smooth[i * 3 + 1] = sum[1] / len
                    smooth[i * 3 + 2] = sum[2] / len
                    continue
                }
            }
            smooth[i * 3] = flatNormals[i * 3]
            smooth[i * 3 + 1] = flatNormals[i * 3 + 1]
            smooth[i * 3 + 2] = flatNormals[i * 3 + 2]
        }
        return smooth
    }

    private fun quantizePosKey(x: Float, y: Float, z: Float): Long {
        val qx = (x * 1000f).toInt().toLong() and 0x1FFFFFL
        val qy = (y * 1000f).toInt().toLong() and 0x1FFFFFL
        val qz = (z * 1000f).toInt().toLong() and 0x1FFFFFL
        return (qx shl 42) or (qy shl 21) or qz
    }

    private fun buildEdgeBuffer(positions: FloatArray, triCount: Int): FloatArray {
        if (triCount == 0) return FloatArray(0)
        // Cap wireframe edges gracefully on huge high-poly scans for smooth mobile framerates
        val maxEdges = 120_000
        val stride = max(1, (triCount * 3) / maxEdges)
        val seen = HashSet<Long>(min(triCount * 2, maxEdges))
        val out = FloatArray(min(triCount * 3, maxEdges) * 6)
        var cursor = 0

        fun addEdge(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float) {
            if (cursor + 6 > out.size) return
            val k1 = quantizePosKey(ax, ay, az)
            val k2 = quantizePosKey(bx, by, bz)
            val lo = min(k1, k2)
            val hi = max(k1, k2)
            val edgeKey = lo xor (hi * -7046029254386353131L)
            if (seen.add(edgeKey)) {
                out[cursor++] = ax
                out[cursor++] = ay
                out[cursor++] = az
                out[cursor++] = bx
                out[cursor++] = by
                out[cursor++] = bz
            }
        }

        var t = 0
        while (t < triCount && cursor + 18 <= out.size) {
            val base = t * 9
            val ax = positions[base]; val ay = positions[base + 1]; val az = positions[base + 2]
            val bx = positions[base + 3]; val by = positions[base + 4]; val bz = positions[base + 5]
            val cx = positions[base + 6]; val cy = positions[base + 7]; val cz = positions[base + 8]
            addEdge(ax, ay, az, bx, by, bz)
            addEdge(bx, by, bz, cx, cy, cz)
            addEdge(cx, cy, cz, ax, ay, az)
            t += stride
        }
        return if (cursor == out.size) out else out.copyOf(cursor)
    }

    /**
     * Normalizes a list of imported SceneObjects together so they sit nicely centered
     * on the studio grid floor (Y >= 0) with a clean ~2.6 unit bounding size.
     */
    fun normalizeImportedObjects(objects: List<SceneObject>, targetExtent: Float = 2.6f): List<SceneObject> {
        if (objects.isEmpty()) return objects
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var minZ = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var maxZ = Float.NEGATIVE_INFINITY

        for (obj in objects) {
            val g = obj.geometry
            if (g.vertexCount == 0) continue
            minX = min(minX, g.minBounds[0])
            minY = min(minY, g.minBounds[1])
            minZ = min(minZ, g.minBounds[2])
            maxX = max(maxX, g.maxBounds[0])
            maxY = max(maxY, g.maxBounds[1])
            maxZ = max(maxZ, g.maxBounds[2])
        }
        if (!minX.isFinite()) return objects

        val sizeX = maxX - minX
        val sizeY = maxY - minY
        val sizeZ = maxZ - minZ
        val maxSize = max(sizeX, max(sizeY, sizeZ))
        if (maxSize < 1e-6f) return objects

        val scale = targetExtent / maxSize
        val centerX = (minX + maxX) * 0.5f
        val centerZ = (minZ + maxZ) * 0.5f
        val baseY = minY

        return objects.map { obj ->
            val old = obj.geometry
            val pos = FloatArray(old.positions.size)
            for (i in 0 until old.vertexCount) {
                pos[i * 3] = (old.positions[i * 3] - centerX) * scale
                pos[i * 3 + 1] = (old.positions[i * 3 + 1] - baseY) * scale
                pos[i * 3 + 2] = (old.positions[i * 3 + 2] - centerZ) * scale
            }
            val edges = FloatArray(old.edgePositions.size)
            for (i in 0 until old.edgeVertexCount) {
                edges[i * 3] = (old.edgePositions[i * 3] - centerX) * scale
                edges[i * 3 + 1] = (old.edgePositions[i * 3 + 1] - baseY) * scale
                edges[i * 3 + 2] = (old.edgePositions[i * 3 + 2] - centerZ) * scale
            }
            val newMin = floatArrayOf(
                (old.minBounds[0] - centerX) * scale,
                (old.minBounds[1] - baseY) * scale,
                (old.minBounds[2] - centerZ) * scale
            )
            val newMax = floatArrayOf(
                (old.maxBounds[0] - centerX) * scale,
                (old.maxBounds[1] - baseY) * scale,
                (old.maxBounds[2] - centerZ) * scale
            )
            obj.copy(
                geometry = old.copy(
                    positions = pos,
                    edgePositions = edges,
                    minBounds = newMin,
                    maxBounds = newMax
                )
            )
        }
    }
}
