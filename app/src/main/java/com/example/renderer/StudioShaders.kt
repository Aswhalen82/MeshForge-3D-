package com.example.renderer

import android.opengl.GLES20

/**
 * OpenGL ES 2.0 GLSL shaders for MeshForge 3D Studio:
 * - Multi-mode Mesh Shader (Solid Clay, 5x MatCap, PBR-inspired Material + Texture, X-Ray, Ghost Others)
 * - Real-time Cross-Section Cutaway Plane (X / Y / Z) with glowing orange cut-edge highlight
 * - Distance-faded Blender Floor Grid & Crisp Wireframe Line Shader
 */
object StudioShaders {

    val MESH_VERTEX_SHADER = """
        uniform mat4 uMvpMatrix;
        uniform mat4 uModelMatrix;
        uniform mat4 uViewMatrix;

        attribute vec3 aPosition;
        attribute vec3 aNormal;
        attribute vec2 aTexCoord;
        attribute vec4 aVertexColor;

        varying vec3 vWorldPos;
        varying vec3 vWorldNormal;
        varying vec3 vViewNormal;
        varying vec2 vTexCoord;
        varying vec4 vVertexColor;

        void main() {
            vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
            vWorldPos = worldPos.xyz;

            vec3 wNorm = normalize((uModelMatrix * vec4(aNormal, 0.0)).xyz);
            vWorldNormal = wNorm;
            vViewNormal = normalize((uViewMatrix * vec4(wNorm, 0.0)).xyz);

            vTexCoord = aTexCoord;
            vVertexColor = aVertexColor;
            gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
        }
    """.trimIndent()

    val MESH_FRAGMENT_SHADER = """
        precision mediump float;

        uniform vec4 uBaseColor;
        uniform vec3 uEmissive;
        uniform float uMetallic;
        uniform float uRoughness;
        uniform vec3 uLightDir;
        uniform vec3 uCameraPos;
        uniform int uShadingMode;      // 1=Solid, 2=MatCap, 3=Material, 4=XRay
        uniform int uMatCapPreset;     // 0=Clay, 1=Terracotta, 2=Chrome, 3=Jade, 4=Normal
        uniform float uUseTexture;
        uniform sampler2D uTexture;
        uniform float uUseVertexColor;
        uniform float uIsSelected;
        uniform float uForceGhost;
        uniform int uSliceAxis;        // 0=Off, 1=X, 2=Y, 3=Z
        uniform float uSliceValue;
        uniform float uSliceFlip;

        varying vec3 vWorldPos;
        varying vec3 vWorldNormal;
        varying vec3 vViewNormal;
        varying vec2 vTexCoord;
        varying vec4 vVertexColor;

        vec3 computeMatCap(vec3 vn, int preset) {
            vec3 n = normalize(vn);
            float ndz = clamp(n.z, 0.0, 1.0);
            float rim = pow(1.0 - ndz, 2.4);
            vec3 keyDir = normalize(vec3(0.45, 0.62, 0.64));
            vec3 fillDir = normalize(vec3(-0.65, -0.25, 0.55));
            float key = max(dot(n, keyDir), 0.0);
            float fill = max(dot(n, fillDir), 0.0);
            vec3 h = normalize(keyDir + vec3(0.0, 0.0, 1.0));
            float spec = pow(max(dot(n, h), 0.0), 36.0);

            if (preset == 0) {
                vec3 base = vec3(0.58, 0.62, 0.68);
                return base * (0.28 + 0.68 * key + 0.22 * fill) + vec3(0.24, 0.27, 0.32) * spec + vec3(0.18, 0.22, 0.28) * rim;
            } else if (preset == 1) {
                vec3 base = vec3(0.76, 0.34, 0.24);
                return base * (0.26 + 0.72 * key + 0.20 * fill) + vec3(0.98, 0.72, 0.58) * spec * 0.55 + vec3(0.32, 0.14, 0.10) * rim;
            } else if (preset == 2) {
                float horizon = smoothstep(-0.18, 0.25, n.y);
                vec3 env = mix(vec3(0.12, 0.14, 0.19), vec3(0.84, 0.90, 0.98), horizon);
                float band = exp(-pow((n.y - 0.12) * 5.2, 2.0));
                float sharpSpec = pow(max(dot(n, h), 0.0), 84.0);
                return env * (0.55 + 0.45 * key) + vec3(0.95, 0.68, 0.45) * band * 0.32 + vec3(1.0) * sharpSpec * 0.9;
            } else if (preset == 3) {
                vec3 core = vec3(0.14, 0.54, 0.46);
                vec3 glow = vec3(0.45, 0.95, 0.78);
                return core * (0.30 + 0.65 * key) + glow * (rim * 0.58 + fill * 0.25) + vec3(0.85, 1.0, 0.95) * spec * 0.65;
            } else {
                return n * 0.5 + 0.5;
            }
        }

        void main() {
            float cutEdgeGlow = 0.0;
            if (uSliceAxis > 0) {
                float coord = (uSliceAxis == 1) ? vWorldPos.x : ((uSliceAxis == 2) ? vWorldPos.y : vWorldPos.z);
                float signedDist = (coord - uSliceValue) * uSliceFlip;
                if (signedDist > 0.0) discard;
                cutEdgeGlow = 1.0 - smoothstep(0.0, 0.036, -signedDist);
            }

            vec3 N = normalize(vWorldNormal);
            bool backFace = !gl_FrontFacing;
            if (backFace) {
                N = -N;
            }
            vec3 V = normalize(uCameraPos - vWorldPos);
            float ndv = max(dot(N, V), 0.0);
            float fresnel = pow(1.0 - ndv, 3.0);

            vec3 L1 = normalize(uLightDir);
            vec3 L2 = normalize(vec3(-uLightDir.x * 0.8, 0.35, -uLightDir.z * 0.8));
            vec3 L3 = normalize(vec3(0.0, -1.0, 0.2));

            float diff1 = max(dot(N, L1), 0.0);
            float diff2 = max(dot(N, L2), 0.0);
            float bounce = max(dot(N, L3), 0.0);
            float hemi = N.y * 0.5 + 0.5;

            vec3 albedo = uBaseColor.rgb;
            float alpha = uBaseColor.a;

            if (uUseVertexColor > 0.5) {
                albedo *= vVertexColor.rgb;
            }
            if (uUseTexture > 0.5) {
                vec4 texCol = texture2D(uTexture, vTexCoord);
                albedo *= texCol.rgb;
                alpha *= texCol.a;
            }

            vec3 finalColor;

            if (uForceGhost > 0.5) {
                // Translucent ghost shell for non-selected parts during Bongkar inspection
                vec3 ghostTint = vec3(0.46, 0.62, 0.78);
                finalColor = ghostTint * (0.28 + 0.42 * diff1) + vec3(0.55, 0.78, 0.96) * fresnel * 0.55;
                alpha = clamp(0.11 + fresnel * 0.28, 0.10, 0.42);
            } else if (uShadingMode == 1) {
                vec3 clay = mix(vec3(0.76, 0.78, 0.82), albedo, 0.28);
                vec3 ambient = mix(vec3(0.18, 0.20, 0.25), vec3(0.34, 0.37, 0.42), hemi);
                vec3 H = normalize(L1 + V);
                float spec = pow(max(dot(N, H), 0.0), 28.0) * 0.22;
                finalColor = clay * (ambient + diff1 * 0.72 + diff2 * 0.24 + bounce * 0.10) + vec3(spec) + vec3(0.10, 0.12, 0.16) * fresnel;
                alpha = 1.0;
            } else if (uShadingMode == 2) {
                vec3 vn = normalize(vViewNormal);
                if (backFace) vn = -vn;
                finalColor = computeMatCap(vn, uMatCapPreset);
                alpha = 1.0;
            } else if (uShadingMode == 4) {
                vec3 tint = mix(vec3(0.45, 0.74, 0.96), albedo, 0.35);
                finalColor = tint * (0.35 + 0.55 * diff1) + vec3(0.95, 0.62, 0.30) * fresnel * 0.65;
                alpha = clamp(0.24 + fresnel * 0.42, 0.20, 0.78);
            } else {
                float rough = clamp(uRoughness, 0.08, 1.0);
                float metal = clamp(uMetallic, 0.0, 1.0);
                float shininess = mix(96.0, 6.0, rough);
                vec3 H1 = normalize(L1 + V);
                vec3 H2 = normalize(L2 + V);
                float spec1 = pow(max(dot(N, H1), 0.0), shininess);
                float spec2 = pow(max(dot(N, H2), 0.0), shininess * 0.6);

                vec3 diffuseColor = albedo * (1.0 - metal * 0.78);
                vec3 specTint = mix(vec3(1.0), albedo, metal);
                float specStrength = mix(0.16, 1.05, metal) * (1.05 - rough * 0.72);

                vec3 skyAmb = mix(vec3(0.16, 0.18, 0.23), vec3(0.36, 0.40, 0.46), hemi);
                finalColor = diffuseColor * (skyAmb + diff1 * 0.85 + diff2 * 0.30 + bounce * 0.12)
                    + specTint * (spec1 * 0.95 + spec2 * 0.30) * specStrength
                    + specTint * fresnel * (0.14 + metal * 0.38)
                    + uEmissive;
            }

            // Darker interior tint on exposed cutaway backfaces so hollow interiors read clearly
            if (backFace && uSliceAxis > 0 && uForceGhost < 0.5) {
                finalColor *= 0.62;
            }

            if (uIsSelected > 0.5 && uForceGhost < 0.5) {
                vec3 selOrange = vec3(0.96, 0.48, 0.17);
                finalColor = mix(finalColor, selOrange, fresnel * 0.48);
            }

            if (cutEdgeGlow > 0.01) {
                finalColor = mix(finalColor, vec3(0.98, 0.52, 0.18), cutEdgeGlow * 0.90);
                alpha = max(alpha, 0.94);
            }

            gl_FragColor = vec4(finalColor, alpha);
        }
    """.trimIndent()

    val LINE_VERTEX_SHADER = """
        uniform mat4 uMvpMatrix;
        uniform mat4 uModelMatrix;
        attribute vec3 aPosition;
        attribute vec4 aColor;
        varying vec4 vColor;
        varying vec3 vWorldPos;

        void main() {
            vColor = aColor;
            vWorldPos = (uModelMatrix * vec4(aPosition, 1.0)).xyz;
            gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
        }
    """.trimIndent()

    val LINE_FRAGMENT_SHADER = """
        precision mediump float;
        uniform vec4 uOverrideColor;
        uniform float uUseOverrideColor;
        uniform float uFadeRadius;
        uniform int uSliceAxis;
        uniform float uSliceValue;
        uniform float uSliceFlip;
        varying vec4 vColor;
        varying vec3 vWorldPos;

        void main() {
            if (uSliceAxis > 0 && uFadeRadius < 0.5) {
                float coord = (uSliceAxis == 1) ? vWorldPos.x : ((uSliceAxis == 2) ? vWorldPos.y : vWorldPos.z);
                if ((coord - uSliceValue) * uSliceFlip > 0.0) discard;
            }
            vec4 col = mix(vColor, uOverrideColor, uUseOverrideColor);
            if (uFadeRadius > 0.5) {
                float dist = length(vWorldPos.xz);
                float fade = 1.0 - smoothstep(uFadeRadius * 0.45, uFadeRadius, dist);
                col.a *= fade;
            }
            if (col.a <= 0.01) discard;
            gl_FragColor = col;
        }
    """.trimIndent()

    fun createProgram(vertexSource: String, fragmentSource: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexSource)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSource)
        val program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vs)
        GLES20.glAttachShader(program, fs)
        GLES20.glLinkProgram(program)
        val status = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES20.glGetProgramInfoLog(program)
            GLES20.glDeleteProgram(program)
            throw RuntimeException("OpenGL shader link failed: $log")
        }
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        return program
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            throw RuntimeException("OpenGL shader compile failed: $log")
        }
        return shader
    }
}
