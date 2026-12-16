package com.example

import com.example.model3d.ExplodeCalculator
import com.example.model3d.ExplodeMode
import com.example.model3d.GeometryBuilder
import com.example.model3d.MeshSplitter
import com.example.model3d.ModelLoader
import com.example.model3d.ObjExporter
import com.example.model3d.PrimitiveType
import com.example.model3d.ProceduralMeshFactory
import com.example.model3d.SceneObject
import com.example.model3d.ShowcasePreset
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelParsersUnitTest {

    @Test
    fun parseBinaryGlb_extractsMeshAndMaterial() {
        // Build a minimal spec-compliant binary glTF 2.0 (.glb) with 1 triangle + PBR material
        val binBuf = ByteBuffer.allocate(3 * 3 * 4 + 3 * 2 + 2).order(ByteOrder.LITTLE_ENDIAN)
        // 3 vertices (VEC3 FLOAT)
        binBuf.putFloat(0f); binBuf.putFloat(0f); binBuf.putFloat(0f)
        binBuf.putFloat(2f); binBuf.putFloat(0f); binBuf.putFloat(0f)
        binBuf.putFloat(1f); binBuf.putFloat(2f); binBuf.putFloat(0f)
        // 3 indices (SCALAR UNSIGNED_SHORT)
        binBuf.putShort(0); binBuf.putShort(1); binBuf.putShort(2)
        // pad to 4-byte boundary
        binBuf.putShort(0)
        val binBytes = binBuf.array()

        val jsonStr = """
            {
              "asset": {"version": "2.0"},
              "scene": 0,
              "scenes": [{"nodes": [0]}],
              "nodes": [{"name": "TriNode", "mesh": 0, "translation": [0.0, 1.0, 0.0]}],
              "meshes": [{
                "name": "TriMesh",
                "primitives": [{
                  "attributes": {"POSITION": 0},
                  "indices": 1,
                  "material": 0
                }]
              }],
              "materials": [{
                "name": "OrangeMat",
                "pbrMetallicRoughness": {
                  "baseColorFactor": [0.95, 0.45, 0.15, 1.0],
                  "metallicFactor": 0.4,
                  "roughnessFactor": 0.3
                }
              }],
              "buffers": [{"byteLength": ${binBytes.size}}],
              "bufferViews": [
                {"buffer": 0, "byteOffset": 0, "byteLength": 36},
                {"buffer": 0, "byteOffset": 36, "byteLength": 6}
              ],
              "accessors": [
                {"bufferView": 0, "componentType": 5126, "count": 3, "type": "VEC3"},
                {"bufferView": 1, "componentType": 5123, "count": 3, "type": "SCALAR"}
              ]
            }
        """.trimIndent()
        val jsonRaw = jsonStr.toByteArray(Charsets.UTF_8)
        val jsonPad = (4 - (jsonRaw.size % 4)) % 4
        val jsonChunk = jsonRaw + ByteArray(jsonPad) { ' '.code.toByte() }

        val totalLen = 12 + 8 + jsonChunk.size + 8 + binBytes.size
        val out = ByteArrayOutputStream(totalLen)
        fun writeIntLE(v: Int) {
            val b = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).array()
            out.write(b)
        }
        writeIntLE(0x46546C67) // "glTF"
        writeIntLE(2)
        writeIntLE(totalLen)
        writeIntLE(jsonChunk.size)
        writeIntLE(0x4E4F534A) // "JSON"
        out.write(jsonChunk)
        writeIntLE(binBytes.size)
        writeIntLE(0x004E4942) // "BIN\0"
        out.write(binBytes)

        val scene = ModelLoader.load(out.toByteArray(), "sample_mesh.glb")
        assertEquals("GLB", scene.formatBadge)
        assertEquals(1, scene.objects.size)
        val obj = scene.objects.first()
        assertEquals("TriNode", obj.name)
        assertEquals(1, obj.geometry.triangleCount)
        assertEquals("OrangeMat", obj.material.name)
        assertEquals(0.95f, obj.material.baseColorR, 0.01f)
    }

    @Test
    fun parseObjAndRoundTripExport_worksForQuads() {
        val objText = """
            o QuadPart
            v 0 0 0
            v 1 0 0
            v 1 1 0
            v 0 1 0
            f 1 2 3 4
        """.trimIndent()
        val loaded = ModelLoader.load(objText.toByteArray(), "quad.obj")
        assertEquals("OBJ", loaded.formatBadge)
        assertEquals(1, loaded.objects.size)
        assertEquals(2, loaded.objects[0].geometry.triangleCount)

        val exported = ObjExporter.exportScene(loaded.objects)
        val reloaded = ModelLoader.load(exported.toByteArray(), "reloaded.obj")
        assertEquals(2, reloaded.objects[0].geometry.triangleCount)
    }

    @Test
    fun parseBinaryStl_parsesTriangleCount() {
        val bb = ByteBuffer.allocate(84 + 50).order(ByteOrder.LITTLE_ENDIAN)
        bb.position(80)
        bb.putInt(1) // 1 triangle
        // normal
        bb.putFloat(0f); bb.putFloat(0f); bb.putFloat(1f)
        // 3 vertices
        bb.putFloat(0f); bb.putFloat(0f); bb.putFloat(0f)
        bb.putFloat(1f); bb.putFloat(0f); bb.putFloat(0f)
        bb.putFloat(0f); bb.putFloat(1f); bb.putFloat(0f)
        bb.putShort(0)

        val scene = ModelLoader.load(bb.array(), "part.stl")
        assertEquals("STL", scene.formatBadge)
        assertEquals(1, scene.objects.size)
        assertEquals(1, scene.objects[0].geometry.triangleCount)
    }

    @Test
    fun parseAsciiPly_parsesVerticesAndColors() {
        val ply = """
            ply
            format ascii 1.0
            element vertex 3
            property float x
            property float y
            property float z
            property uchar red
            property uchar green
            property uchar blue
            element face 1
            property list uchar int vertex_indices
            end_header
            0 0 0 255 0 0
            1 0 0 0 255 0
            0 1 0 0 0 255
            3 0 1 2
        """.trimIndent()
        val scene = ModelLoader.load(ply.toByteArray(), "scan.ply")
        assertEquals("PLY", scene.formatBadge)
        assertEquals(1, scene.objects.size)
        assertEquals(1, scene.objects[0].geometry.triangleCount)
        assertTrue(scene.objects[0].geometry.vertexColors != null)
    }

    @Test
    fun proceduralFactory_generatesValidNonEmptyMeshes() {
        for (preset in ShowcasePreset.entries) {
            val scene = ProceduralMeshFactory.createShowcase(preset)
            assertTrue("Preset ${preset.name} should have objects", scene.objects.isNotEmpty())
            assertTrue("Preset ${preset.name} should have triangles", scene.objects.sumOf { it.geometry.triangleCount } > 0)
        }
        for (prim in PrimitiveType.entries) {
            val obj = ProceduralMeshFactory.createPrimitive(prim)
            assertTrue("Primitive ${prim.name} should have triangles", obj.geometry.triangleCount > 0)
        }
    }

    @Test
    fun explodeCalculator_computesDistinctOffsetsForMultiPartEngine() {
        val engine = ProceduralMeshFactory.createShowcase(ShowcasePreset.TURBO_ENGINE)
        assertEquals(8, engine.objects.size)
        for (mode in ExplodeMode.entries) {
            val offsets = ExplodeCalculator.computeOffsets(engine.objects, explodeAmount = 0.75f, mode = mode)
            assertEquals(8, offsets.size)
            assertTrue(offsets.values.any { v -> kotlin.math.abs(v[0]) + kotlin.math.abs(v[1]) + kotlin.math.abs(v[2]) > 0.2f })
        }
    }

    @Test
    fun meshSplitter_separatesLoosePartsAndSpatialChunks() {
        // Two disconnected triangles merged into a single SceneObject
        val twoIslands = floatArrayOf(
            0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f, 0f,
            5f, 0f, 0f, 6f, 0f, 0f, 5f, 1f, 0f
        )
        val merged = SceneObject(
            id = "merged",
            name = "MergedMesh",
            geometry = GeometryBuilder.buildFromTriangleSoup(twoIslands)
        )
        val loose = MeshSplitter.splitLooseParts(merged)
        assertEquals(2, loose.size)

        // Single watertight cube -> spatial split produces multiple parts
        val cube = ProceduralMeshFactory.createPrimitive(PrimitiveType.CUBE)
        val chunks = MeshSplitter.splitSpatialChunks(cube)
        assertTrue("Watertight cube should split into multiple chunks", chunks.size >= 2)
    }
}
