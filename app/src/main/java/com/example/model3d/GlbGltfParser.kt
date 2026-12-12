package com.example.model3d

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Base64
import java.util.UUID

/**
 * Full glTF 2.0 (.glb binary & embedded .gltf JSON) parser.
 * Supports scene graph node hierarchies (matrix & TRS), interleaved bufferViews,
 * all standard accessor types/component types, PBR metallic-roughness materials,
 * vertex colors, UVs, and embedded PNG/JPEG baseColor textures.
 */
object GlbGltfParser {

    private const val GLB_MAGIC = 0x46546C67 // "glTF" little-endian
    private const val CHUNK_JSON = 0x4E4F534A // "JSON"
    private const val CHUNK_BIN = 0x004E4942  // "BIN\0"

    private const val COMP_BYTE = 5120
    private const val COMP_UNSIGNED_BYTE = 5121
    private const val COMP_SHORT = 5122
    private const val COMP_UNSIGNED_SHORT = 5123
    private const val COMP_UNSIGNED_INT = 5125
    private const val COMP_FLOAT = 5126

    fun isGlb(bytes: ByteArray): Boolean {
        if (bytes.size < 12) return false
        val bb = ByteBuffer.wrap(bytes, 0, 12).order(ByteOrder.LITTLE_ENDIAN)
        return bb.int == GLB_MAGIC
    }

    fun parseGlb(bytes: ByteArray, fileName: String): LoadedScene {
        if (bytes.size < 20) throw IllegalArgumentException("File GLB terlalu kecil atau rusak.")
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val magic = bb.int
        if (magic != GLB_MAGIC) throw IllegalArgumentException("Header GLB tidak valid.")
        val version = bb.int
        if (version != 2) throw IllegalArgumentException("Hanya glTF/GLB versi 2.0 yang didukung (ditemukan v$version).")
        val totalLength = bb.int.coerceAtMost(bytes.size)

        var jsonText: String? = null
        var binChunk: ByteArray? = null

        while (bb.position() + 8 <= totalLength) {
            val chunkLength = bb.int
            val chunkType = bb.int
            val chunkStart = bb.position()
            if (chunkLength < 0 || chunkStart + chunkLength > bytes.size) break
            when (chunkType) {
                CHUNK_JSON -> {
                    jsonText = String(bytes, chunkStart, chunkLength, Charsets.UTF_8).trimEnd('\u0000', ' ')
                }
                CHUNK_BIN -> {
                    binChunk = bytes.copyOfRange(chunkStart, chunkStart + chunkLength)
                }
            }
            bb.position(chunkStart + chunkLength)
        }

        val rawJson = jsonText ?: throw IllegalArgumentException("Chunk JSON tidak ditemukan di dalam file GLB.")
        return parseGltfJson(rawJson, binChunk, fileName, formatBadge = "GLB")
    }

    fun parseGltf(bytes: ByteArray, fileName: String): LoadedScene {
        val rawJson = String(bytes, Charsets.UTF_8)
        return parseGltfJson(rawJson, embeddedBin = null, fileName = fileName, formatBadge = "glTF")
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseGltfJson(
        rawJson: String,
        embeddedBin: ByteArray?,
        fileName: String,
        formatBadge: String
    ): LoadedScene {
        val root = SimpleJsonParser.parseObject(rawJson)

        // 1. Resolve buffers
        val buffersJson = root.arr("buffers") ?: emptyList()
        val buffers = ArrayList<ByteArray>(buffersJson.size)
        for (i in buffersJson.indices) {
            val bObj = buffersJson[i] as? Map<String, Any?> ?: emptyMap()
            val uri = bObj.str("uri")
            val data = when {
                uri == null && i == 0 && embeddedBin != null -> embeddedBin
                uri != null && uri.startsWith("data:") -> decodeDataUri(uri)
                else -> embeddedBin ?: ByteArray(0)
            }
            buffers.add(data)
        }
        if (buffers.isEmpty() && embeddedBin != null) {
            buffers.add(embeddedBin)
        }

        val bufferViews = (root.arr("bufferViews") ?: emptyList()).mapNotNull { it as? Map<String, Any?> }
        val accessors = (root.arr("accessors") ?: emptyList()).mapNotNull { it as? Map<String, Any?> }
        val images = (root.arr("images") ?: emptyList()).mapNotNull { it as? Map<String, Any?> }
        val textures = (root.arr("textures") ?: emptyList()).mapNotNull { it as? Map<String, Any?> }
        val materialsJson = (root.arr("materials") ?: emptyList()).mapNotNull { it as? Map<String, Any?> }
        val meshesJson = (root.arr("meshes") ?: emptyList()).mapNotNull { it as? Map<String, Any?> }
        val nodesJson = (root.arr("nodes") ?: emptyList()).mapNotNull { it as? Map<String, Any?> }
        val scenesJson = (root.arr("scenes") ?: emptyList()).mapNotNull { it as? Map<String, Any?> }

        // 2. Decode embedded images
        val decodedImages = images.mapIndexed { idx, imgMap ->
            val bvIdx = imgMap.int("bufferView")
            val uri = imgMap.str("uri")
            val imgBytes = when {
                bvIdx != null && bvIdx in bufferViews.indices -> {
                    val bv = bufferViews[bvIdx]
                    val bufIdx = bv.int("buffer") ?: 0
                    val byteOffset = bv.int("byteOffset") ?: 0
                    val byteLength = bv.int("byteLength") ?: 0
                    val buf = buffers.getOrNull(bufIdx)
                    if (buf != null && byteOffset >= 0 && byteOffset + byteLength <= buf.size) {
                        buf.copyOfRange(byteOffset, byteOffset + byteLength)
                    } else null
                }
                uri != null && uri.startsWith("data:") -> decodeDataUri(uri)
                else -> null
            }
            idx to imgBytes
        }.toMap()

        // 3. Parse materials
        val materials = materialsJson.mapIndexed { idx, matMap ->
            val matName = matMap.str("name")?.takeIf { it.isNotBlank() } ?: "Material_$idx"
            val pbr = matMap.obj("pbrMetallicRoughness")
            val colorArr = pbr?.arr("baseColorFactor")
            val r = (colorArr?.getOrNull(0) as? Number)?.toFloat() ?: 0.82f
            val g = (colorArr?.getOrNull(1) as? Number)?.toFloat() ?: 0.84f
            val b = (colorArr?.getOrNull(2) as? Number)?.toFloat() ?: 0.88f
            val a = (colorArr?.getOrNull(3) as? Number)?.toFloat() ?: 1.0f
            val metallic = pbr?.float("metallicFactor") ?: 0.2f
            val roughness = pbr?.float("roughnessFactor") ?: 0.55f
            val emissiveArr = matMap.arr("emissiveFactor")
            val er = (emissiveArr?.getOrNull(0) as? Number)?.toFloat() ?: 0f
            val eg = (emissiveArr?.getOrNull(1) as? Number)?.toFloat() ?: 0f
            val eb = (emissiveArr?.getOrNull(2) as? Number)?.toFloat() ?: 0f
            val doubleSided = matMap.bool("doubleSided") ?: true

            val texIdx = pbr?.obj("baseColorTexture")?.int("index")
            val imgIdx = texIdx?.let { textures.getOrNull(it)?.int("source") }
            val texBytes = imgIdx?.let { decodedImages[it] }
            val texKey = if (texBytes != null) "${fileName}_img_${imgIdx}_${texBytes.size}" else null

            MeshMaterial(
                name = matName,
                baseColorR = r,
                baseColorG = g,
                baseColorB = b,
                baseColorA = a,
                metallic = metallic.coerceIn(0f, 1f),
                roughness = roughness.coerceIn(0.05f, 1f),
                emissiveR = er,
                emissiveG = eg,
                emissiveB = eb,
                textureBytes = texBytes,
                textureKey = texKey,
                doubleSided = doubleSided
            )
        }

        // 4. Traverse scene hierarchy to collect world-transformed SceneObjects
        val collected = ArrayList<SceneObject>()

        fun emitMesh(meshIndex: Int, nodeName: String?, worldMatrix: FloatArray) {
            val meshMap = meshesJson.getOrNull(meshIndex) ?: return
            val meshName = nodeName?.takeIf { it.isNotBlank() }
                ?: meshMap.str("name")?.takeIf { it.isNotBlank() }
                ?: "Mesh_${meshIndex + 1}"
            val primitives = (meshMap.arr("primitives") ?: emptyList()).mapNotNull { it as? Map<String, Any?> }

            for ((pIdx, prim) in primitives.withIndex()) {
                val mode = prim.int("mode") ?: 4 // 4 = TRIANGLES
                if (mode !in listOf(4, 5, 6)) continue
                val attrs = prim.obj("attributes") ?: continue
                val posAccIdx = attrs.int("POSITION") ?: continue
                val rawPos = readFloatAccessor(posAccIdx, accessors, bufferViews, buffers, expectedComponents = 3)
                    ?: continue
                val uniqueVerts = rawPos.size / 3
                if (uniqueVerts == 0) continue

                val rawNorm = attrs.int("NORMAL")?.let {
                    readFloatAccessor(it, accessors, bufferViews, buffers, expectedComponents = 3)
                }
                val rawUv = attrs.int("TEXCOORD_0")?.let {
                    readFloatAccessor(it, accessors, bufferViews, buffers, expectedComponents = 2)
                }
                val rawCol = attrs.int("COLOR_0")?.let {
                    readColorAccessor(it, accessors, bufferViews, buffers)
                }

                val rawIndices = prim.int("indices")?.let {
                    readIndexAccessor(it, accessors, bufferViews, buffers)
                } ?: IntArray(uniqueVerts) { it }

                val triIndices = triangulatePrimitive(rawIndices, mode)
                if (triIndices.size < 3) continue

                val outVertCount = triIndices.size
                val outPos = FloatArray(outVertCount * 3)
                val outNorm = if (rawNorm != null) FloatArray(outVertCount * 3) else null
                val outUv = if (rawUv != null) FloatArray(outVertCount * 2) else null
                val outCol = if (rawCol != null) FloatArray(outVertCount * 4) else null

                for (i in 0 until outVertCount) {
                    val vi = triIndices[i].coerceIn(0, uniqueVerts - 1)
                    Mat4.transformPoint(
                        worldMatrix,
                        rawPos[vi * 3],
                        rawPos[vi * 3 + 1],
                        rawPos[vi * 3 + 2],
                        outPos,
                        i * 3
                    )
                    if (outNorm != null && rawNorm != null && vi * 3 + 2 < rawNorm.size) {
                        Mat4.transformDirection(
                            worldMatrix,
                            rawNorm[vi * 3],
                            rawNorm[vi * 3 + 1],
                            rawNorm[vi * 3 + 2],
                            outNorm,
                            i * 3
                        )
                    }
                    if (outUv != null && rawUv != null && vi * 2 + 1 < rawUv.size) {
                        outUv[i * 2] = rawUv[vi * 2]
                        outUv[i * 2 + 1] = rawUv[vi * 2 + 1]
                    }
                    if (outCol != null && rawCol != null && vi * 4 + 3 < rawCol.size) {
                        outCol[i * 4] = rawCol[vi * 4]
                        outCol[i * 4 + 1] = rawCol[vi * 4 + 1]
                        outCol[i * 4 + 2] = rawCol[vi * 4 + 2]
                        outCol[i * 4 + 3] = rawCol[vi * 4 + 3]
                    }
                }

                val geometry = GeometryBuilder.buildFromTriangleSoup(
                    positions = outPos,
                    providedNormals = outNorm,
                    uvs = outUv,
                    vertexColors = outCol,
                    uniqueVertexCount = uniqueVerts
                )
                val matIdx = prim.int("material")
                val material = if (matIdx != null && matIdx in materials.indices) {
                    materials[matIdx]
                } else {
                    MeshMaterial(name = "Material")
                }
                val partName = if (primitives.size > 1) "${meshName}_${pIdx + 1}" else meshName
                collected.add(
                    SceneObject(
                        id = UUID.randomUUID().toString(),
                        name = partName,
                        geometry = geometry,
                        material = material
                    )
                )
            }
        }

        fun visitNode(nodeIdx: Int, parentMatrix: FloatArray, depth: Int) {
            if (depth > 64 || nodeIdx !in nodesJson.indices) return
            val node = nodesJson[nodeIdx]
            val localMatrix = parseNodeMatrix(node)
            val worldMatrix = Mat4.multiply(parentMatrix, localMatrix)
            val meshIdx = node.int("mesh")
            if (meshIdx != null) {
                emitMesh(meshIdx, node.str("name"), worldMatrix)
            }
            val children = node.arr("children")
            if (children != null) {
                for (child in children) {
                    val cIdx = (child as? Number)?.toInt() ?: continue
                    visitNode(cIdx, worldMatrix, depth + 1)
                }
            }
        }

        val defaultSceneIdx = root.int("scene") ?: 0
        val sceneRootNodes = scenesJson.getOrNull(defaultSceneIdx)?.arr("nodes")
            ?.mapNotNull { (it as? Number)?.toInt() }

        if (!sceneRootNodes.isNullOrEmpty()) {
            for (nIdx in sceneRootNodes) {
                visitNode(nIdx, Mat4.identity(), 0)
            }
        } else if (nodesJson.isNotEmpty()) {
            // Fallback: traverse all nodes that aren't referenced as children
            val childSet = HashSet<Int>()
            for (n in nodesJson) {
                n.arr("children")?.forEach { (it as? Number)?.toInt()?.let(childSet::add) }
            }
            for (i in nodesJson.indices) {
                if (i !in childSet) visitNode(i, Mat4.identity(), 0)
            }
        } else {
            // Direct mesh dump fallback
            for (i in meshesJson.indices) {
                emitMesh(i, null, Mat4.identity())
            }
        }

        if (collected.isEmpty()) {
            throw IllegalArgumentException(
                "Tidak ada geometri 3D terbaca. Jika file memakai kompresi Draco atau buffer eksternal .bin terpisah, coba ekspor ulang sebagai .GLB standar."
            )
        }

        val normalized = GeometryBuilder.normalizeImportedObjects(collected)
        return LoadedScene(
            title = fileName,
            formatBadge = formatBadge,
            objects = normalized
        )
    }

    private fun parseNodeMatrix(node: Map<String, Any?>): FloatArray {
        val matArr = node.arr("matrix")
        if (matArr != null && matArr.size == 16) {
            return FloatArray(16) { idx -> (matArr[idx] as? Number)?.toFloat() ?: 0f }
        }
        val tArr = node.arr("translation")
        val rArr = node.arr("rotation")
        val sArr = node.arr("scale")

        val t = if (tArr != null && tArr.size >= 3) {
            Mat4.translation(
                (tArr[0] as Number).toFloat(),
                (tArr[1] as Number).toFloat(),
                (tArr[2] as Number).toFloat()
            )
        } else Mat4.identity()

        val r = if (rArr != null && rArr.size >= 4) {
            Mat4.fromQuaternion(
                (rArr[0] as Number).toFloat(),
                (rArr[1] as Number).toFloat(),
                (rArr[2] as Number).toFloat(),
                (rArr[3] as Number).toFloat()
            )
        } else Mat4.identity()

        val s = if (sArr != null && sArr.size >= 3) {
            Mat4.scale(
                (sArr[0] as Number).toFloat(),
                (sArr[1] as Number).toFloat(),
                (sArr[2] as Number).toFloat()
            )
        } else Mat4.identity()

        return Mat4.multiply(t, Mat4.multiply(r, s))
    }

    private fun triangulatePrimitive(indices: IntArray, mode: Int): IntArray {
        return when (mode) {
            4 -> { // TRIANGLES
                val count = (indices.size / 3) * 3
                if (count == indices.size) indices else indices.copyOf(count)
            }
            5 -> { // TRIANGLE_STRIP
                if (indices.size < 3) return IntArray(0)
                val triCount = indices.size - 2
                val out = IntArray(triCount * 3)
                for (i in 0 until triCount) {
                    if (i % 2 == 0) {
                        out[i * 3] = indices[i]
                        out[i * 3 + 1] = indices[i + 1]
                        out[i * 3 + 2] = indices[i + 2]
                    } else {
                        out[i * 3] = indices[i]
                        out[i * 3 + 1] = indices[i + 2]
                        out[i * 3 + 2] = indices[i + 1]
                    }
                }
                out
            }
            6 -> { // TRIANGLE_FAN
                if (indices.size < 3) return IntArray(0)
                val triCount = indices.size - 2
                val out = IntArray(triCount * 3)
                for (i in 0 until triCount) {
                    out[i * 3] = indices[0]
                    out[i * 3 + 1] = indices[i + 1]
                    out[i * 3 + 2] = indices[i + 2]
                }
                out
            }
            else -> IntArray(0)
        }
    }

    private fun componentSize(compType: Int): Int = when (compType) {
        COMP_BYTE, COMP_UNSIGNED_BYTE -> 1
        COMP_SHORT, COMP_UNSIGNED_SHORT -> 2
        COMP_UNSIGNED_INT, COMP_FLOAT -> 4
        else -> 4
    }

    private fun numComponentsForType(typeStr: String): Int = when (typeStr) {
        "SCALAR" -> 1
        "VEC2" -> 2
        "VEC3" -> 3
        "VEC4", "MAT2" -> 4
        "MAT3" -> 9
        "MAT4" -> 16
        else -> 1
    }

    private fun readIndexAccessor(
        accIdx: Int,
        accessors: List<Map<String, Any?>>,
        bufferViews: List<Map<String, Any?>>,
        buffers: List<ByteArray>
    ): IntArray? {
        val acc = accessors.getOrNull(accIdx) ?: return null
        val bvIdx = acc.int("bufferView") ?: return null
        val bv = bufferViews.getOrNull(bvIdx) ?: return null
        val buf = buffers.getOrNull(bv.int("buffer") ?: 0) ?: return null
        val count = acc.int("count") ?: return null
        val compType = acc.int("componentType") ?: return null
        val compBytes = componentSize(compType)
        val stride = bv.int("byteStride")?.takeIf { it > 0 } ?: compBytes
        val baseOffset = (bv.int("byteOffset") ?: 0) + (acc.int("byteOffset") ?: 0)

        val bb = ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN)
        val out = IntArray(count)
        for (i in 0 until count) {
            val offset = baseOffset + i * stride
            if (offset + compBytes > buf.size) break
            out[i] = when (compType) {
                COMP_UNSIGNED_BYTE -> buf[offset].toInt() and 0xFF
                COMP_UNSIGNED_SHORT -> bb.getShort(offset).toInt() and 0xFFFF
                COMP_UNSIGNED_INT -> bb.getInt(offset)
                else -> bb.getShort(offset).toInt() and 0xFFFF
            }
        }
        return out
    }

    private fun readFloatAccessor(
        accIdx: Int,
        accessors: List<Map<String, Any?>>,
        bufferViews: List<Map<String, Any?>>,
        buffers: List<ByteArray>,
        expectedComponents: Int
    ): FloatArray? {
        val acc = accessors.getOrNull(accIdx) ?: return null
        val bvIdx = acc.int("bufferView") ?: return null
        val bv = bufferViews.getOrNull(bvIdx) ?: return null
        val buf = buffers.getOrNull(bv.int("buffer") ?: 0) ?: return null
        val count = acc.int("count") ?: return null
        val compType = acc.int("componentType") ?: COMP_FLOAT
        val normalized = acc.bool("normalized") ?: false
        val actualComp = numComponentsForType(acc.str("type") ?: "VEC3")
        val compBytes = componentSize(compType)
        val stride = bv.int("byteStride")?.takeIf { it > 0 } ?: (actualComp * compBytes)
        val baseOffset = (bv.int("byteOffset") ?: 0) + (acc.int("byteOffset") ?: 0)

        val bb = ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN)
        val out = FloatArray(count * expectedComponents)
        val copyComp = actualComp.coerceAtMost(expectedComponents)

        for (i in 0 until count) {
            val elemOffset = baseOffset + i * stride
            if (elemOffset + copyComp * compBytes > buf.size) break
            for (c in 0 until copyComp) {
                val off = elemOffset + c * compBytes
                out[i * expectedComponents + c] = readNormalizedFloat(buf, bb, off, compType, normalized)
            }
        }
        return out
    }

    private fun readColorAccessor(
        accIdx: Int,
        accessors: List<Map<String, Any?>>,
        bufferViews: List<Map<String, Any?>>,
        buffers: List<ByteArray>
    ): FloatArray? {
        val acc = accessors.getOrNull(accIdx) ?: return null
        val bvIdx = acc.int("bufferView") ?: return null
        val bv = bufferViews.getOrNull(bvIdx) ?: return null
        val buf = buffers.getOrNull(bv.int("buffer") ?: 0) ?: return null
        val count = acc.int("count") ?: return null
        val compType = acc.int("componentType") ?: COMP_FLOAT
        val actualComp = numComponentsForType(acc.str("type") ?: "VEC4")
        val normalized = (acc.bool("normalized") ?: false) || compType != COMP_FLOAT
        val compBytes = componentSize(compType)
        val stride = bv.int("byteStride")?.takeIf { it > 0 } ?: (actualComp * compBytes)
        val baseOffset = (bv.int("byteOffset") ?: 0) + (acc.int("byteOffset") ?: 0)

        val bb = ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN)
        val out = FloatArray(count * 4)
        for (i in 0 until count) {
            val elemOffset = baseOffset + i * stride
            if (elemOffset + actualComp * compBytes > buf.size) break
            out[i * 4] = readNormalizedFloat(buf, bb, elemOffset, compType, normalized)
            out[i * 4 + 1] = if (actualComp > 1) readNormalizedFloat(buf, bb, elemOffset + compBytes, compType, normalized) else 1f
            out[i * 4 + 2] = if (actualComp > 2) readNormalizedFloat(buf, bb, elemOffset + compBytes * 2, compType, normalized) else 1f
            out[i * 4 + 3] = if (actualComp > 3) readNormalizedFloat(buf, bb, elemOffset + compBytes * 3, compType, normalized) else 1f
        }
        return out
    }

    private fun readNormalizedFloat(
        buf: ByteArray,
        bb: ByteBuffer,
        offset: Int,
        compType: Int,
        normalized: Boolean
    ): Float = when (compType) {
        COMP_FLOAT -> bb.getFloat(offset)
        COMP_UNSIGNED_BYTE -> {
            val v = (buf[offset].toInt() and 0xFF).toFloat()
            if (normalized) v / 255f else v
        }
        COMP_BYTE -> {
            val v = buf[offset].toFloat()
            if (normalized) (v / 127f).coerceAtLeast(-1f) else v
        }
        COMP_UNSIGNED_SHORT -> {
            val v = (bb.getShort(offset).toInt() and 0xFFFF).toFloat()
            if (normalized) v / 65535f else v
        }
        COMP_SHORT -> {
            val v = bb.getShort(offset).toFloat()
            if (normalized) (v / 32767f).coerceAtLeast(-1f) else v
        }
        COMP_UNSIGNED_INT -> bb.getInt(offset).toFloat()
        else -> 0f
    }

    private fun decodeDataUri(uri: String): ByteArray {
        val commaIdx = uri.indexOf(',')
        if (commaIdx < 0) return ByteArray(0)
        val payload = uri.substring(commaIdx + 1)
        return try {
            Base64.getMimeDecoder().decode(payload)
        } catch (_: Throwable) {
            android.util.Base64.decode(payload, android.util.Base64.DEFAULT)
        }
    }
}
