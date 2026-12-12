package com.example.model3d

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID

/**
 * Unified 3D model loader supporting .glb, .gltf, .obj, .stl (binary & ASCII), and .ply (ASCII),
 * plus an .obj scene exporter.
 */
object ModelLoader {

    fun load(bytes: ByteArray, fileName: String): LoadedScene {
        if (bytes.isEmpty()) throw IllegalArgumentException("File 3D kosong.")
        val lower = fileName.lowercase()

        // 1. Check magic bytes first for rock-solid format detection
        if (GlbGltfParser.isGlb(bytes)) {
            return GlbGltfParser.parseGlb(bytes, fileName)
        }

        // 2. Extension-guided + content detection
        return when {
            lower.endsWith(".glb") -> GlbGltfParser.parseGlb(bytes, fileName)
            lower.endsWith(".gltf") -> GlbGltfParser.parseGltf(bytes, fileName)
            lower.endsWith(".obj") -> ObjParser.parse(bytes, fileName)
            lower.endsWith(".stl") -> StlParser.parse(bytes, fileName)
            lower.endsWith(".ply") -> PlyParser.parse(bytes, fileName)
            else -> detectByContent(bytes, fileName)
        }
    }

    private fun detectByContent(bytes: ByteArray, fileName: String): LoadedScene {
        val head = String(bytes, 0, bytes.size.coerceAtMost(256), Charsets.UTF_8).trimStart()
        return when {
            head.startsWith("{") -> GlbGltfParser.parseGltf(bytes, fileName)
            head.startsWith("ply") -> PlyParser.parse(bytes, fileName)
            StlParser.looksLikeBinaryStl(bytes) || head.startsWith("solid ") -> StlParser.parse(bytes, fileName)
            else -> ObjParser.parse(bytes, fileName)
        }
    }
}

object ObjParser {

    private val defaultPalette = listOf(
        floatArrayOf(0.82f, 0.84f, 0.88f),
        floatArrayOf(0.92f, 0.56f, 0.30f),
        floatArrayOf(0.36f, 0.72f, 0.90f),
        floatArrayOf(0.45f, 0.80f, 0.58f),
        floatArrayOf(0.84f, 0.68f, 0.36f)
    )

    fun parse(bytes: ByteArray, fileName: String): LoadedScene {
        val text = String(bytes, Charsets.UTF_8)
        val verts = FloatList(4096)
        val normals = FloatList(4096)
        val uvs = FloatList(2048)

        data class GroupAcc(
            val name: String,
            val pos: FloatList = FloatList(2048),
            val norm: FloatList = FloatList(2048),
            val uv: FloatList = FloatList(1024),
            var hasNorm: Boolean = false,
            var hasUv: Boolean = false
        )

        val groups = ArrayList<GroupAcc>()
        var current = GroupAcc(fileName.substringBeforeLast('.').ifBlank { "Object" })

        fun flushCurrentIfNotEmpty() {
            if (current.pos.size > 0) {
                groups.add(current)
            }
        }

        val lines = text.lineSequence()
        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith('#')) continue

            when {
                line.startsWith("v ") || line.startsWith("v\t") -> {
                    val parts = line.splitWhitespace()
                    if (parts.size >= 4) {
                        verts.add(parts[1].toFloatOrNull() ?: 0f)
                        verts.add(parts[2].toFloatOrNull() ?: 0f)
                        verts.add(parts[3].toFloatOrNull() ?: 0f)
                    }
                }
                line.startsWith("vn ") || line.startsWith("vn\t") -> {
                    val parts = line.splitWhitespace()
                    if (parts.size >= 4) {
                        normals.add(parts[1].toFloatOrNull() ?: 0f)
                        normals.add(parts[2].toFloatOrNull() ?: 1f)
                        normals.add(parts[3].toFloatOrNull() ?: 0f)
                    }
                }
                line.startsWith("vt ") || line.startsWith("vt\t") -> {
                    val parts = line.splitWhitespace()
                    if (parts.size >= 3) {
                        uvs.add(parts[1].toFloatOrNull() ?: 0f)
                        uvs.add(1f - (parts[2].toFloatOrNull() ?: 0f))
                    }
                }
                line.startsWith("o ") || line.startsWith("g ") -> {
                    val newName = line.substring(2).trim().ifBlank { "Mesh_${groups.size + 1}" }
                    if (current.pos.size > 0) {
                        flushCurrentIfNotEmpty()
                        current = GroupAcc(newName)
                    } else {
                        current = GroupAcc(newName)
                    }
                }
                line.startsWith("f ") || line.startsWith("f\t") -> {
                    val parts = line.splitWhitespace()
                    val vCount = parts.size - 1
                    if (vCount < 3) continue
                    val vertTotal = verts.size / 3
                    val normTotal = normals.size / 3
                    val uvTotal = uvs.size / 2

                    val faceV = IntArray(vCount)
                    val faceVt = IntArray(vCount) { -1 }
                    val faceVn = IntArray(vCount) { -1 }

                    for (i in 0 until vCount) {
                        val token = parts[i + 1]
                        val segs = token.split('/')
                        faceV[i] = resolveObjIndex(segs[0].toIntOrNull() ?: 1, vertTotal)
                        if (segs.size > 1 && segs[1].isNotEmpty()) {
                            faceVt[i] = resolveObjIndex(segs[1].toIntOrNull() ?: 1, uvTotal)
                        }
                        if (segs.size > 2 && segs[2].isNotEmpty()) {
                            faceVn[i] = resolveObjIndex(segs[2].toIntOrNull() ?: 1, normTotal)
                        }
                    }

                    // Fan triangulate polygons (tris, quads, n-gons)
                    for (i in 1 until vCount - 1) {
                        val idxs = intArrayOf(0, i, i + 1)
                        for (k in idxs) {
                            val vi = faceV[k]
                            if (vi in 0 until vertTotal) {
                                current.pos.add(verts[vi * 3])
                                current.pos.add(verts[vi * 3 + 1])
                                current.pos.add(verts[vi * 3 + 2])
                            } else {
                                current.pos.add(0f); current.pos.add(0f); current.pos.add(0f)
                            }

                            val vni = faceVn[k]
                            if (vni in 0 until normTotal) {
                                current.hasNorm = true
                                current.norm.add(normals[vni * 3])
                                current.norm.add(normals[vni * 3 + 1])
                                current.norm.add(normals[vni * 3 + 2])
                            } else {
                                current.norm.add(0f); current.norm.add(1f); current.norm.add(0f)
                            }

                            val vti = faceVt[k]
                            if (vti in 0 until uvTotal) {
                                current.hasUv = true
                                current.uv.add(uvs[vti * 2])
                                current.uv.add(uvs[vti * 2 + 1])
                            } else {
                                current.uv.add(0f); current.uv.add(0f)
                            }
                        }
                    }
                }
            }
        }
        flushCurrentIfNotEmpty()

        if (groups.isEmpty()) {
            throw IllegalArgumentException("Tidak ditemukan vertex/face yang valid di file OBJ.")
        }

        val objects = groups.mapIndexed { idx, g ->
            val color = defaultPalette[idx % defaultPalette.size]
            val geom = GeometryBuilder.buildFromTriangleSoup(
                positions = g.pos.toFloatArray(),
                providedNormals = if (g.hasNorm) g.norm.toFloatArray() else null,
                uvs = if (g.hasUv) g.uv.toFloatArray() else null,
                uniqueVertexCount = (verts.size / 3).coerceAtLeast(1)
            )
            SceneObject(
                id = UUID.randomUUID().toString(),
                name = g.name,
                geometry = geom,
                material = MeshMaterial(
                    name = "${g.name}_Mat",
                    baseColorR = color[0],
                    baseColorG = color[1],
                    baseColorB = color[2],
                    metallic = 0.12f,
                    roughness = 0.48f
                )
            )
        }

        return LoadedScene(
            title = fileName,
            formatBadge = "OBJ",
            objects = GeometryBuilder.normalizeImportedObjects(objects)
        )
    }

    private fun resolveObjIndex(raw: Int, total: Int): Int {
        return if (raw > 0) raw - 1 else total + raw
    }
}

object StlParser {

    fun looksLikeBinaryStl(bytes: ByteArray): Boolean {
        if (bytes.size < 84) return false
        val bb = ByteBuffer.wrap(bytes, 80, 4).order(ByteOrder.LITTLE_ENDIAN)
        val triCount = bb.int.toLong() and 0xFFFFFFFFL
        val expectedSize = 84L + triCount * 50L
        return triCount > 0 && expectedSize == bytes.size.toLong()
    }

    fun parse(bytes: ByteArray, fileName: String): LoadedScene {
        val positions = if (looksLikeBinaryStl(bytes)) {
            parseBinary(bytes)
        } else {
            val ascii = parseAscii(bytes)
            if (ascii.isNotEmpty()) ascii else parseBinary(bytes)
        }

        if (positions.size < 9) {
            throw IllegalArgumentException("File STL tidak memiliki triangle yang valid.")
        }

        val geom = GeometryBuilder.buildFromTriangleSoup(
            positions = positions,
            providedNormals = null,
            uniqueVertexCount = (positions.size / 9).coerceAtLeast(1)
        )
        val obj = SceneObject(
            id = UUID.randomUUID().toString(),
            name = fileName.substringBeforeLast('.').ifBlank { "STL_Mesh" },
            geometry = geom,
            material = MeshMaterial(
                name = "STL_Print_Resin",
                baseColorR = 0.78f,
                baseColorG = 0.83f,
                baseColorB = 0.89f,
                metallic = 0.18f,
                roughness = 0.38f
            )
        )
        return LoadedScene(
            title = fileName,
            formatBadge = "STL",
            objects = GeometryBuilder.normalizeImportedObjects(listOf(obj))
        )
    }

    private fun parseBinary(bytes: ByteArray): FloatArray {
        if (bytes.size < 84) return FloatArray(0)
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        bb.position(80)
        val triCount = bb.int.coerceAtLeast(0)
        val maxTris = ((bytes.size - 84) / 50).coerceAtLeast(0)
        val count = triCount.coerceAtMost(maxTris)
        val out = FloatArray(count * 9)
        var cursor = 0
        for (i in 0 until count) {
            // Skip 3 normal floats (12 bytes), we compute accurate flat & smooth normals
            bb.position(bb.position() + 12)
            for (v in 0 until 3) {
                val x = bb.float
                val y = bb.float
                val z = bb.float
                // Convert common CAD Z-up STL to Y-up viewport convention
                out[cursor++] = x
                out[cursor++] = z
                out[cursor++] = -y
            }
            bb.position(bb.position() + 2) // attribute byte count
        }
        return out
    }

    private fun parseAscii(bytes: ByteArray): FloatArray {
        val text = String(bytes, Charsets.UTF_8)
        val out = FloatList(4096)
        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim()
            if (line.startsWith("vertex ", ignoreCase = true)) {
                val parts = line.splitWhitespace()
                if (parts.size >= 4) {
                    val x = parts[1].toFloatOrNull() ?: 0f
                    val y = parts[2].toFloatOrNull() ?: 0f
                    val z = parts[3].toFloatOrNull() ?: 0f
                    out.add(x)
                    out.add(z)
                    out.add(-y)
                }
            }
        }
        return out.toFloatArray()
    }
}

object PlyParser {

    fun parse(bytes: ByteArray, fileName: String): LoadedScene {
        val text = String(bytes, Charsets.UTF_8)
        val lines = text.lines()
        var isAscii = false
        var vertexCount = 0
        var faceCount = 0
        var headerEndLine = -1

        var inVertexElement = false
        val vertexProps = ArrayList<String>()

        for (i in lines.indices) {
            val line = lines[i].trim()
            if (line.startsWith("format ascii")) isAscii = true
            if (line.startsWith("element vertex ")) {
                vertexCount = line.splitWhitespace().getOrNull(2)?.toIntOrNull() ?: 0
                inVertexElement = true
            } else if (line.startsWith("element face ")) {
                faceCount = line.splitWhitespace().getOrNull(2)?.toIntOrNull() ?: 0
                inVertexElement = false
            } else if (line.startsWith("element ")) {
                inVertexElement = false
            } else if (inVertexElement && line.startsWith("property ")) {
                val propName = line.splitWhitespace().lastOrNull() ?: ""
                vertexProps.add(propName)
            } else if (line == "end_header") {
                headerEndLine = i
                break
            }
        }

        if (!isAscii || headerEndLine < 0 || vertexCount == 0) {
            throw IllegalArgumentException("Saat ini hanya file .PLY format ASCII yang didukung.")
        }

        val xIdx = vertexProps.indexOf("x").takeIf { it >= 0 } ?: 0
        val yIdx = vertexProps.indexOf("y").takeIf { it >= 0 } ?: 1
        val zIdx = vertexProps.indexOf("z").takeIf { it >= 0 } ?: 2
        val rIdx = vertexProps.indexOf("red")
        val gIdx = vertexProps.indexOf("green")
        val bIdx = vertexProps.indexOf("blue")
        val hasColors = rIdx >= 0 && gIdx >= 0 && bIdx >= 0

        val verts = FloatArray(vertexCount * 3)
        val vColors = if (hasColors) FloatArray(vertexCount * 4) else null

        var lineCursor = headerEndLine + 1
        for (v in 0 until vertexCount) {
            if (lineCursor >= lines.size) break
            val parts = lines[lineCursor++].trim().splitWhitespace()
            if (parts.size < 3) continue
            verts[v * 3] = parts.getOrNull(xIdx)?.toFloatOrNull() ?: 0f
            verts[v * 3 + 1] = parts.getOrNull(yIdx)?.toFloatOrNull() ?: 0f
            verts[v * 3 + 2] = parts.getOrNull(zIdx)?.toFloatOrNull() ?: 0f
            if (vColors != null) {
                val r = (parts.getOrNull(rIdx)?.toFloatOrNull() ?: 200f)
                val g = (parts.getOrNull(gIdx)?.toFloatOrNull() ?: 200f)
                val b = (parts.getOrNull(bIdx)?.toFloatOrNull() ?: 200f)
                val div = if (r > 1f || g > 1f || b > 1f) 255f else 1f
                vColors[v * 4] = (r / div).coerceIn(0f, 1f)
                vColors[v * 4 + 1] = (g / div).coerceIn(0f, 1f)
                vColors[v * 4 + 2] = (b / div).coerceIn(0f, 1f)
                vColors[v * 4 + 3] = 1f
            }
        }

        val outPos = FloatList(faceCount * 9)
        val outCol = if (vColors != null) FloatList(faceCount * 12) else null

        for (f in 0 until faceCount) {
            if (lineCursor >= lines.size) break
            val parts = lines[lineCursor++].trim().splitWhitespace()
            val n = parts.firstOrNull()?.toIntOrNull() ?: continue
            if (n < 3 || parts.size < n + 1) continue
            val faceIdx = IntArray(n) { k -> (parts[k + 1].toIntOrNull() ?: 0).coerceIn(0, vertexCount - 1) }
            for (i in 1 until n - 1) {
                val tri = intArrayOf(faceIdx[0], faceIdx[i], faceIdx[i + 1])
                for (vi in tri) {
                    outPos.add(verts[vi * 3])
                    outPos.add(verts[vi * 3 + 1])
                    outPos.add(verts[vi * 3 + 2])
                    if (outCol != null && vColors != null) {
                        outCol.add(vColors[vi * 4])
                        outCol.add(vColors[vi * 4 + 1])
                        outCol.add(vColors[vi * 4 + 2])
                        outCol.add(vColors[vi * 4 + 3])
                    }
                }
            }
        }

        if (outPos.size < 9) {
            throw IllegalArgumentException("Tidak ada face triangle pada file PLY.")
        }

        val geom = GeometryBuilder.buildFromTriangleSoup(
            positions = outPos.toFloatArray(),
            vertexColors = outCol?.toFloatArray(),
            uniqueVertexCount = vertexCount
        )
        val obj = SceneObject(
            id = UUID.randomUUID().toString(),
            name = fileName.substringBeforeLast('.').ifBlank { "PLY_Mesh" },
            geometry = geom,
            material = MeshMaterial(name = "PLY_Material")
        )
        return LoadedScene(
            title = fileName,
            formatBadge = "PLY",
            objects = GeometryBuilder.normalizeImportedObjects(listOf(obj))
        )
    }
}

object ObjExporter {
    fun exportScene(objects: List<SceneObject>): String {
        val sb = StringBuilder(4096)
        sb.appendLine("# Exported from MeshForge 3D")
        var vertexOffset = 1
        val transformed = FloatArray(3)

        for (obj in objects) {
            if (!obj.visible) continue
            val safeName = obj.name.replace(Regex("\\s+"), "_")
            sb.appendLine("o $safeName")
            val m = obj.transform.toModelMatrix()
            val pos = obj.geometry.positions
            val vCount = obj.geometry.vertexCount
            for (i in 0 until vCount) {
                Mat4.transformPoint(m, pos[i * 3], pos[i * 3 + 1], pos[i * 3 + 2], transformed, 0)
                sb.append("v ")
                    .append(transformed[0]).append(' ')
                    .append(transformed[1]).append(' ')
                    .append(transformed[2]).append('\n')
            }
            val triCount = vCount / 3
            for (t in 0 until triCount) {
                val a = vertexOffset + t * 3
                sb.append("f ").append(a).append(' ').append(a + 1).append(' ').append(a + 2).append('\n')
            }
            vertexOffset += vCount
        }
        return sb.toString()
    }
}

internal class FloatList(initialCapacity: Int = 256) {
    private var data = FloatArray(initialCapacity.coerceAtLeast(16))
    var size: Int = 0
        private set

    fun add(v: Float) {
        if (size >= data.size) {
            data = data.copyOf(data.size * 2)
        }
        data[size++] = v
    }

    operator fun get(index: Int): Float = data[index]

    fun toFloatArray(): FloatArray = data.copyOf(size)
}

internal fun String.splitWhitespace(): List<String> {
    val result = ArrayList<String>(6)
    var i = 0
    val n = length
    while (i < n) {
        while (i < n && this[i] <= ' ') i++
        if (i >= n) break
        val start = i
        while (i < n && this[i] > ' ') i++
        result.add(substring(start, i))
    }
    return result
}
