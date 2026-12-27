package com.example.game3d

import android.opengl.GLES30
import android.util.Log

object RoyalShaders {
    const val LIT_VERTEX = """
        #version 300 es
        uniform mat4 uMVP;
        uniform mat4 uModel;
        layout(location = 0) in vec3 aPos;
        layout(location = 1) in vec3 aNormal;
        out vec3 vWorldPos;
        out vec3 vNormal;
        void main() {
            vec4 world = uModel * vec4(aPos, 1.0);
            vWorldPos = world.xyz;
            vNormal = normalize(mat3(uModel) * aNormal);
            gl_Position = uMVP * vec4(aPos, 1.0);
        }
    """

    const val LIT_FRAGMENT = """
        #version 300 es
        precision highp float;
        in vec3 vWorldPos;
        in vec3 vNormal;
        uniform vec3 uColor;
        uniform vec3 uEmissive;
        uniform vec3 uLightDir;
        uniform vec3 uLightColor;
        uniform vec3 uFogColor;
        uniform vec3 uCameraPos;
        uniform float uMetallic;
        uniform float uAlpha;
        uniform float uFogDensity;
        out vec4 fragColor;
        void main() {
            vec3 N = normalize(vNormal);
            vec3 L = normalize(uLightDir);
            vec3 V = normalize(uCameraPos - vWorldPos);
            vec3 H = normalize(L + V);

            float diff = max(dot(N, L), 0.0);
            float hemi = N.y * 0.5 + 0.5;
            vec3 ambient = mix(vec3(0.10, 0.08, 0.14), uLightColor * 0.42, hemi);

            float shininess = mix(22.0, 96.0, uMetallic);
            float spec = pow(max(dot(N, H), 0.0), shininess) * (0.28 + 0.95 * uMetallic);
            float rim = pow(1.0 - max(dot(N, V), 0.0), 3.0) * (0.22 + 0.48 * uMetallic);

            vec3 lit = uColor * (ambient + uLightColor * diff * 0.92)
                     + uLightColor * spec
                     + mix(uColor, uLightColor, 0.5) * rim
                     + uEmissive;

            float dist = length(uCameraPos - vWorldPos);
            float fogFactor = clamp(exp(-pow(dist * uFogDensity, 1.65)), 0.0, 1.0);
            vec3 finalColor = mix(uFogColor, lit, fogFactor);
            fragColor = vec4(finalColor, uAlpha);
        }
    """

    const val FLOOR_VERTEX = """
        #version 300 es
        uniform mat4 uMVP;
        layout(location = 0) in vec3 aPos;
        out vec3 vWorldPos;
        void main() {
            vWorldPos = aPos;
            gl_Position = uMVP * vec4(aPos, 1.0);
        }
    """

    const val FLOOR_FRAGMENT = """
        #version 300 es
        precision highp float;
        in vec3 vWorldPos;
        uniform vec3 uPrimaryColor;
        uniform vec3 uAccentColor;
        uniform vec3 uFogColor;
        uniform vec3 uLightColor;
        uniform vec3 uCameraPos;
        uniform float uTime;
        uniform float uArenaRadius;
        uniform float uFogDensity;
        out vec4 fragColor;
        void main() {
            vec2 p = vWorldPos.xz;
            float r = length(p);
            float angle = atan(p.y, p.x);

            // Polished royal marble tile grid with inlaid gold/accent veins
            vec2 g = abs(fract(p * 0.25 - 0.5) - 0.5) / 0.035;
            float tileLine = 1.0 - clamp(min(g.x, g.y), 0.0, 1.0);

            // Concentric royal rings & rune compass
            float ring1 = smoothstep(0.32, 0.05, abs(r - uArenaRadius * 0.28));
            float ring2 = smoothstep(0.38, 0.06, abs(r - uArenaRadius * 0.62));
            float outerRing = smoothstep(0.55, 0.08, abs(r - uArenaRadius * 0.96));
            float radial = smoothstep(0.06, 0.012, abs(sin(angle * 6.0))) * step(3.0, r) * step(r, uArenaRadius * 0.96);

            // Subtle shimmering marble pattern
            float vein = 0.5 + 0.5 * sin(p.x * 0.42 + sin(p.y * 0.31) * 1.8) * cos(p.y * 0.38 + uTime * 0.08);
            vec3 base = mix(uPrimaryColor * 0.86, uPrimaryColor * 1.18, vein * 0.55);

            float inlay = clamp(tileLine * 0.28 + ring1 * 0.65 + ring2 * 0.55 + radial * 0.40 + outerRing * 1.1, 0.0, 1.0);
            float pulse = 0.78 + 0.22 * sin(uTime * 1.8 - r * 0.18);
            vec3 col = mix(base, uAccentColor * pulse, inlay);

            // Soft central crown glow
            float centerGlow = exp(-r * r * 0.025) * (0.28 + 0.10 * sin(uTime * 2.2));
            col += uAccentColor * centerGlow;

            // Reflective royal moat beyond the arena rim
            if (r > uArenaRadius + 0.2) {
                float wave = sin(p.x * 0.9 + uTime * 1.6) * cos(p.y * 0.9 - uTime * 1.2)
                           + 0.5 * sin((p.x + p.y) * 0.65 + uTime * 2.1);
                vec3 waterBase = mix(uFogColor * 0.65, uAccentColor * 0.35, 0.22 + 0.16 * wave);
                float caustic = smoothstep(0.75, 1.35, abs(wave));
                col = waterBase + uLightColor * caustic * 0.36;
            }

            float dist = length(uCameraPos - vWorldPos);
            float fogFactor = clamp(exp(-pow(dist * uFogDensity, 1.55)), 0.0, 1.0);
            col = mix(uFogColor, col, fogFactor);
            fragColor = vec4(col, 1.0);
        }
    """

    const val SKY_VERTEX = """
        #version 300 es
        uniform mat4 uMVP;
        layout(location = 0) in vec3 aPos;
        out vec3 vDir;
        void main() {
            vDir = normalize(aPos);
            gl_Position = uMVP * vec4(aPos, 1.0);
        }
    """

    const val SKY_FRAGMENT = """
        #version 300 es
        precision highp float;
        in vec3 vDir;
        uniform vec3 uTopColor;
        uniform vec3 uBottomColor;
        uniform vec3 uAccentColor;
        uniform float uTime;
        out vec4 fragColor;
        void main() {
            float h = clamp(vDir.y * 0.85 + 0.25, 0.0, 1.0);
            vec3 sky = mix(uBottomColor, uTopColor, smoothstep(0.0, 0.85, h));
            float aurora = sin(vDir.x * 6.0 + uTime * 0.28) * cos(vDir.z * 5.0 - uTime * 0.22);
            sky += uAccentColor * smoothstep(0.25, 0.92, aurora) * smoothstep(0.05, 0.55, h) * 0.20;
            float horizonBand = exp(-pow(abs(vDir.y - 0.02) * 5.5, 2.0));
            sky += uAccentColor * horizonBand * 0.14;
            fragColor = vec4(sky, 1.0);
        }
    """

    const val PARTICLE_VERTEX = """
        #version 300 es
        uniform mat4 uMVP;
        uniform float uPointSize;
        layout(location = 0) in vec3 aPos;
        layout(location = 1) in vec4 aColor;
        out vec4 vColor;
        void main() {
            vec4 clip = uMVP * vec4(aPos, 1.0);
            gl_Position = clip;
            gl_PointSize = clamp(uPointSize / max(clip.w, 1.0), 2.5, 28.0);
            vColor = aColor;
        }
    """

    const val PARTICLE_FRAGMENT = """
        #version 300 es
        precision highp float;
        in vec4 vColor;
        out vec4 fragColor;
        void main() {
            vec2 d = gl_PointCoord - vec2(0.5);
            float r = length(d);
            if (r > 0.5) discard;
            float glow = pow(1.0 - r * 2.0, 1.8);
            fragColor = vec4(vColor.rgb * (0.9 + glow * 0.6), vColor.a * glow);
        }
    """

    fun buildProgram(vertexSrc: String, fragmentSrc: String): Int {
        val vs = compile(GLES30.GL_VERTEX_SHADER, vertexSrc)
        val fs = compile(GLES30.GL_FRAGMENT_SHADER, fragmentSrc)
        val prog = GLES30.glCreateProgram()
        GLES30.glAttachShader(prog, vs)
        GLES30.glAttachShader(prog, fs)
        GLES30.glLinkProgram(prog)
        val status = IntArray(1)
        GLES30.glGetProgramiv(prog, GLES30.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("RoyalShaders", "Link error: ${GLES30.glGetProgramInfoLog(prog)}")
        }
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        return prog
    }

    private fun compile(type: Int, src: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, src.trimIndent())
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("RoyalShaders", "Compile error: ${GLES30.glGetShaderInfoLog(shader)}")
        }
        return shader
    }
}
