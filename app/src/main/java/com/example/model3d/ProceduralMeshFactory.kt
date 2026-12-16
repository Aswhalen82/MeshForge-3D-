package com.example.model3d

import java.util.UUID
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class PrimitiveType(val label: String) {
    CUBE("Cube"),
    UV_SPHERE("UV Sphere"),
    ICOSPHERE("Icosphere"),
    TORUS("Torus"),
    CYLINDER("Cylinder"),
    CONE("Cone"),
    CRYSTAL("Crystal"),
    PLANE("Plane")
}

enum class ShowcasePreset(val title: String, val subtitle: String) {
    TURBO_ENGINE("Turbo Engine", "Mesin turbin 8 bagian siap bongkar"),
    LOW_POLY_ROCKET("Studio Rocket", "Roket multi-objek 7 bagian"),
    CRYSTAL_CLUSTER("Crystal Cluster", "Gugus kristal kuarsa berwarna"),
    MECHANICAL_GEAR("Precision Gear", "Roda gigi 12-gigi mekanis"),
    TORUS_KNOT("Torus Knot", "Kurva simpul (3,2) matematis"),
    DEFAULT_CUBE("Default Cube", "Kubus studio ikonik Blender")
}

/**
 * Generates clean procedural 3D meshes (Blender primitives + multi-part showcase scenes).
 */
object ProceduralMeshFactory {

    fun createPrimitive(type: PrimitiveType, offset: Float = 0f): SceneObject {
        val geom = when (type) {
            PrimitiveType.CUBE -> buildCube(1.4f)
            PrimitiveType.UV_SPHERE -> buildUvSphere(0.9f, 28, 18)
            PrimitiveType.ICOSPHERE -> buildIcosphere(0.95f, subdivisions = 2)
            PrimitiveType.TORUS -> buildTorus(majorR = 0.85f, minorR = 0.30f, majorSeg = 36, minorSeg = 20)
            PrimitiveType.CYLINDER -> buildCylinder(radius = 0.72f, height = 1.6f, segments = 28)
            PrimitiveType.CONE -> buildCone(radius = 0.85f, height = 1.65f, segments = 28)
            PrimitiveType.CRYSTAL -> buildCrystal(radius = 0.62f, height = 1.85f, sides = 6)
            PrimitiveType.PLANE -> buildPlane(size = 3.2f, divisions = 8)
        }
        val color = when (type) {
            PrimitiveType.CUBE -> floatArrayOf(0.84f, 0.85f, 0.88f)
            PrimitiveType.UV_SPHERE -> floatArrayOf(0.38f, 0.76f, 0.94f)
            PrimitiveType.ICOSPHERE -> floatArrayOf(0.95f, 0.54f, 0.26f)
            PrimitiveType.TORUS -> floatArrayOf(0.86f, 0.68f, 0.34f)
            PrimitiveType.CYLINDER -> floatArrayOf(0.46f, 0.82f, 0.64f)
            PrimitiveType.CONE -> floatArrayOf(0.90f, 0.42f, 0.48f)
            PrimitiveType.CRYSTAL -> floatArrayOf(0.55f, 0.88f, 0.96f)
            PrimitiveType.PLANE -> floatArrayOf(0.52f, 0.56f, 0.64f)
        }
        return SceneObject(
            id = UUID.randomUUID().toString(),
            name = type.label,
            geometry = geom,
            material = MeshMaterial(
                name = "${type.label}_Mat",
                baseColorR = color[0],
                baseColorG = color[1],
                baseColorB = color[2],
                metallic = if (type == PrimitiveType.TORUS || type == PrimitiveType.CRYSTAL) 0.45f else 0.12f,
                roughness = if (type == PrimitiveType.CRYSTAL) 0.18f else 0.42f
            ),
            transform = MeshTransform(posX = offset, posY = 0f, posZ = 0f)
        )
    }

    fun createShowcase(preset: ShowcasePreset): LoadedScene {
        val objects = when (preset) {
            ShowcasePreset.DEFAULT_CUBE -> listOf(
                SceneObject(
                    id = UUID.randomUUID().toString(),
                    name = "Cube",
                    geometry = buildCube(1.5f),
                    material = MeshMaterial(
                        name = "Principled_BSDF",
                        baseColorR = 0.82f,
                        baseColorG = 0.84f,
                        baseColorB = 0.88f,
                        metallic = 0.10f,
                        roughness = 0.42f
                    )
                )
            )
            ShowcasePreset.TORUS_KNOT -> listOf(
                SceneObject(
                    id = UUID.randomUUID().toString(),
                    name = "TorusKnot_3_2",
                    geometry = buildTorusKnot(p = 2, q = 3, tubeRadius = 0.24f, tubularSegments = 112, radialSegments = 16),
                    material = MeshMaterial(
                        name = "Anodized_Amber",
                        baseColorR = 0.96f,
                        baseColorG = 0.55f,
                        baseColorB = 0.24f,
                        metallic = 0.65f,
                        roughness = 0.24f
                    )
                )
            )
            ShowcasePreset.LOW_POLY_ROCKET -> buildRocketScene()
            ShowcasePreset.MECHANICAL_GEAR -> listOf(
                SceneObject(
                    id = UUID.randomUUID().toString(),
                    name = "Gear_12T",
                    geometry = buildGear(teeth = 12, innerR = 0.34f, rootR = 0.86f, tipR = 1.12f, thickness = 0.36f),
                    material = MeshMaterial(
                        name = "Machined_Steel",
                        baseColorR = 0.72f,
                        baseColorG = 0.78f,
                        baseColorB = 0.86f,
                        metallic = 0.78f,
                        roughness = 0.26f
                    )
                ),
                SceneObject(
                    id = UUID.randomUUID().toString(),
                    name = "Drive_Shaft",
                    geometry = buildCylinder(radius = 0.26f, height = 1.1f, segments = 24),
                    material = MeshMaterial(
                        name = "Copper_Core",
                        baseColorR = 0.90f,
                        baseColorG = 0.50f,
                        baseColorB = 0.28f,
                        metallic = 0.72f,
                        roughness = 0.30f
                    ),
                    transform = MeshTransform(posY = 0f, rotX = 90f, posZ = -0.55f)
                )
            )
            ShowcasePreset.CRYSTAL_CLUSTER -> buildCrystalCluster()
            ShowcasePreset.TURBO_ENGINE -> buildTurboEngineScene()
        }
        return LoadedScene(
            title = preset.title,
            formatBadge = "STUDIO",
            objects = objects
        )
    }

    private fun buildRocketScene(): List<SceneObject> {
        val fuselage = SceneObject(
            id = UUID.randomUUID().toString(),
            name = "Fuselage",
            geometry = buildCylinder(radius = 0.44f, height = 1.45f, segments = 24),
            material = MeshMaterial("Hull_White", 0.90f, 0.92f, 0.95f, metallic = 0.22f, roughness = 0.32f),
            transform = MeshTransform(posY = 0.38f)
        )
        val nose = SceneObject(
            id = UUID.randomUUID().toString(),
            name = "Nose_Cone",
            geometry = buildCone(radius = 0.44f, height = 0.82f, segments = 24),
            material = MeshMaterial("Nose_Orange", 0.96f, 0.46f, 0.18f, metallic = 0.25f, roughness = 0.34f),
            transform = MeshTransform(posY = 1.83f)
        )
        val nozzle = SceneObject(
            id = UUID.randomUUID().toString(),
            name = "Thruster_Nozzle",
            geometry = buildCone(radius = 0.34f, height = 0.42f, segments = 20),
            material = MeshMaterial("Carbon_Nozzle", 0.24f, 0.26f, 0.30f, metallic = 0.80f, roughness = 0.36f),
            transform = MeshTransform(posY = 0.0f)
        )
        val window = SceneObject(
            id = UUID.randomUUID().toString(),
            name = "Cockpit_Window",
            geometry = buildUvSphere(radius = 0.20f, slices = 20, stacks = 14),
            material = MeshMaterial("Glass_Cyan", 0.26f, 0.78f, 0.98f, metallic = 0.65f, roughness = 0.12f),
            transform = MeshTransform(posY = 1.15f, posZ = 0.36f, scaleZ = 0.55f)
        )
        val fins = (0..2).map { i ->
            val angle = i * 120f
            SceneObject(
                id = UUID.randomUUID().toString(),
                name = "Stabilizer_Fin_${i + 1}",
                geometry = buildCube(0.55f),
                material = MeshMaterial("Fin_Orange", 0.94f, 0.44f, 0.18f, metallic = 0.20f, roughness = 0.38f),
                transform = MeshTransform(
                    posX = sin(Math.toRadians(angle.toDouble())).toFloat() * 0.46f,
                    posY = 0.24f,
                    posZ = cos(Math.toRadians(angle.toDouble())).toFloat() * 0.46f,
                    rotY = angle,
                    scaleX = 0.16f,
                    scaleY = 1.15f,
                    scaleZ = 0.75f
                )
            )
        }
        return listOf(fuselage, nose, nozzle, window) + fins
    }

    private fun buildCrystalCluster(): List<SceneObject> {
        val base = SceneObject(
            id = UUID.randomUUID().toString(),
            name = "Basalt_Base",
            geometry = buildIcosphere(radius = 0.88f, subdivisions = 1),
            material = MeshMaterial("Basalt_Rock", 0.26f, 0.28f, 0.33f, metallic = 0.08f, roughness = 0.78f),
            transform = MeshTransform(posY = -0.35f, scaleX = 1.35f, scaleY = 0.52f, scaleZ = 1.25f)
        )
        val mainCrystal = SceneObject(
            id = UUID.randomUUID().toString(),
            name = "Quartz_Prime",
            geometry = buildCrystal(radius = 0.38f, height = 2.05f, sides = 6),
            material = MeshMaterial("Cyan_Quartz", 0.30f, 0.82f, 0.96f, metallic = 0.42f, roughness = 0.16f, emissiveB = 0.16f),
            transform = MeshTransform(posY = 0.18f, rotZ = -6f, rotX = 4f)
        )
        val leftCrystal = SceneObject(
            id = UUID.randomUUID().toString(),
            name = "Amber_Shard",
            geometry = buildCrystal(radius = 0.28f, height = 1.45f, sides = 6),
            material = MeshMaterial("Amber_Quartz", 0.96f, 0.58f, 0.24f, metallic = 0.40f, roughness = 0.18f, emissiveR = 0.14f),
            transform = MeshTransform(posX = -0.46f, posY = 0.15f, posZ = 0.18f, rotZ = 24f, rotX = 10f)
        )
        val rightCrystal = SceneObject(
            id = UUID.randomUUID().toString(),
            name = "Emerald_Shard",
            geometry = buildCrystal(radius = 0.26f, height = 1.32f, sides = 6),
            material = MeshMaterial("Jade_Quartz", 0.36f, 0.88f, 0.66f, metallic = 0.38f, roughness = 0.18f, emissiveG = 0.12f),
            transform = MeshTransform(posX = 0.44f, posY = 0.12f, posZ = -0.22f, rotZ = -22f, rotX = -14f)
        )
        return listOf(base, mainCrystal, leftCrystal, rightCrystal)
    }

    private fun buildTurboEngineScene(): List<SceneObject> {
        // 8-part layered turbine engine crafted for exploded disassembly & cutaway inspection
        val coreShaft = SceneObject(
            id = UUID.randomUUID().toString(),
            name = "Poros_Inti",
            geometry = buildCylinder(radius = 0.20f, height = 2.05f, segments = 24),
            material = MeshMaterial("Titanium_Shaft", 0.90f, 0.56f, 0.24f, metallic = 0.80f, roughness = 0.22f),
            transform = MeshTransform(posY = 1.05f, posZ = -1.02f, rotX = 90f)
        )
        val frontSpinner = SceneObject(
            id = UUID.randomUUID().toString(),
            name = "Kerucut_Rotor",
            geometry = buildCone(radius = 0.34f, height = 0.58f, segments = 24),
            material = MeshMaterial("Spinner_Orange", 0.96f, 0.48f, 0.17f, metallic = 0.45f, roughness = 0.26f),
            transform = MeshTransform(posY = 1.05f, posZ = 0.85f, rotX = 90f)
        )
        val fanGear = SceneObject(
            id = UUID.randomUUID().toString(),
            name = "Bilah_Turbin",
            geometry = buildGear(teeth = 12, innerR = 0.24f, rootR = 0.58f, tipR = 0.82f, thickness = 0.22f),
            material = MeshMaterial("Alloy_Blades", 0.76f, 0.83f, 0.92f, metallic = 0.82f, roughness = 0.22f),
            transform = MeshTransform(posY = -0.12f, posZ = 0.58f)
        )
        val intakeRing = SceneObject(
            id = UUID.randomUUID().toString(),
            name = "Cincin_Intake",
            geometry = buildTorus(majorR = 0.84f, minorR = 0.14f, majorSeg = 36, minorSeg = 18),
            material = MeshMaterial("Intake_Steel", 0.86f, 0.88f, 0.92f, metallic = 0.65f, roughness = 0.26f),
            transform = MeshTransform(posY = 1.05f, posZ = 0.88f, rotX = 90f)
        )
        val midCasingTop = SceneObject(
            id = UUID.randomUUID().toString(),
            name = "Casing_Atas",
            geometry = buildCube(1.25f),
            material = MeshMaterial("Shell_Dark", 0.26f, 0.30f, 0.36f, metallic = 0.55f, roughness = 0.36f),
            transform = MeshTransform(posY = 1.48f, posZ = 0.0f, scaleX = 1.25f, scaleY = 0.34f, scaleZ = 1.15f)
        )
        val midCasingBottom = SceneObject(
            id = UUID.randomUUID().toString(),
            name = "Casing_Bawah",
            geometry = buildCube(1.25f),
            material = MeshMaterial("Shell_Dark", 0.26f, 0.30f, 0.36f, metallic = 0.55f, roughness = 0.36f),
            transform = MeshTransform(posY = 0.20f, posZ = 0.0f, scaleX = 1.25f, scaleY = 0.34f, scaleZ = 1.15f)
        )
        val coolingRing = SceneObject(
            id = UUID.randomUUID().toString(),
            name = "Cincin_Pendingin",
            geometry = buildTorus(majorR = 0.78f, minorR = 0.11f, majorSeg = 32, minorSeg = 16),
            material = MeshMaterial("Cyan_Coil", 0.26f, 0.76f, 0.96f, metallic = 0.55f, roughness = 0.20f, emissiveB = 0.14f),
            transform = MeshTransform(posY = 1.05f, posZ = -0.18f, rotX = 90f)
        )
        val exhaustNozzle = SceneObject(
            id = UUID.randomUUID().toString(),
            name = "Nozel_Buang",
            geometry = buildCone(radius = 0.64f, height = 0.72f, segments = 28),
            material = MeshMaterial("Exhaust_Carbon", 0.34f, 0.38f, 0.44f, metallic = 0.78f, roughness = 0.32f),
            transform = MeshTransform(posY = 1.05f, posZ = -0.62f, rotX = -90f)
        )
        return listOf(
            coreShaft,
            frontSpinner,
            fanGear,
            intakeRing,
            midCasingTop,
            midCasingBottom,
            coolingRing,
            exhaustNozzle
        )
    }

    fun buildCube(size: Float): MeshGeometry {
        val h = size * 0.5f
        val pos = FloatList(108)
        val uv = FloatList(72)

        fun addQuad(
            ax: Float, ay: Float, az: Float,
            bx: Float, by: Float, bz: Float,
            cx: Float, cy: Float, cz: Float,
            dx: Float, dy: Float, dz: Float
        ) {
            pos.add(ax); pos.add(ay); pos.add(az); uv.add(0f); uv.add(1f)
            pos.add(bx); pos.add(by); pos.add(bz); uv.add(1f); uv.add(1f)
            pos.add(cx); pos.add(cy); pos.add(cz); uv.add(1f); uv.add(0f)

            pos.add(ax); pos.add(ay); pos.add(az); uv.add(0f); uv.add(1f)
            pos.add(cx); pos.add(cy); pos.add(cz); uv.add(1f); uv.add(0f)
            pos.add(dx); pos.add(dy); pos.add(dz); uv.add(0f); uv.add(0f)
        }

        // Rest bottom on Y = 0
        val y0 = 0f
        val y1 = size
        // Front (+Z)
        addQuad(-h, y0, h, h, y0, h, h, y1, h, -h, y1, h)
        // Back (-Z)
        addQuad(h, y0, -h, -h, y0, -h, -h, y1, -h, h, y1, -h)
        // Right (+X)
        addQuad(h, y0, h, h, y0, -h, h, y1, -h, h, y1, h)
        // Left (-X)
        addQuad(-h, y0, -h, -h, y0, h, -h, y1, h, -h, y1, -h)
        // Top (+Y)
        addQuad(-h, y1, h, h, y1, h, h, y1, -h, -h, y1, -h)
        // Bottom (-Y)
        addQuad(-h, y0, -h, h, y0, -h, h, y0, h, -h, y0, h)

        return GeometryBuilder.buildFromTriangleSoup(
            positions = pos.toFloatArray(),
            uvs = uv.toFloatArray(),
            uniqueVertexCount = 8
        )
    }

    fun buildUvSphere(radius: Float, slices: Int, stacks: Int): MeshGeometry {
        val pos = FloatList(slices * stacks * 18)
        val norm = FloatList(slices * stacks * 18)
        val uv = FloatList(slices * stacks * 12)
        val yOffset = radius

        fun emit(u: Float, v: Float) {
            val theta = u * 2.0 * PI
            val phi = v * PI
            val nx = (sin(phi) * cos(theta)).toFloat()
            val ny = cos(phi).toFloat()
            val nz = (sin(phi) * sin(theta)).toFloat()
            pos.add(nx * radius)
            pos.add(ny * radius + yOffset)
            pos.add(nz * radius)
            norm.add(nx); norm.add(ny); norm.add(nz)
            uv.add(u); uv.add(v)
        }

        for (st in 0 until stacks) {
            val v0 = st.toFloat() / stacks
            val v1 = (st + 1).toFloat() / stacks
            for (sl in 0 until slices) {
                val u0 = sl.toFloat() / slices
                val u1 = (sl + 1).toFloat() / slices
                emit(u0, v0); emit(u0, v1); emit(u1, v1)
                emit(u0, v0); emit(u1, v1); emit(u1, v0)
            }
        }
        return GeometryBuilder.buildFromTriangleSoup(
            positions = pos.toFloatArray(),
            providedNormals = norm.toFloatArray(),
            uvs = uv.toFloatArray(),
            uniqueVertexCount = (slices + 1) * (stacks + 1)
        )
    }

    fun buildIcosphere(radius: Float, subdivisions: Int): MeshGeometry {
        val t = ((1.0 + sqrt(5.0)) / 2.0).toFloat()
        val verts = mutableListOf(
            floatArrayOf(-1f, t, 0f), floatArrayOf(1f, t, 0f), floatArrayOf(-1f, -t, 0f), floatArrayOf(1f, -t, 0f),
            floatArrayOf(0f, -1f, t), floatArrayOf(0f, 1f, t), floatArrayOf(0f, -1f, -t), floatArrayOf(0f, 1f, -t),
            floatArrayOf(t, 0f, -1f), floatArrayOf(t, 0f, 1f), floatArrayOf(-t, 0f, -1f), floatArrayOf(-t, 0f, 1f)
        ).map { normalizeVec(it) }.toMutableList()

        var faces = listOf(
            intArrayOf(0, 11, 5), intArrayOf(0, 5, 1), intArrayOf(0, 1, 7), intArrayOf(0, 7, 10), intArrayOf(0, 10, 11),
            intArrayOf(1, 5, 9), intArrayOf(5, 11, 4), intArrayOf(11, 10, 2), intArrayOf(10, 7, 6), intArrayOf(7, 1, 8),
            intArrayOf(3, 9, 4), intArrayOf(3, 4, 2), intArrayOf(3, 2, 6), intArrayOf(3, 6, 8), intArrayOf(3, 8, 9),
            intArrayOf(4, 9, 5), intArrayOf(2, 4, 11), intArrayOf(6, 2, 10), intArrayOf(8, 6, 7), intArrayOf(9, 8, 1)
        )

        repeat(subdivisions) {
            val midCache = HashMap<Long, Int>()
            fun midpoint(a: Int, b: Int): Int {
                val key = (minOf(a, b).toLong() shl 32) or maxOf(a, b).toLong()
                return midCache.getOrPut(key) {
                    val va = verts[a]; val vb = verts[b]
                    verts.add(normalizeVec(floatArrayOf((va[0] + vb[0]) * 0.5f, (va[1] + vb[1]) * 0.5f, (va[2] + vb[2]) * 0.5f)))
                    verts.size - 1
                }
            }
            val next = ArrayList<IntArray>(faces.size * 4)
            for (f in faces) {
                val a = midpoint(f[0], f[1])
                val b = midpoint(f[1], f[2])
                val c = midpoint(f[2], f[0])
                next.add(intArrayOf(f[0], a, c))
                next.add(intArrayOf(f[1], b, a))
                next.add(intArrayOf(f[2], c, b))
                next.add(intArrayOf(a, b, c))
            }
            faces = next
        }

        val pos = FloatArray(faces.size * 9)
        val norm = FloatArray(faces.size * 9)
        var cursor = 0
        for (f in faces) {
            for (idx in f) {
                val v = verts[idx]
                pos[cursor] = v[0] * radius
                pos[cursor + 1] = v[1] * radius + radius
                pos[cursor + 2] = v[2] * radius
                norm[cursor] = v[0]
                norm[cursor + 1] = v[1]
                norm[cursor + 2] = v[2]
                cursor += 3
            }
        }
        return GeometryBuilder.buildFromTriangleSoup(
            positions = pos,
            providedNormals = norm,
            uniqueVertexCount = verts.size
        )
    }

    fun buildTorus(majorR: Float, minorR: Float, majorSeg: Int, minorSeg: Int): MeshGeometry {
        val pos = FloatList(majorSeg * minorSeg * 18)
        val norm = FloatList(majorSeg * minorSeg * 18)
        val yOffset = minorR + majorR * 0.35f

        fun emit(i: Int, j: Int) {
            val u = (i.toFloat() / majorSeg) * (2.0 * PI)
            val v = (j.toFloat() / minorSeg) * (2.0 * PI)
            val cosU = cos(u).toFloat(); val sinU = sin(u).toFloat()
            val cosV = cos(v).toFloat(); val sinV = sin(v).toFloat()
            val r = majorR + minorR * cosV
            pos.add(r * cosU)
            pos.add(minorR * sinV + yOffset)
            pos.add(r * sinU)
            norm.add(cosV * cosU)
            norm.add(sinV)
            norm.add(cosV * sinU)
        }

        for (i in 0 until majorSeg) {
            for (j in 0 until minorSeg) {
                emit(i, j); emit(i + 1, j); emit(i + 1, j + 1)
                emit(i, j); emit(i + 1, j + 1); emit(i, j + 1)
            }
        }
        return GeometryBuilder.buildFromTriangleSoup(
            positions = pos.toFloatArray(),
            providedNormals = norm.toFloatArray(),
            uniqueVertexCount = majorSeg * minorSeg
        )
    }

    fun buildTorusKnot(
        p: Int,
        q: Int,
        tubeRadius: Float,
        tubularSegments: Int,
        radialSegments: Int
    ): MeshGeometry {
        fun knotPoint(t: Float): FloatArray {
            val qu = q * t
            val pu = p * t
            val r = 0.78f + 0.34f * cos(qu)
            return floatArrayOf(
                r * cos(pu),
                0.38f * sin(qu) + 1.15f,
                r * sin(pu)
            )
        }

        val rings = Array(tubularSegments) { i ->
            val t = (i.toFloat() / tubularSegments) * (2f * PI.toFloat())
            val p0 = knotPoint(t)
            val p1 = knotPoint(t + 0.01f)
            val tangent = normalizeVec(floatArrayOf(p1[0] - p0[0], p1[1] - p0[1], p1[2] - p0[2]))
            val up = floatArrayOf(0f, 1f, 0f)
            var binormal = cross(tangent, up)
            if (len(binormal) < 1e-4f) binormal = floatArrayOf(1f, 0f, 0f)
            binormal = normalizeVec(binormal)
            val normal = normalizeVec(cross(binormal, tangent))

            Array(radialSegments) { j ->
                val a = (j.toFloat() / radialSegments) * (2f * PI.toFloat())
                val ca = cos(a); val sa = sin(a)
                val nx = normal[0] * ca + binormal[0] * sa
                val ny = normal[1] * ca + binormal[1] * sa
                val nz = normal[2] * ca + binormal[2] * sa
                floatArrayOf(
                    p0[0] + nx * tubeRadius,
                    p0[1] + ny * tubeRadius,
                    p0[2] + nz * tubeRadius,
                    nx, ny, nz
                )
            }
        }

        val pos = FloatList(tubularSegments * radialSegments * 18)
        val norm = FloatList(tubularSegments * radialSegments * 18)
        fun emit(v: FloatArray) {
            pos.add(v[0]); pos.add(v[1]); pos.add(v[2])
            norm.add(v[3]); norm.add(v[4]); norm.add(v[5])
        }

        for (i in 0 until tubularSegments) {
            val nextI = (i + 1) % tubularSegments
            for (j in 0 until radialSegments) {
                val nextJ = (j + 1) % radialSegments
                val a = rings[i][j]
                val b = rings[nextI][j]
                val c = rings[nextI][nextJ]
                val d = rings[i][nextJ]
                emit(a); emit(b); emit(c)
                emit(a); emit(c); emit(d)
            }
        }
        return GeometryBuilder.buildFromTriangleSoup(
            positions = pos.toFloatArray(),
            providedNormals = norm.toFloatArray(),
            uniqueVertexCount = tubularSegments * radialSegments
        )
    }

    fun buildCylinder(radius: Float, height: Float, segments: Int): MeshGeometry {
        val pos = FloatList(segments * 36)
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (2f * PI.toFloat())
            val a1 = ((i + 1).toFloat() / segments) * (2f * PI.toFloat())
            val x0 = cos(a0) * radius; val z0 = sin(a0) * radius
            val x1 = cos(a1) * radius; val z1 = sin(a1) * radius

            // Side quad
            pos.add(x0); pos.add(0f); pos.add(z0)
            pos.add(x1); pos.add(0f); pos.add(z1)
            pos.add(x1); pos.add(height); pos.add(z1)

            pos.add(x0); pos.add(0f); pos.add(z0)
            pos.add(x1); pos.add(height); pos.add(z1)
            pos.add(x0); pos.add(height); pos.add(z0)

            // Top cap
            pos.add(0f); pos.add(height); pos.add(0f)
            pos.add(x1); pos.add(height); pos.add(z1)
            pos.add(x0); pos.add(height); pos.add(z0)

            // Bottom cap
            pos.add(0f); pos.add(0f); pos.add(0f)
            pos.add(x0); pos.add(0f); pos.add(z0)
            pos.add(x1); pos.add(0f); pos.add(z1)
        }
        return GeometryBuilder.buildFromTriangleSoup(
            positions = pos.toFloatArray(),
            uniqueVertexCount = segments * 2 + 2
        )
    }

    fun buildCone(radius: Float, height: Float, segments: Int): MeshGeometry {
        val pos = FloatList(segments * 18)
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (2f * PI.toFloat())
            val a1 = ((i + 1).toFloat() / segments) * (2f * PI.toFloat())
            val x0 = cos(a0) * radius; val z0 = sin(a0) * radius
            val x1 = cos(a1) * radius; val z1 = sin(a1) * radius

            pos.add(x0); pos.add(0f); pos.add(z0)
            pos.add(x1); pos.add(0f); pos.add(z1)
            pos.add(0f); pos.add(height); pos.add(0f)

            pos.add(0f); pos.add(0f); pos.add(0f)
            pos.add(x0); pos.add(0f); pos.add(z0)
            pos.add(x1); pos.add(0f); pos.add(z1)
        }
        return GeometryBuilder.buildFromTriangleSoup(
            positions = pos.toFloatArray(),
            uniqueVertexCount = segments + 2
        )
    }

    fun buildCrystal(radius: Float, height: Float, sides: Int): MeshGeometry {
        val pos = FloatList(sides * 36)
        val shoulderY = height * 0.72f
        val baseY = height * 0.14f
        for (i in 0 until sides) {
            val a0 = (i.toFloat() / sides) * (2f * PI.toFloat())
            val a1 = ((i + 1).toFloat() / sides) * (2f * PI.toFloat())
            val x0 = cos(a0) * radius; val z0 = sin(a0) * radius
            val x1 = cos(a1) * radius; val z1 = sin(a1) * radius
            val bx0 = x0 * 0.78f; val bz0 = z0 * 0.78f
            val bx1 = x1 * 0.78f; val bz1 = z1 * 0.78f

            // Shaft
            pos.add(bx0); pos.add(baseY); pos.add(bz0)
            pos.add(bx1); pos.add(baseY); pos.add(bz1)
            pos.add(x1); pos.add(shoulderY); pos.add(z1)

            pos.add(bx0); pos.add(baseY); pos.add(bz0)
            pos.add(x1); pos.add(shoulderY); pos.add(z1)
            pos.add(x0); pos.add(shoulderY); pos.add(z0)

            // Top pyramid point
            pos.add(x0); pos.add(shoulderY); pos.add(z0)
            pos.add(x1); pos.add(shoulderY); pos.add(z1)
            pos.add(0f); pos.add(height); pos.add(0f)

            // Bottom taper
            pos.add(0f); pos.add(0f); pos.add(0f)
            pos.add(bx0); pos.add(baseY); pos.add(bz0)
            pos.add(bx1); pos.add(baseY); pos.add(bz1)
        }
        return GeometryBuilder.buildFromTriangleSoup(
            positions = pos.toFloatArray(),
            uniqueVertexCount = sides * 2 + 2
        )
    }

    fun buildPlane(size: Float, divisions: Int): MeshGeometry {
        val pos = FloatList(divisions * divisions * 18)
        val step = size / divisions
        val start = -size * 0.5f
        for (ix in 0 until divisions) {
            for (iz in 0 until divisions) {
                val x0 = start + ix * step
                val x1 = x0 + step
                val z0 = start + iz * step
                val z1 = z0 + step
                pos.add(x0); pos.add(0.01f); pos.add(z0)
                pos.add(x0); pos.add(0.01f); pos.add(z1)
                pos.add(x1); pos.add(0.01f); pos.add(z1)

                pos.add(x0); pos.add(0.01f); pos.add(z0)
                pos.add(x1); pos.add(0.01f); pos.add(z1)
                pos.add(x1); pos.add(0.01f); pos.add(z0)
            }
        }
        return GeometryBuilder.buildFromTriangleSoup(
            positions = pos.toFloatArray(),
            uniqueVertexCount = (divisions + 1) * (divisions + 1)
        )
    }

    private fun buildGear(
        teeth: Int,
        innerR: Float,
        rootR: Float,
        tipR: Float,
        thickness: Float
    ): MeshGeometry {
        val steps = teeth * 4
        val outerPts = Array(steps) { idx ->
            val a = (idx.toFloat() / steps) * (2f * PI.toFloat())
            val phase = idx % 4
            val r = if (phase == 1 || phase == 2) tipR else rootR
            floatArrayOf(cos(a) * r, sin(a) * r)
        }
        val innerPts = Array(steps) { idx ->
            val a = (idx.toFloat() / steps) * (2f * PI.toFloat())
            floatArrayOf(cos(a) * innerR, sin(a) * innerR)
        }
        val pos = FloatList(steps * 72)
        val z0 = -thickness * 0.5f
        val z1 = thickness * 0.5f
        val yLift = tipR + 0.05f

        fun addQuad(
            ax: Float, ay: Float, az: Float,
            bx: Float, by: Float, bz: Float,
            cx: Float, cy: Float, cz: Float,
            dx: Float, dy: Float, dz: Float
        ) {
            pos.add(ax); pos.add(ay + yLift); pos.add(az)
            pos.add(bx); pos.add(by + yLift); pos.add(bz)
            pos.add(cx); pos.add(cy + yLift); pos.add(cz)

            pos.add(ax); pos.add(ay + yLift); pos.add(az)
            pos.add(cx); pos.add(cy + yLift); pos.add(cz)
            pos.add(dx); pos.add(dy + yLift); pos.add(dz)
        }

        for (i in 0 until steps) {
            val n = (i + 1) % steps
            val o0 = outerPts[i]; val o1 = outerPts[n]
            val in0 = innerPts[i]; val in1 = innerPts[n]
            // Front face
            addQuad(in0[0], in0[1], z1, o0[0], o0[1], z1, o1[0], o1[1], z1, in1[0], in1[1], z1)
            // Back face
            addQuad(o0[0], o0[1], z0, in0[0], in0[1], z0, in1[0], in1[1], z0, o1[0], o1[1], z0)
            // Outer rim
            addQuad(o0[0], o0[1], z0, o1[0], o1[1], z0, o1[0], o1[1], z1, o0[0], o0[1], z1)
            // Inner bore
            addQuad(in1[0], in1[1], z0, in0[0], in0[1], z0, in0[0], in0[1], z1, in1[0], in1[1], z1)
        }

        return GeometryBuilder.buildFromTriangleSoup(
            positions = pos.toFloatArray(),
            uniqueVertexCount = steps * 4
        )
    }

    private fun normalizeVec(v: FloatArray): FloatArray {
        val l = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]).coerceAtLeast(1e-7f)
        return floatArrayOf(v[0] / l, v[1] / l, v[2] / l)
    }

    private fun len(v: FloatArray): Float = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])

    private fun cross(a: FloatArray, b: FloatArray): FloatArray = floatArrayOf(
        a[1] * b[2] - a[2] * b[1],
        a[2] * b[0] - a[0] * b[2],
        a[0] * b[1] - a[1] * b[0]
    )
}
