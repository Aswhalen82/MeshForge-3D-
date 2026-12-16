package com.example.model3d

import java.util.UUID
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

enum class SliceAxis(val id: Int, val label: String) {
    NONE(0, "Off"),
    X(1, "X"),
    Y(2, "Y"),
    Z(3, "Z")
}

enum class ExplodeMode(val label: String) {
    RADIAL("Radial"),
    VERTICAL("Vertikal"),
    HORIZONTAL("Datar")
}

/**
 * Computes per-object exploded-view displacement offsets and effective world matrices
 * for interactive 3D disassembly ("Bongkar 3D").
 */
object ExplodeCalculator {

    fun computeOffsets(
        objects: List<SceneObject>,
        explodeAmount: Float,
        mode: ExplodeMode = ExplodeMode.RADIAL
    ): Map<String, FloatArray> {
        if (objects.size <= 1 || explodeAmount <= 0.0005f) return emptyMap()

        var sumX = 0f
        var sumY = 0f
        var sumZ = 0f
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var minZ = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var maxZ = Float.NEGATIVE_INFINITY

        val centers = Array(objects.size) { FloatArray(3) }
        for (i in objects.indices) {
            val obj = objects[i]
            val c = transformedCenter(obj)
            centers[i] = c
            sumX += c[0]
            sumY += c[1]
            sumZ += c[2]

            val g = obj.geometry
            val t = obj.transform
            minX = min(minX, g.minBounds[0] * t.scaleX + t.posX)
            minY = min(minY, g.minBounds[1] * t.scaleY + t.posY)
            minZ = min(minZ, g.minBounds[2] * t.scaleZ + t.posZ)
            maxX = max(maxX, g.maxBounds[0] * t.scaleX + t.posX)
            maxY = max(maxY, g.maxBounds[1] * t.scaleY + t.posY)
            maxZ = max(maxZ, g.maxBounds[2] * t.scaleZ + t.posZ)
        }

        val cx = sumX / objects.size
        val cy = sumY / objects.size
        val cz = sumZ / objects.size
        val extent = max(maxX - minX, max(maxY - minY, maxZ - minZ)).coerceAtLeast(1.4f)
        val strength = explodeAmount * extent * 0.95f

        val result = HashMap<String, FloatArray>(objects.size)
        for (i in objects.indices) {
            val obj = objects[i]
            val c = centers[i]
            var dx = c[0] - cx
            var dy = c[1] - cy
            var dz = c[2] - cz

            when (mode) {
                ExplodeMode.VERTICAL -> {
                    val rank = (i.toFloat() - (objects.size - 1) * 0.5f) / max(1f, (objects.size - 1) * 0.5f)
                    dy = if (kotlin.math.abs(dy) > 0.08f) dy else rank * 0.85f
                    dx *= 0.25f
                    dz *= 0.25f
                }
                ExplodeMode.HORIZONTAL -> {
                    dy *= 0.15f
                    val horizLen = sqrt(dx * dx + dz * dz)
                    if (horizLen < 0.08f) {
                        val angle = (i.toFloat() / objects.size) * (2f * PI.toFloat())
                        dx = cos(angle) * 0.75f
                        dz = sin(angle) * 0.75f
                    }
                }
                ExplodeMode.RADIAL -> {
                    val len = sqrt(dx * dx + dy * dy + dz * dz)
                    if (len < 0.08f) {
                        // Deterministic golden-angle fallback for concentric inner parts
                        val angle = i * 2.39996f
                        val elev = ((i % 3) - 1) * 0.45f
                        dx = cos(angle) * 0.75f
                        dy = elev
                        dz = sin(angle) * 0.75f
                    }
                }
            }

            val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-5f)
            // Keep proportional spread so outer parts move further than core parts
            val radialBoost = (0.45f + (len / extent).coerceIn(0f, 1.2f))
            val factor = (strength * radialBoost) / len
            result[obj.id] = floatArrayOf(dx * factor, dy * factor, dz * factor)
        }
        return result
    }

    fun effectiveModelMatrix(obj: SceneObject, explodeOffset: FloatArray?): FloatArray {
        val base = obj.transform.toModelMatrix()
        if (explodeOffset == null) return base
        val out = base.copyOf()
        out[12] += explodeOffset[0]
        out[13] += explodeOffset[1]
        out[14] += explodeOffset[2]
        return out
    }

    fun transformedCenter(obj: SceneObject): FloatArray {
        val g = obj.geometry
        val lx = (g.minBounds[0] + g.maxBounds[0]) * 0.5f
        val ly = (g.minBounds[1] + g.maxBounds[1]) * 0.5f
        val lz = (g.minBounds[2] + g.maxBounds[2]) * 0.5f
        val out = FloatArray(3)
        Mat4.transformPoint(obj.transform.toModelMatrix(), lx, ly, lz, out, 0)
        return out
    }
}

/**
 * Splits a single merged mesh into separate 3D SceneObjects (Blender-style "Separate by Loose Parts"
 * via Union-Find on shared vertices, or clean geometric splitting for watertight single meshes).
 */
object MeshSplitter {

    /**
     * Separates disconnected 3D islands/shells inside [obj] into individual SceneObjects.
     * Returns a list of size > 1 if loose parts were found, or a single-element list if watertight.
     */
    fun splitLooseParts(obj: SceneObject, maxParts: Int = 32): List<SceneObject> {
        val g = obj.geometry
        val triCount = g.triangleCount
        if (triCount <= 1) return listOf(obj)

        val parent = IntArray(triCount) { it }
        fun find(x: Int): Int {
            var cur = x
            while (parent[cur] != cur) {
                parent[cur] = parent[parent[cur]]
                cur = parent[cur]
            }
            return cur
        }

        fun union(a: Int, b: Int) {
            val ra = find(a)
            val rb = find(b)
            if (ra != rb) parent[ra] = rb
        }

        // Map quantized vertex coordinate -> first triangle index that touched it
        val vertexToTri = HashMap<Long, Int>(triCount * 2)
        val pos = g.positions
        for (t in 0 until triCount) {
            val base = t * 9
            for (v in 0..2) {
                val x = pos[base + v * 3]
                val y = pos[base + v * 3 + 1]
                val z = pos[base + v * 3 + 2]
                val key = quantizeKey(x, y, z)
                val existing = vertexToTri.putIfAbsent(key, t)
                if (existing != null) {
                    union(existing, t)
                }
            }
        }

        val groups = LinkedHashMap<Int, ArrayList<Int>>()
        for (t in 0 until triCount) {
            val root = find(t)
            groups.getOrPut(root) { ArrayList() }.add(t)
        }

        if (groups.size <= 1) return listOf(obj)

        // Sort largest components first; merge tiny debris beyond maxParts into the last bucket
        val sortedGroups = groups.values.sortedByDescending { it.size }
        val finalBuckets = if (sortedGroups.size <= maxParts) {
            sortedGroups
        } else {
            val kept = sortedGroups.take(maxParts - 1).toMutableList()
            val mergedTail = ArrayList<Int>()
            for (i in (maxParts - 1) until sortedGroups.size) {
                mergedTail.addAll(sortedGroups[i])
            }
            kept.add(mergedTail)
            kept
        }

        return buildSplitObjects(obj, finalBuckets, suffixPrefix = "Part")
    }

    /**
     * Splits a watertight single mesh into 2 or 4 spatial chunks along its longest axes
     * so even single-piece STL/GLB meshes can be physically disassembled.
     */
    fun splitSpatialChunks(obj: SceneObject): List<SceneObject> {
        val g = obj.geometry
        val triCount = g.triangleCount
        if (triCount < 4) return listOf(obj)

        val cx = (g.minBounds[0] + g.maxBounds[0]) * 0.5f
        val cy = (g.minBounds[1] + g.maxBounds[1]) * 0.5f
        val cz = (g.minBounds[2] + g.maxBounds[2]) * 0.5f

        val buckets = Array(4) { ArrayList<Int>() }
        val pos = g.positions
        for (t in 0 until triCount) {
            val b = t * 9
            val mx = (pos[b] + pos[b + 3] + pos[b + 6]) / 3f
            val my = (pos[b + 1] + pos[b + 4] + pos[b + 7]) / 3f
            val mz = (pos[b + 2] + pos[b + 5] + pos[b + 8]) / 3f
            val idx = (if (mx >= cx) 1 else 0) + (if (my >= cy) 2 else 0)
            // If flat on Y, fall back to Z split
            val bucketIdx = if (g.maxBounds[1] - g.minBounds[1] < 0.05f) {
                (if (mx >= cx) 1 else 0) + (if (mz >= cz) 2 else 0)
            } else idx
            buckets[bucketIdx].add(t)
        }

        val nonEmpty = buckets.filter { it.isNotEmpty() }
        if (nonEmpty.size <= 1) return listOf(obj)
        return buildSplitObjects(obj, nonEmpty, suffixPrefix = "Bagian")
    }

    private fun buildSplitObjects(
        source: SceneObject,
        triBuckets: List<List<Int>>,
        suffixPrefix: String
    ): List<SceneObject> {
        val g = source.geometry
        return triBuckets.mapIndexed { idx, tris ->
            val vCount = tris.size * 3
            val outPos = FloatArray(vCount * 3)
            val outNorm = FloatArray(vCount * 3)
            val outUv = if (g.uvs != null) FloatArray(vCount * 2) else null
            val outCol = if (g.vertexColors != null) FloatArray(vCount * 4) else null

            for ((outTriIdx, srcTri) in tris.withIndex()) {
                val srcBase9 = srcTri * 9
                val dstBase9 = outTriIdx * 9
                System.arraycopy(g.positions, srcBase9, outPos, dstBase9, 9)
                System.arraycopy(g.smoothNormals, srcBase9, outNorm, dstBase9, 9)
                if (outUv != null && g.uvs != null) {
                    System.arraycopy(g.uvs, srcTri * 6, outUv, outTriIdx * 6, 6)
                }
                if (outCol != null && g.vertexColors != null) {
                    System.arraycopy(g.vertexColors, srcTri * 12, outCol, outTriIdx * 12, 12)
                }
            }

            val subGeom = GeometryBuilder.buildFromTriangleSoup(
                positions = outPos,
                providedNormals = outNorm,
                uvs = outUv,
                vertexColors = outCol,
                uniqueVertexCount = (vCount / 2).coerceAtLeast(3)
            )
            SceneObject(
                id = UUID.randomUUID().toString(),
                name = "${source.name}_${suffixPrefix}_${idx + 1}",
                geometry = subGeom,
                material = source.material.copy(),
                transform = source.transform.copy(),
                visible = source.visible
            )
        }
    }

    private fun quantizeKey(x: Float, y: Float, z: Float): Long {
        val qx = (x * 500f).toInt().toLong() and 0x1FFFFFL
        val qy = (y * 500f).toInt().toLong() and 0x1FFFFFL
        val qz = (z * 500f).toInt().toLong() and 0x1FFFFFL
        return (qx shl 42) or (qy shl 21) or qz
    }
}
