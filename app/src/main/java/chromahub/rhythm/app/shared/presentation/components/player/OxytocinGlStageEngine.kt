/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * Hardware-accelerated OpenGL ES 3.0 3D Studio Engine for Oxytocin:
 *   Mode 0: Uncrowded 3D Acoustic Studio Room (monitors, Atmos pods, listener head, top 5-6 active sources)
 *   Mode 1: Real 3D 8-Piece Acoustic Drum Kit (recoil shells, hoops, stands, wobbling bronze cymbals)
 *
 * Procedural geometry with Blinn–Phong lighting and a Fresnel rim.
 */

package chromahub.rhythm.app.shared.presentation.components.player

import android.content.Context
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.Build
import android.os.SystemClock
import android.graphics.Outline
import android.view.SurfaceControl
import android.view.View
import android.view.ViewOutlineProvider
import androidx.compose.runtime.Immutable
import chromahub.rhythm.app.infrastructure.audio.ListenerPovConfig
import chromahub.rhythm.app.infrastructure.audio.OxytocinAudioTelemetrySnapshot
import chromahub.rhythm.app.infrastructure.audio.StageSourceVector
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay
import javax.microedition.khronos.egl.EGLSurface
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

@Immutable
data class StageScreenLabel(
    val id: String,
    val label: String,
    val x: Float,
    val y: Float,
    val energy: Float,
    val r: Float,
    val g: Float,
    val b: Float,
)

@Immutable
data class StageHudProjection(
    val labels: List<StageScreenLabel> = emptyList(),
    val headX: Float = 0f,
    val headY: Float = 0f,
    val viewW: Float = 1f,
    val viewH: Float = 1f,
)

private class GlMesh(
    vertices: FloatArray,
    indices: ShortArray,
) {
    val indexCount: Int = indices.size
    val vbo: Int
    val ibo: Int
    val vao: Int

    init {
        val vaoArr = IntArray(1)
        val bufArr = IntArray(2)
        GLES30.glGenVertexArrays(1, vaoArr, 0)
        GLES30.glGenBuffers(2, bufArr, 0)
        vao = vaoArr[0]
        vbo = bufArr[0]
        ibo = bufArr[1]

        val vBuf: FloatBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply { put(vertices); position(0) }
        val iBuf: ShortBuffer = ByteBuffer.allocateDirect(indices.size * 2)
            .order(ByteOrder.nativeOrder())
            .asShortBuffer()
            .apply { put(indices); position(0) }

        GLES30.glBindVertexArray(vao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vertices.size * 4, vBuf, GLES30.GL_STATIC_DRAW)

        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibo)
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, indices.size * 2, iBuf, GLES30.GL_STATIC_DRAW)

        val stride = 6 * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * 4)
        GLES30.glBindVertexArray(0)
    }

    fun draw() {
        GLES30.glBindVertexArray(vao)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, indexCount, GLES30.GL_UNSIGNED_SHORT, 0)
    }
}

private object StageGeometryBuilder {
    // Vertex layout: px, py, pz, nx, ny, nz
    fun createSphere(stacks: Int = 20, slices: Int = 28): GlMesh {
        val verts = FloatArray((stacks + 1) * (slices + 1) * 6)
        val inds = ShortArray(stacks * slices * 6)
        var v = 0
        for (i in 0..stacks) {
            val phi = PI * i / stacks
            val sinP = sin(phi).toFloat()
            val cosP = cos(phi).toFloat()
            for (j in 0..slices) {
                val theta = 2.0 * PI * j / slices
                val x = sinP * cos(theta).toFloat()
                val y = cosP
                val z = sinP * sin(theta).toFloat()
                verts[v++] = x; verts[v++] = y; verts[v++] = z
                verts[v++] = x; verts[v++] = y; verts[v++] = z
            }
        }
        var k = 0
        for (i in 0 until stacks) {
            for (j in 0 until slices) {
                val a = (i * (slices + 1) + j).toShort()
                val b = (a + slices + 1).toShort()
                val c = (b + 1).toShort()
                val d = (a + 1).toShort()
                inds[k++] = a; inds[k++] = b; inds[k++] = d
                inds[k++] = b; inds[k++] = c; inds[k++] = d
            }
        }
        return GlMesh(verts, inds)
    }

    /** Capped cylinder radius 1, height 1 (Y in -0.5..+0.5) with crisp split cap/side normals. */
    fun createCylinder(segs: Int = 36): GlMesh {
        val vertList = ArrayList<Float>((segs * 4 + 4) * 6)
        val indList = ArrayList<Short>(segs * 12)
        fun addV(px: Float, py: Float, pz: Float, nx: Float, ny: Float, nz: Float): Short {
            val idx = (vertList.size / 6).toShort()
            vertList.add(px); vertList.add(py); vertList.add(pz)
            vertList.add(nx); vertList.add(ny); vertList.add(nz)
            return idx
        }
        // Side wall
        val sideStart = (vertList.size / 6)
        for (i in 0..segs) {
            val a = 2.0 * PI * i / segs
            val c = cos(a).toFloat(); val s = sin(a).toFloat()
            addV(c, -0.5f, s, c, 0f, s)
            addV(c, 0.5f, s, c, 0f, s)
        }
        for (i in 0 until segs) {
            val b = (sideStart + i * 2).toShort()
            val t = (b + 1).toShort()
            val b2 = (b + 2).toShort()
            val t2 = (b + 3).toShort()
            indList.add(b); indList.add(t); indList.add(b2)
            indList.add(t); indList.add(t2); indList.add(b2)
        }
        // Top cap
        val topCenter = addV(0f, 0.5f, 0f, 0f, 1f, 0f)
        val topRing = ArrayList<Short>(segs + 1)
        for (i in 0..segs) {
            val a = 2.0 * PI * i / segs
            topRing.add(addV(cos(a).toFloat(), 0.5f, sin(a).toFloat(), 0f, 1f, 0f))
        }
        for (i in 0 until segs) {
            indList.add(topCenter); indList.add(topRing[i + 1]); indList.add(topRing[i])
        }
        // Bottom cap
        val botCenter = addV(0f, -0.5f, 0f, 0f, -1f, 0f)
        val botRing = ArrayList<Short>(segs + 1)
        for (i in 0..segs) {
            val a = 2.0 * PI * i / segs
            botRing.add(addV(cos(a).toFloat(), -0.5f, sin(a).toFloat(), 0f, -1f, 0f))
        }
        for (i in 0 until segs) {
            indList.add(botCenter); indList.add(botRing[i]); indList.add(botRing[i + 1])
        }
        return GlMesh(vertList.toFloatArray(), indList.toShortArray())
    }

    /** Torus in XZ plane centered at origin; arcFraction in (0..1] allows headphone headband arcs. */
    fun createTorus(majorR: Float = 1f, minorR: Float = 0.08f, majorSegs: Int = 40, minorSegs: Int = 14, arcFraction: Float = 1f): GlMesh {
        val vertList = ArrayList<Float>((majorSegs + 1) * (minorSegs + 1) * 6)
        val indList = ArrayList<Short>(majorSegs * minorSegs * 6)
        for (i in 0..majorSegs) {
            val u = 2.0 * PI * arcFraction * i / majorSegs
            val cu = cos(u).toFloat(); val su = sin(u).toFloat()
            for (j in 0..minorSegs) {
                val v = 2.0 * PI * j / minorSegs
                val cv = cos(v).toFloat(); val sv = sin(v).toFloat()
                val px = (majorR + minorR * cv) * cu
                val py = minorR * sv
                val pz = (majorR + minorR * cv) * su
                val nx = cv * cu; val ny = sv; val nz = cv * su
                vertList.add(px); vertList.add(py); vertList.add(pz)
                vertList.add(nx); vertList.add(ny); vertList.add(nz)
            }
        }
        for (i in 0 until majorSegs) {
            for (j in 0 until minorSegs) {
                val a = (i * (minorSegs + 1) + j).toShort()
                val b = (a + minorSegs + 1).toShort()
                val c = (b + 1).toShort()
                val d = (a + 1).toShort()
                indList.add(a); indList.add(b); indList.add(d)
                indList.add(b); indList.add(c); indList.add(d)
            }
        }
        return GlMesh(vertList.toFloatArray(), indList.toShortArray())
    }

    /** Lathe-profiled cymbal disc with raised bell dome and shallow curved bow (radius 1). */
    fun createCymbal(segs: Int = 40): GlMesh {
        val radii = floatArrayOf(0f, 0.14f, 0.24f, 0.34f, 0.72f, 1.0f)
        val heights = floatArrayOf(0.115f, 0.11f, 0.088f, 0.032f, 0.015f, -0.025f)
        val rings = radii.size
        val vertList = ArrayList<Float>(rings * (segs + 1) * 12)
        val indList = ArrayList<Short>(rings * segs * 12)
        // Top & bottom double-sided surface with accurate radial slope normals
        for (side in intArrayOf(1, -1)) {
            val base = vertList.size / 6
            val yOff = if (side == 1) 0.008f else -0.008f
            for (ri in 0 until rings) {
                val r = radii[ri]
                val h = heights[ri] + yOff
                val rPrev = radii[(ri - 1).coerceAtLeast(0)]
                val rNext = radii[(ri + 1).coerceAtMost(rings - 1)]
                val hPrev = heights[(ri - 1).coerceAtLeast(0)]
                val hNext = heights[(ri + 1).coerceAtMost(rings - 1)]
                val slope = if (rNext > rPrev) (hNext - hPrev) / (rNext - rPrev) else 0f
                val nyRaw = 1f * side
                val nrRaw = -slope * side
                val nLen = sqrt((nyRaw * nyRaw + nrRaw * nrRaw).toDouble()).toFloat().coerceAtLeast(1e-4f)
                val ny = nyRaw / nLen
                val nr = nrRaw / nLen
                for (si in 0..segs) {
                    val a = 2.0 * PI * si / segs
                    val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
                    vertList.add(r * ca); vertList.add(h); vertList.add(r * sa)
                    vertList.add(nr * ca); vertList.add(ny); vertList.add(nr * sa)
                }
            }
            for (ri in 0 until rings - 1) {
                for (si in 0 until segs) {
                    val a = (base + ri * (segs + 1) + si).toShort()
                    val b = (a + segs + 1).toShort()
                    val c = (b + 1).toShort()
                    val d = (a + 1).toShort()
                    if (side == 1) {
                        indList.add(a); indList.add(b); indList.add(d)
                        indList.add(b); indList.add(c); indList.add(d)
                    } else {
                        indList.add(a); indList.add(d); indList.add(b)
                        indList.add(b); indList.add(d); indList.add(c)
                    }
                }
            }
        }
        return GlMesh(vertList.toFloatArray(), indList.toShortArray())
    }

    /** Crisp unit cube (-0.5..+0.5) with split face normals. */
    fun createBox(): GlMesh {
        val v = floatArrayOf(
            // Front (+Z)
            -0.5f, -0.5f,  0.5f,  0f,  0f,  1f,  0.5f, -0.5f,  0.5f,  0f,  0f,  1f,
             0.5f,  0.5f,  0.5f,  0f,  0f,  1f, -0.5f,  0.5f,  0.5f,  0f,  0f,  1f,
            // Back (-Z)
             0.5f, -0.5f, -0.5f,  0f,  0f, -1f, -0.5f, -0.5f, -0.5f,  0f,  0f, -1f,
            -0.5f,  0.5f, -0.5f,  0f,  0f, -1f,  0.5f,  0.5f, -0.5f,  0f,  0f, -1f,
            // Left (-X)
            -0.5f, -0.5f, -0.5f, -1f,  0f,  0f, -0.5f, -0.5f,  0.5f, -1f,  0f,  0f,
            -0.5f,  0.5f,  0.5f, -1f,  0f,  0f, -0.5f,  0.5f, -0.5f, -1f,  0f,  0f,
            // Right (+X)
             0.5f, -0.5f,  0.5f,  1f,  0f,  0f,  0.5f, -0.5f, -0.5f,  1f,  0f,  0f,
             0.5f,  0.5f, -0.5f,  1f,  0f,  0f,  0.5f,  0.5f,  0.5f,  1f,  0f,  0f,
            // Top (+Y)
            -0.5f,  0.5f,  0.5f,  0f,  1f,  0f,  0.5f,  0.5f,  0.5f,  0f,  1f,  0f,
             0.5f,  0.5f, -0.5f,  0f,  1f,  0f, -0.5f,  0.5f, -0.5f,  0f,  1f,  0f,
            // Bottom (-Y)
            -0.5f, -0.5f, -0.5f,  0f, -1f,  0f,  0.5f, -0.5f, -0.5f,  0f, -1f,  0f,
             0.5f, -0.5f,  0.5f,  0f, -1f,  0f, -0.5f, -0.5f,  0.5f,  0f, -1f,  0f,
        )
        val inds = ShortArray(36)
        var k = 0
        for (f in 0 until 6) {
            val b = (f * 4).toShort()
            inds[k++] = b; inds[k++] = (b + 1).toShort(); inds[k++] = (b + 2).toShort()
            inds[k++] = b; inds[k++] = (b + 2).toShort(); inds[k++] = (b + 3).toShort()
        }
        return GlMesh(v, inds)
    }

    /** Flat circular stage disc in XZ plane (unit radius 1). */
    fun createFloorQuad(): GlMesh {
        val v = floatArrayOf(
            -1f, 0f, -1f, 0f, 1f, 0f,
             1f, 0f, -1f, 0f, 1f, 0f,
             1f, 0f,  1f, 0f, 1f, 0f,
            -1f, 0f,  1f, 0f, 1f, 0f,
        )
        val inds = shortArrayOf(0, 2, 1, 0, 3, 2)
        return GlMesh(v, inds)
    }
}

private const val MESH_VERT_SHADER = """#version 300 es
precision highp float;
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
uniform mat4 uMvp;
uniform mat4 uModel;
uniform mat3 uNormalMat;
out vec3 vWorldPos;
out vec3 vNormal;
void main() {
    vec4 wp = uModel * vec4(aPos, 1.0);
    vWorldPos = wp.xyz;
    vNormal = normalize(uNormalMat * aNormal);
    gl_Position = uMvp * vec4(aPos, 1.0);
}
"""

private const val MESH_FRAG_SHADER = """#version 300 es
precision highp float;
in vec3 vWorldPos;
in vec3 vNormal;
uniform vec3 uCamPos;
uniform vec3 uColor;
uniform vec3 uEmissive;
uniform float uAlpha;
uniform float uSpecPower;
uniform float uSpecStrength;
uniform float uRimStrength;
uniform float uHdrGain;
out vec4 fragColor;
void main() {
    vec3 N = normalize(vNormal);
    vec3 V = normalize(uCamPos - vWorldPos);
    // Studio three-point + hemisphere light (warm key, cool slate rim, gentle floor bounce)
    vec3 L1 = normalize(vec3(3.8, 7.2, 5.4));
    vec3 L2 = normalize(vec3(-5.0, 4.2, -4.5));
    float diff1 = max(dot(N, L1), 0.0);
    float diff2 = max(dot(N, L2), 0.0);
    float hemi = 0.5 + 0.5 * N.y;

    vec3 H1 = normalize(L1 + V);
    vec3 H2 = normalize(L2 + V);
    float spec1 = pow(max(dot(N, H1), 0.0), uSpecPower) * uSpecStrength;
    float spec2 = pow(max(dot(N, H2), 0.0), uSpecPower * 0.7) * (uSpecStrength * 0.45);
    float fresnel = pow(1.0 - max(dot(N, V), 0.0), 3.0) * uRimStrength;

    vec3 ambient = mix(vec3(0.10, 0.11, 0.15), vec3(0.26, 0.27, 0.32), hemi);
    vec3 lit = uColor * (ambient + diff1 * vec3(1.00, 0.96, 0.91) * 0.88 + diff2 * vec3(0.62, 0.74, 0.96) * 0.44);
    lit += vec3(1.00, 0.97, 0.93) * spec1 + vec3(0.70, 0.80, 1.00) * spec2;
    lit += mix(vec3(0.66, 0.74, 0.94), uColor, 0.35) * fresnel;
    lit += uEmissive;

    // Gentle tone-mapping in SDR; relax ceiling proportionally on real FP16 scRGB surfaces
    if (uHdrGain > 1.01) {
        float peak = max(lit.r, max(lit.g, lit.b));
        float shoulder = smoothstep(0.35, 1.15, peak);
        lit *= mix(1.0, uHdrGain, shoulder * 0.65);
        lit = lit / (vec3(1.0) + lit * (0.22 / uHdrGain));
    } else {
        lit = lit / (vec3(1.0) + lit * 0.22);
    }
    fragColor = vec4(lit, uAlpha);
}
"""

private const val FLOOR_FRAG_SHADER = """#version 300 es
precision highp float;
in vec3 vWorldPos;
in vec3 vNormal;
uniform vec3 uAccent;
uniform float uBeat;
uniform float uRadius;
uniform vec2 uHeadXZ;
uniform float uHeadYaw;
uniform float uShowBeam;
uniform float uHdrGain;
out vec4 fragColor;
void main() {
    float dist = length(vWorldPos.xz);
    float normR = dist / max(0.1, uRadius);
    if (normR > 1.0) discard;

    float edgeFade = smoothstep(1.0, 0.62, normR);
    vec3 base = mix(vec3(0.088, 0.094, 0.125), vec3(0.043, 0.047, 0.067), smoothstep(0.0, 0.95, normR));

    // Crisp subtle architectural distance rings (anti-aliased via smoothstep)
    float ring1 = 1.0 - smoothstep(0.004, 0.012, abs(normR - 0.34));
    float ring2 = 1.0 - smoothstep(0.004, 0.012, abs(normR - 0.66));
    float ring3 = 1.0 - smoothstep(0.004, 0.014, abs(normR - 0.92));
    float rings = (ring1 * 0.10 + ring2 * 0.13 + ring3 * 0.20) * edgeFade;

    // Crosshairs (ultra-subtle studio orientation lines)
    float axX = (1.0 - smoothstep(0.006, 0.022, abs(vWorldPos.x))) * 0.045 * edgeFade;
    float axZ = (1.0 - smoothstep(0.006, 0.022, abs(vWorldPos.z))) * 0.045 * edgeFade;

    // Soft acoustic beat wave ripple
    float pulseWaveR = fract(uBeat * 0.65);
    float wave = (1.0 - smoothstep(0.02, 0.085, abs(normR - (0.14 + pulseWaveR * 0.72)))) * uBeat * 0.18 * edgeFade;

    // Soft listener directional beam on floor
    float beam = 0.0;
    if (uShowBeam > 0.5) {
        vec2 d = vWorldPos.xz - uHeadXZ;
        float dLen = length(d);
        if (dLen > 0.15 && dLen < 2.8) {
            vec2 fwd = vec2(sin(uHeadYaw), cos(uHeadYaw));
            float align = dot(d / dLen, fwd);
            beam = smoothstep(0.72, 0.96, align) * smoothstep(2.8, 0.35, dLen) * 0.22;
        }
    }

    vec3 col = base + vec3(0.78, 0.82, 0.92) * (rings + axX + axZ) + uAccent * (wave + beam);
    if (uHdrGain > 1.01) {
        col += uAccent * (wave + beam) * ((uHdrGain - 1.0) * 0.6);
    }
    fragColor = vec4(col, edgeFade * 0.96);
}
"""

private fun compileShader(type: Int, src: String): Int {
    val id = GLES30.glCreateShader(type)
    GLES30.glShaderSource(id, src)
    GLES30.glCompileShader(id)
    val ok = IntArray(1)
    GLES30.glGetShaderiv(id, GLES30.GL_COMPILE_STATUS, ok, 0)
    if (ok[0] == 0) {
        GLES30.glDeleteShader(id)
        return 0
    }
    return id
}

private fun linkProgram(vs: String, fs: String): Int {
    val v = compileShader(GLES30.GL_VERTEX_SHADER, vs)
    val f = compileShader(GLES30.GL_FRAGMENT_SHADER, fs)
    if (v == 0 || f == 0) return 0
    val p = GLES30.glCreateProgram()
    GLES30.glAttachShader(p, v)
    GLES30.glAttachShader(p, f)
    GLES30.glLinkProgram(p)
    GLES30.glDeleteShader(v)
    GLES30.glDeleteShader(f)
    return p
}

/** Refined matte studio palette (pearl, champagne, slate-blue, mist-teal, muted coral — zero neon rainbow). */
private fun studioSourceColor(id: String): FloatArray = when (id) {
    "vocals" -> floatArrayOf(0.95f, 0.92f, 0.88f)   // Warm pearl ivory
    "sub", "kick" -> floatArrayOf(0.84f, 0.72f, 0.56f) // Champagne bronze
    "bass" -> floatArrayOf(0.76f, 0.68f, 0.58f)      // Warm brass
    "snare", "toms" -> floatArrayOf(0.88f, 0.63f, 0.52f) // Muted terracotta
    "hihat", "cymbals" -> floatArrayOf(0.58f, 0.80f, 0.82f) // Mist teal
    "piano" -> floatArrayOf(0.58f, 0.74f, 0.92f)     // Cool slate blue
    "guitar" -> floatArrayOf(0.86f, 0.60f, 0.68f)    // Dusty rose coral
    "strings" -> floatArrayOf(0.68f, 0.82f, 0.74f)   // Sage silver
    "backing" -> floatArrayOf(0.74f, 0.70f, 0.86f)   // Soft silver lavender
    "synth" -> floatArrayOf(0.64f, 0.74f, 0.96f)     // Glacier blue
    "air" -> floatArrayOf(0.80f, 0.86f, 0.90f)       // Mist white
    else -> floatArrayOf(0.82f, 0.84f, 0.88f)
}

private val KEY_IS_BLACK = BooleanArray(12) { it in setOf(1, 3, 6, 8, 10) }

internal object StageSourceRankingPolicy {
    fun rankTopActiveSources(
        energies: FloatArray,
        count: Int,
        isPlaying: Boolean,
        minEnergy: Float,
        maxChosen: Int,
        indexScratch: IntArray,
        chosenScratch: BooleanArray,
    ) {
        val safeCount = min(count, min(energies.size, min(indexScratch.size, chosenScratch.size)))
        for (i in 0 until chosenScratch.size) {
            chosenScratch[i] = false
        }
        if (!isPlaying || safeCount <= 0 || maxChosen <= 0) return

        for (i in 0 until safeCount) {
            indexScratch[i] = i
        }
        // Zero-allocation insertion sort (at most ~14 sources).
        for (i in 1 until safeCount) {
            val keyIdx = indexScratch[i]
            val keyEnergy = energies[keyIdx]
            var j = i - 1
            while (j >= 0 && energies[indexScratch[j]] < keyEnergy) {
                indexScratch[j + 1] = indexScratch[j]
                j--
            }
            indexScratch[j + 1] = keyIdx
        }

        val limit = min(maxChosen, safeCount)
        for (rank in 0 until limit) {
            val idx = indexScratch[rank]
            if (energies[idx] > minEnergy) {
                chosenScratch[idx] = true
            }
        }
    }
}

class OxytocinGlStageRenderer(
    private val onProjectionUpdate: (StageHudProjection) -> Unit,
) : GLSurfaceView.Renderer {

    @Volatile var mode: Int = 0 // 0 = Room, 1 = Drums
    @Volatile var isPlaying: Boolean = false
    @Volatile var camYaw: Float = -0.34f
    @Volatile var camPitch: Float = 0.48f
    @Volatile var isSpatialTrack: Boolean = false
    @Volatile var listenerPov: ListenerPovConfig = ListenerPovConfig()
    @Volatile var telemetry: OxytocinAudioTelemetrySnapshot = OxytocinAudioTelemetrySnapshot()
    @Volatile private var accentR: Float = 0.58f
    @Volatile private var accentG: Float = 0.74f
    @Volatile private var accentB: Float = 0.96f
    @Volatile var draggingListener: Boolean = false
    @Volatile var hdrHeadroom: Float = 1f
    @Volatile var isHdrSurface: Boolean = false
    @Volatile var onIdleStateChanged: ((Boolean) -> Unit)? = null

    fun setAccentRgb(r: Float, g: Float, b: Float) {
        accentR = r
        accentG = g
        accentB = b
    }

    private var meshProg = 0
    private var floorProg = 0

    // Mesh shader uniform locations
    private var uMvp = 0; private var uModel = 0; private var uNormalMat = 0
    private var uCamPos = 0; private var uColor = 0; private var uEmissive = 0
    private var uAlpha = 0; private var uSpecPower = 0; private var uSpecStrength = 0; private var uRimStrength = 0
    private var uHdrGain = 0

    // Floor shader uniform locations
    private var fMvp = 0; private var fModel = 0; private var fNormalMat = 0
    private var fAccent = 0; private var fBeat = 0; private var fRadius = 0
    private var fHeadXZ = 0; private var fHeadYaw = 0; private var fShowBeam = 0
    private var fHdrGain = 0

    private lateinit var sphere: GlMesh
    private lateinit var cylinder: GlMesh
    private lateinit var torus: GlMesh
    private lateinit var halfTorus: GlMesh
    private lateinit var cymbal: GlMesh
    private lateinit var box: GlMesh
    private lateinit var floorQuad: GlMesh

    private var viewW = 1
    private var viewH = 1

    // Zero-allocation matrix & math scratchpads
    private val projMat = FloatArray(16)
    private val viewMat = FloatArray(16)
    private val vpMat = FloatArray(16)
    private val modelMat = FloatArray(16)
    private val mvpMat = FloatArray(16)
    private val normalMat = FloatArray(9)
    private val tmpVec = FloatArray(4)
    private val camPos = FloatArray(3)
    private val accentScratch = FloatArray(3)

    // Pre-allocated drum & source ranking scratchpads (GL thread only)
    private val drumSeqScratch = IntArray(8)
    private val drumEnvScratch = FloatArray(8)
    private var sourceEnergyScratch = FloatArray(16)
    private var sourceIndexScratch = IntArray(16)
    private var sourceChosenScratch = BooleanArray(16)
    private var lastRankedTelemetry: OxytocinAudioTelemetrySnapshot? = null
    private var lastRankedPlaying: Boolean = false
    private var lastRankedSize: Int = -1

    // Smooth visual state across frames (GL thread only)
    private val smoothDrumSeq = IntArray(8)
    private val drumHitAtMs = LongArray(8) { -10_000L }
    private val drumRecoil = FloatArray(8)
    private var smoothSourceVis = FloatArray(14)
    private var lastFrameMs = 0L
    private var lastHudEmitMs = 0L
    private var lastDrawnCamYaw = Float.NaN
    private var lastDrawnCamPitch = Float.NaN
    private var lastDrawnMode = -1
    private var lastDrawnPov: ListenerPovConfig? = null
    private var settledSinceMs = 0L
    private var isIdleReported = false

    fun resetIdleTracking() {
        settledSinceMs = 0L
        isIdleReported = false
        lastFrameMs = 0L
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glClearColor(0.043f, 0.047f, 0.067f, 1.0f)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)

        meshProg = linkProgram(MESH_VERT_SHADER, MESH_FRAG_SHADER)
        floorProg = linkProgram(MESH_VERT_SHADER, FLOOR_FRAG_SHADER)

        uMvp = GLES30.glGetUniformLocation(meshProg, "uMvp")
        uModel = GLES30.glGetUniformLocation(meshProg, "uModel")
        uNormalMat = GLES30.glGetUniformLocation(meshProg, "uNormalMat")
        uCamPos = GLES30.glGetUniformLocation(meshProg, "uCamPos")
        uColor = GLES30.glGetUniformLocation(meshProg, "uColor")
        uEmissive = GLES30.glGetUniformLocation(meshProg, "uEmissive")
        uAlpha = GLES30.glGetUniformLocation(meshProg, "uAlpha")
        uSpecPower = GLES30.glGetUniformLocation(meshProg, "uSpecPower")
        uSpecStrength = GLES30.glGetUniformLocation(meshProg, "uSpecStrength")
        uRimStrength = GLES30.glGetUniformLocation(meshProg, "uRimStrength")
        uHdrGain = GLES30.glGetUniformLocation(meshProg, "uHdrGain")

        fMvp = GLES30.glGetUniformLocation(floorProg, "uMvp")
        fModel = GLES30.glGetUniformLocation(floorProg, "uModel")
        fNormalMat = GLES30.glGetUniformLocation(floorProg, "uNormalMat")
        fAccent = GLES30.glGetUniformLocation(floorProg, "uAccent")
        fBeat = GLES30.glGetUniformLocation(floorProg, "uBeat")
        fRadius = GLES30.glGetUniformLocation(floorProg, "uRadius")
        fHeadXZ = GLES30.glGetUniformLocation(floorProg, "uHeadXZ")
        fHeadYaw = GLES30.glGetUniformLocation(floorProg, "uHeadYaw")
        fShowBeam = GLES30.glGetUniformLocation(floorProg, "uShowBeam")
        fHdrGain = GLES30.glGetUniformLocation(floorProg, "uHdrGain")

        sphere = StageGeometryBuilder.createSphere(20, 28)
        cylinder = StageGeometryBuilder.createCylinder(36)
        torus = StageGeometryBuilder.createTorus(majorR = 1f, minorR = 0.065f, majorSegs = 40, minorSegs = 12, arcFraction = 1f)
        halfTorus = StageGeometryBuilder.createTorus(majorR = 1f, minorR = 0.095f, majorSegs = 28, minorSegs = 12, arcFraction = 0.5f)
        cymbal = StageGeometryBuilder.createCymbal(40)
        box = StageGeometryBuilder.createBox()
        floorQuad = StageGeometryBuilder.createFloorQuad()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewW = max(1, width)
        viewH = max(1, height)
        GLES30.glViewport(0, 0, viewW, viewH)
        val aspect = viewW.toFloat() / viewH.toFloat()
        Matrix.perspectiveM(projMat, 0, 42f, aspect, 0.25f, 45f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val nowMs = SystemClock.elapsedRealtime()
        val dt = if (lastFrameMs == 0L) 0.016f else ((nowMs - lastFrameMs) / 1000f).coerceIn(0.001f, 0.08f)
        lastFrameMs = nowMs

        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        if (meshProg == 0 || floorProg == 0) return

        val snap = telemetry
        val pov = listenerPov
        accentScratch[0] = accentR
        accentScratch[1] = accentG
        accentScratch[2] = accentB
        val acc = accentScratch
        val playing = isPlaying

        // Detect drum strikes from monotonic seq counters using zero-allocation scratch arrays
        val drums = snap.drumHits
        drumSeqScratch[0] = drums.kickSeq
        drumSeqScratch[1] = drums.snareSeq
        drumSeqScratch[2] = drums.hiHatSeq
        drumSeqScratch[3] = drums.highTomSeq
        drumSeqScratch[4] = drums.midTomSeq
        drumSeqScratch[5] = drums.floorTomSeq
        drumSeqScratch[6] = drums.crashSeq
        drumSeqScratch[7] = drums.rideSeq
        drumEnvScratch[0] = drums.kick
        drumEnvScratch[1] = drums.snare
        drumEnvScratch[2] = drums.hiHat
        drumEnvScratch[3] = drums.highTom
        drumEnvScratch[4] = drums.midTom
        drumEnvScratch[5] = drums.floorTom
        drumEnvScratch[6] = drums.crash
        drumEnvScratch[7] = drums.ride
        var anyDrumMoving = false
        for (i in 0..7) {
            if (drumSeqScratch[i] != smoothDrumSeq[i]) {
                smoothDrumSeq[i] = drumSeqScratch[i]
                if (playing && drumEnvScratch[i] > 0.10f) {
                    drumHitAtMs[i] = nowMs
                    drumRecoil[i] = drumEnvScratch[i].coerceIn(0.58f, 1f)
                }
            }
            val target = if (playing) drumEnvScratch[i] else 0f
            drumRecoil[i] = max(target, drumRecoil[i] * exp(-dt / 0.10f))
            if (drumRecoil[i] > 0.002f) anyDrumMoving = true
        }

        // Fit the scene to the actual visible viewport, including narrow phone layouts.
        val drumsMode = mode == 1
        val aspect = viewW.toFloat() / viewH
        val framing = max(1f, 1.05f / aspect)
        val dist = (if (drumsMode) 5.8f else 7.6f) * framing
        val pitch = if (drumsMode) {
            (camPitch * 0.65f + 0.22f).coerceIn(0.24f, 1.08f)
        } else {
            camPitch.coerceIn(0.16f, 1.15f)
        }
        val yaw = camYaw
        val targetY = if (drumsMode) 0.94f else 0.68f
        camPos[0] = (sin(yaw) * cos(pitch) * dist)
        camPos[1] = (sin(pitch) * dist + targetY)
        camPos[2] = (cos(yaw) * cos(pitch) * dist)

        Matrix.setLookAtM(viewMat, 0, camPos[0], camPos[1], camPos[2], 0f, targetY, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMat, 0, projMat, 0, viewMat, 0)

        var anySourceMoving = false
        if (drumsMode) {
            drawDrumKitScene(nowMs, snap, acc)
        } else {
            anySourceMoving = drawStudioRoomScene(nowMs, dt, snap, pov, acc, playing)
        }

        val cameraChanged = yaw != lastDrawnCamYaw ||
            pitch != lastDrawnCamPitch ||
            mode != lastDrawnMode ||
            pov != lastDrawnPov
        lastDrawnCamYaw = yaw
        lastDrawnCamPitch = pitch
        lastDrawnMode = mode
        lastDrawnPov = pov

        val active = playing || draggingListener || anyDrumMoving || anySourceMoving || cameraChanged
        if (active) {
            settledSinceMs = 0L
            if (isIdleReported) {
                isIdleReported = false
                onIdleStateChanged?.invoke(false)
            }
        } else {
            if (settledSinceMs == 0L) {
                settledSinceMs = nowMs
            } else if (!isIdleReported && nowMs - settledSinceMs >= 250L) {
                isIdleReported = true
                onIdleStateChanged?.invoke(true)
            }
        }
    }

    private fun effectiveHdrGain(): Float =
        if (isHdrSurface && hdrHeadroom > 1.01f) hdrHeadroom.coerceIn(1f, 4f) else 1f

    private fun drawFloor(radius: Float, beat: Float, headX: Float, headZ: Float, headYawRad: Float, showBeam: Boolean, acc: FloatArray) {
        GLES30.glUseProgram(floorProg)
        GLES30.glDepthMask(false)
        Matrix.setIdentityM(modelMat, 0)
        Matrix.scaleM(modelMat, 0, radius, 1f, radius)
        Matrix.multiplyMM(mvpMat, 0, vpMat, 0, modelMat, 0)
        setNormalIdentity()
        GLES30.glUniformMatrix4fv(fMvp, 1, false, mvpMat, 0)
        GLES30.glUniformMatrix4fv(fModel, 1, false, modelMat, 0)
        GLES30.glUniformMatrix3fv(fNormalMat, 1, false, normalMat, 0)
        GLES30.glUniform3f(fAccent, acc[0], acc[1], acc[2])
        GLES30.glUniform1f(fBeat, beat)
        GLES30.glUniform1f(fRadius, radius)
        GLES30.glUniform2f(fHeadXZ, headX, headZ)
        GLES30.glUniform1f(fHeadYaw, headYawRad)
        GLES30.glUniform1f(fShowBeam, if (showBeam) 1f else 0f)
        GLES30.glUniform1f(fHdrGain, effectiveHdrGain())
        floorQuad.draw()
        GLES30.glDepthMask(true)
    }

    private fun beginMeshPass() {
        GLES30.glUseProgram(meshProg)
        GLES30.glUniform3f(uCamPos, camPos[0], camPos[1], camPos[2])
        GLES30.glUniform1f(uHdrGain, effectiveHdrGain())
    }

    private fun drawMesh(
        mesh: GlMesh,
        r: Float, g: Float, b: Float,
        alpha: Float = 1f,
        emR: Float = 0f, emG: Float = 0f, emB: Float = 0f,
        specPower: Float = 42f,
        specStrength: Float = 0.45f,
        rimStrength: Float = 0.25f,
    ) {
        Matrix.multiplyMM(mvpMat, 0, vpMat, 0, modelMat, 0)
        computeNormalMat3(modelMat, normalMat)
        GLES30.glUniformMatrix4fv(uMvp, 1, false, mvpMat, 0)
        GLES30.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
        GLES30.glUniformMatrix3fv(uNormalMat, 1, false, normalMat, 0)
        GLES30.glUniform3f(uColor, r, g, b)
        GLES30.glUniform3f(uEmissive, emR, emG, emB)
        GLES30.glUniform1f(uAlpha, alpha)
        GLES30.glUniform1f(uSpecPower, specPower)
        GLES30.glUniform1f(uSpecStrength, specStrength)
        GLES30.glUniform1f(uRimStrength, rimStrength)
        mesh.draw()
    }

    // === MODE 0: UNCROWDED 3D ACOUSTIC STUDIO ROOM ===
    private fun drawStudioRoomScene(
        nowMs: Long,
        dt: Float,
        snap: OxytocinAudioTelemetrySnapshot,
        pov: ListenerPovConfig,
        acc: FloatArray,
        playing: Boolean,
    ): Boolean {
        val hx = pov.x * 2.0f
        val hz = pov.z * 1.7f
        val hy = 0.85f
        val headYawRad = Math.toRadians(pov.yawDeg.toDouble()).toFloat()

        // Matte obsidian studio floor disc with subtle rings & directional beam
        drawFloor(radius = 3.9f, beat = if (playing) snap.beatPulse else 0f, headX = hx, headZ = hz, headYawRad = headYawRad, showBeam = true, acc = acc)
        beginMeshPass()

        // Real 3D Studio Monitor Speakers around the perimeter (Stereo = 2; Dolby = 5.1/7.1 + 2 overhead pods)
        val zones = snap.zoneEnergies
        fun zoneE(i: Int) = if (playing && i < zones.size) zones[i].coerceIn(0f, 1f) else 0f
        if (isSpatialTrack || snap.isMultichannel) {
            drawStudioMonitor(-2.45f, 1.02f, -2.15f, yawDeg = 38f, energy = zoneE(3), overhead = false)
            drawStudioMonitor(2.45f, 1.02f, -2.15f, yawDeg = -38f, energy = zoneE(4), overhead = false)
            drawStudioMonitor(0f, 1.02f, -2.85f, yawDeg = 0f, energy = zoneE(0), overhead = false)
            drawStudioMonitor(-2.95f, 1.08f, 1.05f, yawDeg = 112f, energy = zoneE(5), overhead = false)
            drawStudioMonitor(2.95f, 1.08f, 1.05f, yawDeg = -112f, energy = zoneE(6), overhead = false)
            // Overhead Atmos ceiling pods
            drawStudioMonitor(-1.45f, 2.38f, -0.3f, yawDeg = 18f, energy = zoneE(5) * 0.8f, overhead = true)
            drawStudioMonitor(1.45f, 2.38f, -0.3f, yawDeg = -18f, energy = zoneE(6) * 0.8f, overhead = true)
        } else {
            drawStudioMonitor(-2.35f, 1.04f, -1.95f, yawDeg = 36f, energy = zoneE(3), overhead = false)
            drawStudioMonitor(2.35f, 1.04f, -1.95f, yawDeg = -36f, energy = zoneE(4), overhead = false)
        }

        // Sculpted 3D Listener Head + Brushed Aluminum Studio Headphones
        drawListenerSculpture(hx, hy, hz, pov.yawDeg, draggingListener)

        // Strictly uncrowded sound sources: rank only when telemetry/play state changes using scratch buffers
        val allSources = snap.sources
        val srcCount = allSources.size
        if (srcCount > sourceEnergyScratch.size) {
            sourceEnergyScratch = FloatArray(srcCount)
            sourceIndexScratch = IntArray(srcCount)
            sourceChosenScratch = BooleanArray(srcCount)
            lastRankedSize = -1
        }
        if (srcCount > smoothSourceVis.size) {
            smoothSourceVis = smoothSourceVis.copyOf(srcCount)
        }
        if (snap !== lastRankedTelemetry || playing != lastRankedPlaying || srcCount != lastRankedSize) {
            for (i in 0 until srcCount) {
                sourceEnergyScratch[i] = allSources[i].energy
            }
            StageSourceRankingPolicy.rankTopActiveSources(
                energies = sourceEnergyScratch,
                count = srcCount,
                isPlaying = playing,
                minEnergy = 0.16f,
                maxChosen = 6,
                indexScratch = sourceIndexScratch,
                chosenScratch = sourceChosenScratch,
            )
            lastRankedTelemetry = snap
            lastRankedPlaying = playing
            lastRankedSize = srcCount
        }

        val shouldEmitHud = nowMs - lastHudEmitMs >= 33L
        val labels: ArrayList<StageScreenLabel>? = if (shouldEmitHud) ArrayList(5) else null
        var anySourceMoving = false
        for (i in 0 until srcCount) {
            val src = allSources[i]
            val targetVis = if (sourceChosenScratch[i]) 1f else 0f
            val rate = if (targetVis > smoothSourceVis[i]) dt * 5.2f else dt * 2.6f
            smoothSourceVis[i] = (smoothSourceVis[i] + (targetVis - smoothSourceVis[i]) * rate).coerceIn(0f, 1f)
            val vis = smoothSourceVis[i]
            if (vis > 0.002f) anySourceMoving = true
            if (vis < 0.04f) continue

            val wx = src.x * 2.3f
            val wy = 0.42f + src.y * 1.48f
            val wz = -src.z * 2.0f // Positive z in telemetry = front (toward monitors at -Z)
            val col = studioSourceColor(src.id)
            val e = src.energy.coerceIn(0f, 1f)
            val radius = (0.14f + e * 0.16f) * (0.55f + 0.45f * vis)

            // Ground shadow puck directly beneath orb
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, wx, 0.015f, wz)
            Matrix.scaleM(modelMat, 0, radius * 1.45f, 0.01f, radius * 1.45f)
            drawMesh(cylinder, col[0] * 0.5f, col[1] * 0.5f, col[2] * 0.5f, alpha = 0.22f * vis, specStrength = 0f, rimStrength = 0f)

            // Sleek ceramic/pearl 3D orb
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, wx, wy, wz)
            Matrix.scaleM(modelMat, 0, radius, radius, radius)
            drawMesh(
                sphere, col[0], col[1], col[2], alpha = 0.90f * vis,
                emR = col[0] * e * 0.42f, emG = col[1] * e * 0.42f, emB = col[2] * e * 0.42f,
                specPower = 68f, specStrength = 0.72f, rimStrength = 0.45f,
            )

            // Thin subtle satin ring around strong hits
            if (e > 0.50f) {
                Matrix.setIdentityM(modelMat, 0)
                Matrix.translateM(modelMat, 0, wx, wy, wz)
                Matrix.rotateM(modelMat, 0, 90f * 0.35f, 1f, 0f, 0f)
                val ringScale = radius * (1.35f + (e - 0.5f) * 0.75f)
                Matrix.scaleM(modelMat, 0, ringScale, ringScale * 0.6f, ringScale)
                drawMesh(torus, col[0], col[1], col[2], alpha = (e - 0.48f) * 0.85f * vis, emR = col[0] * 0.3f, emG = col[1] * 0.3f, emB = col[2] * 0.3f)
            }

            if (labels != null && vis > 0.48f && labels.size < 5) {
                val sx = projectToScreenX(wx, wy - radius - 0.14f, wz)
                val sy = projectToScreenY(wx, wy - radius - 0.14f, wz)
                if (sx in 20f..(viewW - 20f) && sy in 20f..(viewH - 20f)) {
                    labels.add(StageScreenLabel(src.id, src.label, sx, sy, e * vis, col[0], col[1], col[2]))
                }
            }
        }

        if (shouldEmitHud && labels != null) {
            lastHudEmitMs = nowMs
            val hsx = projectToScreenX(hx, hy, hz)
            val hsy = projectToScreenY(hx, hy, hz)
            onProjectionUpdate(StageHudProjection(labels = labels, headX = hsx, headY = hsy, viewW = viewW.toFloat(), viewH = viewH.toFloat()))
        }
        return anySourceMoving
    }

    private fun drawStudioMonitor(x: Float, y: Float, z: Float, yawDeg: Float, energy: Float, overhead: Boolean) {
        if (!overhead) {
            // Matte black studio stand pole + weighted base
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, x, y * 0.5f - 0.12f, z)
            Matrix.scaleM(modelMat, 0, 0.032f, max(0.2f, y - 0.24f), 0.032f)
            drawMesh(cylinder, 0.16f, 0.17f, 0.20f, specPower = 38f, specStrength = 0.55f)

            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, x, 0.025f, z)
            Matrix.scaleM(modelMat, 0, 0.28f, 0.04f, 0.28f)
            drawMesh(cylinder, 0.11f, 0.12f, 0.15f, specPower = 24f, specStrength = 0.25f)
        }
        // Cabinet body
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, x, y, z)
        Matrix.rotateM(modelMat, 0, yawDeg, 0f, 1f, 0f)
        if (overhead) Matrix.rotateM(modelMat, 0, 52f, 1f, 0f, 0f)
        Matrix.scaleM(modelMat, 0, if (overhead) 0.34f else 0.38f, if (overhead) 0.34f else 0.52f, 0.30f)
        drawMesh(box, 0.13f, 0.14f, 0.18f, specPower = 28f, specStrength = 0.34f, rimStrength = 0.28f)

        // Pulsing woofer cone facing listener
        val pulse = 1f + energy * 0.14f
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, x, y, z)
        Matrix.rotateM(modelMat, 0, yawDeg, 0f, 1f, 0f)
        if (overhead) Matrix.rotateM(modelMat, 0, 52f, 1f, 0f, 0f)
        Matrix.translateM(modelMat, 0, 0f, if (overhead) 0f else -0.06f, 0.16f)
        Matrix.rotateM(modelMat, 0, 90f, 1f, 0f, 0f)
        Matrix.scaleM(modelMat, 0, 0.13f * pulse, 0.04f, 0.13f * pulse)
        drawMesh(
            cylinder, 0.32f, 0.34f, 0.38f,
            emR = energy * 0.32f, emG = energy * 0.36f, emB = energy * 0.45f,
            specPower = 60f, specStrength = 0.65f,
        )
    }

    private fun drawListenerSculpture(x: Float, y: Float, z: Float, yawDeg: Float, selected: Boolean) {
        // Subtle pedestal shadow
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, x, 0.015f, z)
        Matrix.scaleM(modelMat, 0, 0.42f, 0.012f, 0.42f)
        drawMesh(cylinder, 0.90f, 0.92f, 0.96f, alpha = if (selected) 0.34f else 0.16f, specStrength = 0f, rimStrength = 0f)

        // Sculpted porcelain head
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, x, y, z)
        Matrix.rotateM(modelMat, 0, yawDeg, 0f, 1f, 0f)
        Matrix.scaleM(modelMat, 0, 0.27f, 0.30f, 0.28f)
        drawMesh(sphere, 0.90f, 0.89f, 0.92f, specPower = 48f, specStrength = 0.42f, rimStrength = 0.40f)

        // Brushed aluminum earcups (left & right)
        for (side in floatArrayOf(-1f, 1f)) {
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, x, y, z)
            Matrix.rotateM(modelMat, 0, yawDeg, 0f, 1f, 0f)
            Matrix.translateM(modelMat, 0, side * 0.29f, 0f, 0f)
            Matrix.rotateM(modelMat, 0, 90f, 0f, 0f, 1f)
            Matrix.scaleM(modelMat, 0, 0.13f, 0.11f, 0.13f)
            drawMesh(cylinder, 0.62f, 0.65f, 0.72f, specPower = 80f, specStrength = 0.78f, rimStrength = 0.38f)
        }

        // Curved studio headband arc
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, x, y + 0.03f, z)
        Matrix.rotateM(modelMat, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMat, 0, 90f, 1f, 0f, 0f)
        Matrix.scaleM(modelMat, 0, 0.30f, 0.28f, 0.32f)
        drawMesh(halfTorus, 0.78f, 0.80f, 0.86f, specPower = 88f, specStrength = 0.82f)

        // Tiny subtle indicator nose pointing forward toward stage
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, x, y - 0.02f, z)
        Matrix.rotateM(modelMat, 0, yawDeg, 0f, 1f, 0f)
        Matrix.translateM(modelMat, 0, 0f, 0f, 0.27f)
        Matrix.scaleM(modelMat, 0, 0.055f, 0.055f, 0.08f)
        drawMesh(sphere, 0.94f, 0.76f, 0.66f, specPower = 24f, specStrength = 0.22f)

        if (selected) {
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, x, 0.025f, z)
            Matrix.scaleM(modelMat, 0, 0.62f, 0.35f, 0.62f)
            drawMesh(torus, 1f, 1f, 1f, alpha = 0.75f, emR = 0.5f, emG = 0.5f, emB = 0.55f)
        }
    }

    // === MODE 1: REAL 3D 8-PIECE ACOUSTIC DRUM KIT ===
    private fun drawDrumKitScene(nowMs: Long, snap: OxytocinAudioTelemetrySnapshot, acc: FloatArray) {
        drawFloor(radius = 3.2f, beat = if (isPlaying) snap.beatPulse else 0f, headX = 0f, headZ = 0f, headYawRad = 0f, showBeam = false, acc = acc)
        beginMeshPass()

        fun wobble(idx: Int, freq: Float, decay: Float): Float {
            val age = (nowMs - drumHitAtMs[idx]) / 1000f
            return if (age in 0f..2.2f) sin(age * freq) * exp(-age * decay) else 0f
        }

        // 0. Kick / Bass Drum (horizontal cylinder facing listener, chrome hoops, resonant cream head)
        val kickRec = drumRecoil[0]
        val kickScale = 1f + kickRec * 0.08f
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, 0f, 0.72f, -0.35f)
        Matrix.rotateM(modelMat, 0, 90f, 1f, 0f, 0f)
        Matrix.scaleM(modelMat, 0, 0.72f * kickScale, 0.88f, 0.72f * kickScale)
        drawMesh(cylinder, 0.14f, 0.15f, 0.20f, specPower = 64f, specStrength = 0.62f, rimStrength = 0.32f)
        // Front resonant cream skin
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, 0f, 0.72f, 0.10f + kickRec * 0.06f)
        Matrix.rotateM(modelMat, 0, 90f, 1f, 0f, 0f)
        Matrix.scaleM(modelMat, 0, 0.66f * kickScale, 0.04f, 0.66f * kickScale)
        drawMesh(cylinder, 0.88f, 0.85f, 0.80f, emR = 0.55f * kickRec, emG = 0.44f * kickRec, emB = 0.30f * kickRec, specPower = 24f, specStrength = 0.30f)
        // Chrome front hoop
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, 0f, 0.72f, 0.10f)
        Matrix.rotateM(modelMat, 0, 90f, 1f, 0f, 0f)
        Matrix.scaleM(modelMat, 0, 0.72f, 0.9f, 0.72f)
        drawMesh(torus, 0.78f, 0.80f, 0.84f, emR = 0.4f * kickRec, emG = 0.3f * kickRec, emB = 0.2f * kickRec, specPower = 96f, specStrength = 0.85f)

        // 1. Snare Drum (left-center, tilted slightly toward player)
        drawDrumShell(x = -0.92f, y = 0.78f, z = 0.42f, radius = 0.42f, height = 0.24f, tiltX = -10f, hit = drumRecoil[1], shellR = 0.20f, shellG = 0.21f, shellB = 0.26f, flashR = 0.95f, flashG = 0.62f, flashB = 0.42f)
        drawStandPole(-0.92f, 0.68f, 0.42f)

        // 3. High Rack Tom (above kick left)
        drawDrumShell(x = -0.44f, y = 1.48f, z = -0.22f, radius = 0.34f, height = 0.32f, tiltX = 24f, hit = drumRecoil[3], shellR = 0.18f, shellG = 0.20f, shellB = 0.28f, flashR = 0.60f, flashG = 0.76f, flashB = 0.98f)
        // 4. Mid Rack Tom (above kick right)
        drawDrumShell(x = 0.44f, y = 1.44f, z = -0.22f, radius = 0.38f, height = 0.36f, tiltX = 24f, hit = drumRecoil[4], shellR = 0.18f, shellG = 0.20f, shellB = 0.28f, flashR = 0.56f, flashG = 0.82f, flashB = 0.92f)
        // 5. Floor Tom (right side on stand)
        drawDrumShell(x = 1.12f, y = 0.76f, z = 0.36f, radius = 0.48f, height = 0.56f, tiltX = -6f, hit = drumRecoil[5], shellR = 0.16f, shellG = 0.17f, shellB = 0.23f, flashR = 0.88f, flashG = 0.58f, flashB = 0.66f)
        drawStandPole(1.12f, 0.48f, 0.36f)

        // 2. Hi-Hat (far left, stacked bronze discs)
        drawCymbalAssembly(x = -1.62f, y = 1.28f, z = 0.18f, radius = 0.46f, tiltX = 5f, tiltZ = wobble(2, 26f, 7.5f) * 10f, hit = drumRecoil[2], hiHatBottom = true)
        drawStandPole(-1.62f, 1.28f, 0.18f)
        // 6. Crash Cymbal (back-left high)
        drawCymbalAssembly(x = -1.32f, y = 1.98f, z = -0.78f, radius = 0.58f, tiltX = 16f, tiltZ = wobble(6, 17f, 4.2f) * 18f, hit = drumRecoil[6], hiHatBottom = false)
        drawStandPole(-1.32f, 1.98f, -0.78f)
        // 7. Ride Cymbal (back-right)
        drawCymbalAssembly(x = 1.38f, y = 1.78f, z = -0.62f, radius = 0.66f, tiltX = 14f, tiltZ = wobble(7, 20f, 5.2f) * 13f, hit = drumRecoil[7], hiHatBottom = false)
        drawStandPole(1.38f, 1.78f, -0.62f)
    }

    private fun drawDrumShell(
        x: Float, y: Float, z: Float, radius: Float, height: Float, tiltX: Float, hit: Float,
        shellR: Float, shellG: Float, shellB: Float,
        flashR: Float, flashG: Float, flashB: Float,
    ) {
        val recoilY = -hit * 0.08f
        // Shell body
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, x, y + recoilY, z)
        Matrix.rotateM(modelMat, 0, tiltX, 1f, 0f, 0f)
        Matrix.scaleM(modelMat, 0, radius, height, radius)
        drawMesh(cylinder, shellR, shellG, shellB, specPower = 60f, specStrength = 0.58f, rimStrength = 0.30f)
        // Cream coated drumhead (glows gently on strike)
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, x, y + recoilY, z)
        Matrix.rotateM(modelMat, 0, tiltX, 1f, 0f, 0f)
        Matrix.translateM(modelMat, 0, 0f, height * 0.5f + 0.01f, 0f)
        Matrix.scaleM(modelMat, 0, radius * 0.94f, 0.025f, radius * 0.94f)
        drawMesh(cylinder, 0.90f, 0.87f, 0.82f, emR = flashR * hit * 0.65f, emG = flashG * hit * 0.65f, emB = flashB * hit * 0.65f, specPower = 20f, specStrength = 0.28f)
        // Chrome tension hoop
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, x, y + recoilY, z)
        Matrix.rotateM(modelMat, 0, tiltX, 1f, 0f, 0f)
        Matrix.translateM(modelMat, 0, 0f, height * 0.5f + 0.01f, 0f)
        Matrix.scaleM(modelMat, 0, radius * 1.01f, 0.52f, radius * 1.01f)
        drawMesh(torus, 0.80f, 0.82f, 0.86f, emR = flashR * hit * 0.45f, emG = flashG * hit * 0.45f, emB = flashB * hit * 0.45f, specPower = 96f, specStrength = 0.88f)
    }

    private fun drawCymbalAssembly(x: Float, y: Float, z: Float, radius: Float, tiltX: Float, tiltZ: Float, hit: Float, hiHatBottom: Boolean) {
        if (hiHatBottom) {
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, x, y - 0.055f, z)
            Matrix.rotateM(modelMat, 0, 180f, 1f, 0f, 0f)
            Matrix.scaleM(modelMat, 0, radius * 0.98f, 0.72f, radius * 0.98f)
            drawMesh(cymbal, 0.78f, 0.64f, 0.36f, specPower = 82f, specStrength = 0.85f)
        }
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, x, y, z)
        Matrix.rotateM(modelMat, 0, tiltX, 1f, 0f, 0f)
        Matrix.rotateM(modelMat, 0, tiltZ, 0f, 0f, 1f)
        Matrix.scaleM(modelMat, 0, radius, 1f, radius)
        drawMesh(
            cymbal, 0.86f, 0.71f, 0.42f,
            emR = hit * 0.55f, emG = hit * 0.44f, emB = hit * 0.22f,
            specPower = 90f, specStrength = 0.92f, rimStrength = 0.34f,
        )
    }

    private fun drawStandPole(x: Float, topY: Float, z: Float) {
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, x, topY * 0.5f, z)
        Matrix.scaleM(modelMat, 0, 0.025f, topY, 0.025f)
        drawMesh(cylinder, 0.68f, 0.70f, 0.75f, specPower = 84f, specStrength = 0.78f)
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, x, 0.02f, z)
        Matrix.scaleM(modelMat, 0, 0.26f, 0.03f, 0.26f)
        drawMesh(cylinder, 0.20f, 0.21f, 0.24f, specPower = 36f, specStrength = 0.35f)
    }

    private fun projectToScreenX(wx: Float, wy: Float, wz: Float): Float {
        tmpVec[0] = wx; tmpVec[1] = wy; tmpVec[2] = wz; tmpVec[3] = 1f
        val rx = vpMat[0] * wx + vpMat[4] * wy + vpMat[8] * wz + vpMat[12]
        val rw = vpMat[3] * wx + vpMat[7] * wy + vpMat[11] * wz + vpMat[15]
        if (rw <= 0.01f) return -999f
        return ((rx / rw) * 0.5f + 0.5f) * viewW
    }

    private fun projectToScreenY(wx: Float, wy: Float, wz: Float): Float {
        val ry = vpMat[1] * wx + vpMat[5] * wy + vpMat[9] * wz + vpMat[13]
        val rw = vpMat[3] * wx + vpMat[7] * wy + vpMat[11] * wz + vpMat[15]
        if (rw <= 0.01f) return -999f
        return (1f - ((ry / rw) * 0.5f + 0.5f)) * viewH
    }

    private fun setNormalIdentity() {
        normalMat[0] = 1f; normalMat[1] = 0f; normalMat[2] = 0f
        normalMat[3] = 0f; normalMat[4] = 1f; normalMat[5] = 0f
        normalMat[6] = 0f; normalMat[7] = 0f; normalMat[8] = 1f
    }

    /** Inverse-transpose upper-left 3x3 so non-uniformly scaled meshes keep accurate Blinn-Phong normals. */
    private fun computeNormalMat3(m: FloatArray, out: FloatArray) {
        val a00 = m[0]; val a01 = m[4]; val a02 = m[8]
        val a10 = m[1]; val a11 = m[5]; val a12 = m[9]
        val a20 = m[2]; val a21 = m[6]; val a22 = m[10]
        val b01 = a22 * a11 - a12 * a21
        val b11 = -a22 * a10 + a12 * a20
        val b21 = a21 * a10 - a11 * a20
        val det = a00 * b01 + a01 * b11 + a02 * b21
        if (det == 0f || !det.isFinite()) {
            setNormalIdentity()
            return
        }
        val inv = 1f / det
        out[0] = b01 * inv
        out[1] = (-a22 * a01 + a02 * a21) * inv
        out[2] = (a12 * a01 - a02 * a11) * inv
        out[3] = b11 * inv
        out[4] = (a22 * a00 - a02 * a20) * inv
        out[5] = (-a12 * a00 + a02 * a10) * inv
        out[6] = b21 * inv
        out[7] = (-a21 * a00 + a01 * a20) * inv
        out[8] = (a11 * a00 - a01 * a10) * inv
    }
}

/**
 * Hardware-rounded OpenGL ES 3.0 GLSurfaceView with FP16 scRGB / 10-bit Display P3 EGL negotiation,
 * MSAA fallback across Adreno/Mali/HyperOS GPUs, and API 34+ extended-range brightness signaling.
 */
class OxytocinGlStageView(
    context: Context,
    val stageRenderer: OxytocinGlStageRenderer,
    cornerRadiusPx: Float,
    private val enableHdrSurface: Boolean = false,
) : GLSurfaceView(context) {

    @Volatile
    private var selectedColorspace: Int = 0

    @Volatile
    private var desiredHdrRatio: Float = 1f

    @Volatile
    private var lastAppliedRatio: Float = -1f

    init {
        setEGLContextClientVersion(3)
        setEGLConfigChooser(object : EGLConfigChooser {
            override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
                val configs = arrayOfNulls<EGLConfig>(1)
                val count = IntArray(1)
                fun tryConfig(attrs: IntArray): EGLConfig? {
                    count[0] = 0
                    configs[0] = null
                    return if (egl.eglChooseConfig(display, attrs, configs, 1, count) && count[0] > 0) {
                        configs[0]
                    } else null
                }

                if (enableHdrSurface) {
                    val extensions = runCatching {
                        egl.eglQueryString(display, EGL10.EGL_EXTENSIONS).orEmpty()
                    }.getOrDefault("")
                    val hasKhrColorspace = extensions.contains("EGL_KHR_gl_colorspace")
                    val hasFloatPixel = extensions.contains("EGL_EXT_pixel_format_float")
                    val hasScrgb = extensions.contains("EGL_EXT_gl_colorspace_scrgb")
                    val hasP3Passthrough = extensions.contains("EGL_EXT_gl_colorspace_display_p3_passthrough")

                    // Priority 1: Real 16-bit FP16 scRGB HDR surface (> 1.0 extended range).
                    if (hasKhrColorspace && hasFloatPixel && hasScrgb) {
                        val fp16Msaa = intArrayOf(
                            EGL10.EGL_RED_SIZE, 16,
                            EGL10.EGL_GREEN_SIZE, 16,
                            EGL10.EGL_BLUE_SIZE, 16,
                            EGL10.EGL_ALPHA_SIZE, 16,
                            EGL10.EGL_DEPTH_SIZE, 16,
                            EGL_COLOR_COMPONENT_TYPE_EXT, EGL_COLOR_COMPONENT_TYPE_FLOAT_EXT,
                            EGL10.EGL_SAMPLE_BUFFERS, 1,
                            EGL10.EGL_SAMPLES, 4,
                            EGL10.EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT,
                            EGL10.EGL_NONE,
                        )
                        val fp16NoMsaa = intArrayOf(
                            EGL10.EGL_RED_SIZE, 16,
                            EGL10.EGL_GREEN_SIZE, 16,
                            EGL10.EGL_BLUE_SIZE, 16,
                            EGL10.EGL_ALPHA_SIZE, 16,
                            EGL10.EGL_DEPTH_SIZE, 16,
                            EGL_COLOR_COMPONENT_TYPE_EXT, EGL_COLOR_COMPONENT_TYPE_FLOAT_EXT,
                            EGL10.EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT,
                            EGL10.EGL_NONE,
                        )
                        val picked = tryConfig(fp16Msaa) ?: tryConfig(fp16NoMsaa)
                        if (picked != null) {
                            selectedColorspace = EGL_GL_COLORSPACE_SCRGB_EXT
                            stageRenderer.isHdrSurface = true
                            return picked
                        }
                    }

                    // Priority 2: 10-bit Display P3 passthrough (0..1 wide gamut, not > 1.0 float).
                    if (hasKhrColorspace && hasP3Passthrough) {
                        val p10Msaa = intArrayOf(
                            EGL10.EGL_RED_SIZE, 10,
                            EGL10.EGL_GREEN_SIZE, 10,
                            EGL10.EGL_BLUE_SIZE, 10,
                            EGL10.EGL_ALPHA_SIZE, 2,
                            EGL10.EGL_DEPTH_SIZE, 16,
                            EGL10.EGL_SAMPLE_BUFFERS, 1,
                            EGL10.EGL_SAMPLES, 4,
                            EGL10.EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT,
                            EGL10.EGL_NONE,
                        )
                        val p10NoMsaa = intArrayOf(
                            EGL10.EGL_RED_SIZE, 10,
                            EGL10.EGL_GREEN_SIZE, 10,
                            EGL10.EGL_BLUE_SIZE, 10,
                            EGL10.EGL_ALPHA_SIZE, 2,
                            EGL10.EGL_DEPTH_SIZE, 16,
                            EGL10.EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT,
                            EGL10.EGL_NONE,
                        )
                        val picked = tryConfig(p10Msaa) ?: tryConfig(p10NoMsaa)
                        if (picked != null) {
                            selectedColorspace = EGL_GL_COLORSPACE_DISPLAY_P3_PASSTHROUGH_EXT
                            stageRenderer.isHdrSurface = false
                            return picked
                        }
                    }
                }

                // Guaranteed fallback: standard 8-8-8-8 MSAA -> safe 8-8-8-8.
                selectedColorspace = 0
                stageRenderer.isHdrSurface = false
                val msaaAttrs = intArrayOf(
                    EGL10.EGL_RED_SIZE, 8,
                    EGL10.EGL_GREEN_SIZE, 8,
                    EGL10.EGL_BLUE_SIZE, 8,
                    EGL10.EGL_ALPHA_SIZE, 8,
                    EGL10.EGL_DEPTH_SIZE, 16,
                    EGL10.EGL_SAMPLE_BUFFERS, 1,
                    EGL10.EGL_SAMPLES, 4,
                    EGL10.EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT,
                    EGL10.EGL_NONE,
                )
                tryConfig(msaaAttrs)?.let { return it }
                val safeAttrs = intArrayOf(
                    EGL10.EGL_RED_SIZE, 8,
                    EGL10.EGL_GREEN_SIZE, 8,
                    EGL10.EGL_BLUE_SIZE, 8,
                    EGL10.EGL_ALPHA_SIZE, 8,
                    EGL10.EGL_DEPTH_SIZE, 16,
                    EGL10.EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT,
                    EGL10.EGL_NONE,
                )
                return tryConfig(safeAttrs) ?: throw IllegalStateException("No EGL ES 3.0 config available")
            }
        })
        setEGLWindowSurfaceFactory(object : EGLWindowSurfaceFactory {
            override fun createWindowSurface(
                egl: EGL10,
                display: EGLDisplay,
                config: EGLConfig,
                nativeWindow: Any,
            ): EGLSurface? {
                val cs = selectedColorspace
                if (cs != 0) {
                    val attrs = intArrayOf(EGL_GL_COLORSPACE_KHR, cs, EGL10.EGL_NONE)
                    val hdrSurface = runCatching {
                        egl.eglCreateWindowSurface(display, config, nativeWindow, attrs)
                    }.getOrNull()
                    if (hdrSurface != null && hdrSurface != EGL10.EGL_NO_SURFACE) {
                        stageRenderer.isHdrSurface = (cs == EGL_GL_COLORSPACE_SCRGB_EXT)
                        return hdrSurface
                    }
                }
                stageRenderer.isHdrSurface = false
                return egl.eglCreateWindowSurface(display, config, nativeWindow, null)
            }

            override fun destroySurface(egl: EGL10, display: EGLDisplay, surface: EGLSurface) {
                egl.eglDestroySurface(display, surface)
            }
        })
        preserveEGLContextOnPause = true
        setZOrderMediaOverlay(false)
        setRenderer(stageRenderer)
        stageRenderer.onIdleStateChanged = { idle ->
            post {
                val targetMode = if (idle) RENDERMODE_WHEN_DIRTY else RENDERMODE_CONTINUOUSLY
                if (renderMode != targetMode) {
                    renderMode = targetMode
                }
            }
        }
        renderMode = RENDERMODE_CONTINUOUSLY
        clipToOutline = true
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, cornerRadiusPx)
            }
        }
    }

    fun wakeRenderLoop(continuous: Boolean) {
        if (continuous) {
            stageRenderer.resetIdleTracking()
            if (renderMode != RENDERMODE_CONTINUOUSLY) {
                renderMode = RENDERMODE_CONTINUOUSLY
            }
        } else if (renderMode == RENDERMODE_WHEN_DIRTY) {
            requestRender()
        }
    }

    fun updateHdrHeadroom(ratio: Float) {
        desiredHdrRatio = ratio.coerceIn(1f, 8f)
        applySurfaceHdrBrightness()
        wakeRenderLoop(continuous = false)
    }

    override fun surfaceChanged(holder: android.view.SurfaceHolder, format: Int, w: Int, h: Int) {
        super.surfaceChanged(holder, format, w, h)
        lastAppliedRatio = -1f
        applySurfaceHdrBrightness()
    }

    private fun applySurfaceHdrBrightness() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
        val ratio = if (enableHdrSurface && stageRenderer.isHdrSurface) {
            desiredHdrRatio.coerceIn(1f, 8f)
        } else {
            1f
        }
        if (lastAppliedRatio == ratio) return
        runCatching {
            val sc = surfaceControl ?: return
            if (!sc.isValid) return
            SurfaceControl.Transaction()
                .setExtendedRangeBrightness(sc, ratio, ratio)
                .apply()
            lastAppliedRatio = ratio
        }
    }

    private companion object {
        const val EGL_OPENGL_ES3_BIT = 0x0040
        const val EGL_GL_COLORSPACE_KHR = 0x309D
        const val EGL_COLOR_COMPONENT_TYPE_EXT = 0x3339
        const val EGL_COLOR_COMPONENT_TYPE_FLOAT_EXT = 0x333B
        const val EGL_GL_COLORSPACE_SCRGB_EXT = 0x3351
        const val EGL_GL_COLORSPACE_DISPLAY_P3_PASSTHROUGH_EXT = 0x3490
    }
}
