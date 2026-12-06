package com.sadamusic.player.ui.components

import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sadamusic.player.audio.AudioBands
import com.sadamusic.player.audio.AudioSpectrumAnalyzer
import com.sadamusic.player.ui.theme.StudioThemeSpec
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure Kotlin kinematic state advancing strictly in proportion to real audio energy.
 * At silence/pause, phase and rotation deltas become exact 0f so the sculpture freezes in place.
 */
class ParticleKinematicState {
    var flowTime: Float = 1.85f
        private set
    var morphPhase: Float = 0.65f
        private set
    var rotY: Float = 0.42f
        private set
    var rotX: Float = 0.34f
        private set

    var energy: Float = 0f
        private set
    var bass: Float = 0f
        private set
    var mid: Float = 0f
        private set
    var high: Float = 0f
        private set

    /**
     * Advances simulation by [dtSec] using live [bands].
     * Returns true if visual state changed and a new GPU frame should be drawn.
     */
    fun step(bands: AudioBands, dtSec: Float): Boolean {
        val dt = dtSec.coerceIn(0f, 0.06f)

        val prevEnergy = energy
        val prevBass = bass
        val prevMid = mid
        val prevHigh = high

        if (bands.isSilent) {
            // Smoothly settle residual deformation to rest without advancing flow/rotation
            val settle = 0.80f
            energy *= settle
            bass *= settle
            mid *= settle
            high *= settle
            if (energy < 0.002f && bass < 0.002f && mid < 0.002f && high < 0.002f) {
                val changed = prevEnergy > 0f || prevBass > 0f || prevMid > 0f || prevHigh > 0f
                energy = 0f
                bass = 0f
                mid = 0f
                high = 0f
                return changed
            }
            return true
        }

        // Continuous audio-proportional smoothing
        energy += (bands.rms - energy) * 0.28f
        bass += (bands.bass - bass) * 0.32f
        mid += (bands.mid - mid) * 0.24f
        high += (bands.high - high) * 0.42f

        // Motion velocity scales directly with loudness + transients:
        // quiet sound -> delicate slow drift; loud sound -> rich expressive motion.
        val speedFactor = (energy * 1.15f + bass * 0.55f + bands.flux * 0.70f).coerceIn(0f, 2.4f)
        if (speedFactor > 0.002f) {
            flowTime += dt * (0.10f + speedFactor * 1.05f)
            morphPhase += dt * (0.06f + mid * 0.85f + bands.flux * 0.45f)
            rotY += dt * (0.05f + energy * 0.42f + bass * 0.22f)
            rotX += dt * (0.025f + mid * 0.22f)
        }
        return true
    }
}

private data class ParticleThemeUniforms(
    val c1r: Float, val c1g: Float, val c1b: Float,
    val c2r: Float, val c2g: Float, val c2b: Float,
    val alphaScale: Float
)

private fun deriveParticleUniforms(theme: StudioThemeSpec): ParticleThemeUniforms {
    val orb0 = theme.orbs.getOrNull(0)?.color
    val orb1 = theme.orbs.getOrNull(1)?.color
    val orb2 = theme.orbs.getOrNull(2)?.color

    return if (theme.isDark) {
        val core = if (orb2 != null) lerp(orb2, Color.White, 0.52f)
            else if (orb0 != null) lerp(orb0, Color.White, 0.58f)
            else Color(0xFFE6E8F0)
        val veil = if (orb0 != null) lerp(orb0, Color.White, 0.28f)
            else if (orb1 != null) lerp(orb1, Color.White, 0.32f)
            else Color(0xFF98A0B0)
        ParticleThemeUniforms(
            c1r = core.red, c1g = core.green, c1b = core.blue,
            c2r = veil.red, c2g = veil.green, c2b = veil.blue,
            alphaScale = 0.88f
        )
    } else {
        // On light themes (Daylight Mist / Pure White / Warm Paper / Album Light):
        // Crisp refined theme-tinted ink dots with subtle tonal depth
        val primary = if (orb0 != null) lerp(theme.text, orb0, 0.35f) else theme.text
        val secondary = if (orb1 != null) lerp(theme.textMuted, orb1, 0.45f) else theme.textMuted
        ParticleThemeUniforms(
            c1r = primary.red, c1g = primary.green, c1b = primary.blue,
            c2r = secondary.red, c2g = secondary.green, c2b = secondary.blue,
            alphaScale = 0.78f
        )
    }
}

/**
 * Transparent GPU-accelerated 3D Audio-Reactive Particle Simulation (OpenGL ES 2.0 on TextureView).
 * - Renders ~6,800 fine parametric particles forming a living 3D organic folded manifold.
 * - Zero box, zero card, zero glow/neon, transparent directly over LivingBackdrop.
 * - Strictly 30 FPS paced; pauses GPU thread when backgrounded, off-tab, or settled in silence.
 */
@Composable
fun AudioParticleSculpture(
    analyzer: AudioSpectrumAnalyzer,
    theme: StudioThemeSpec,
    isPlaying: Boolean,
    isVisible: Boolean,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember { mutableStateOf(true) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isResumed = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val renderer = remember { ParticleGlThread(analyzer) }

    LaunchedEffect(theme) {
        renderer.setThemeUniforms(deriveParticleUniforms(theme))
    }

    LaunchedEffect(isVisible, isResumed, isPlaying) {
        renderer.setActive(isVisible && isResumed, isPlaying)
    }

    DisposableEffect(Unit) {
        onDispose {
            renderer.shutdown()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextureView(ctx).apply {
                isOpaque = false
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                        renderer.onSurfaceAvailable(surface, width, height)
                    }

                    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
                        renderer.onSurfaceSizeChanged(width, height)
                    }

                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                        renderer.onSurfaceDestroyed()
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                }
            }
        }
    )
}

/**
 * Dedicated lightweight EGL14 + OpenGL ES 2.0 render thread locked to 30 FPS.
 * All 6,800 particle positions, 3D harmonic folds, rotations, and perspective projections
 * execute in parallel on the GPU vertex shader.
 */
private class ParticleGlThread(
    private val analyzer: AudioSpectrumAnalyzer
) {
    private val lock = Object()
    private val kinematics = ParticleKinematicState()

    @Volatile private var running = false
    @Volatile private var active = true
    @Volatile private var playingHint = false
    @Volatile private var needsSingleRedraw = true
    @Volatile private var themeUniforms = ParticleThemeUniforms(0.85f, 0.92f, 1f, 0.45f, 0.68f, 1f, 0.88f)

    private var surfaceTexture: SurfaceTexture? = null
    private var viewportW = 1
    private var viewportH = 1
    private var sizeDirty = false
    private var workerThread: Thread? = null

    fun setThemeUniforms(uniforms: ParticleThemeUniforms) {
        themeUniforms = uniforms
        synchronized(lock) {
            needsSingleRedraw = true
            lock.notifyAll()
        }
    }

    fun setActive(isActive: Boolean, isPlaying: Boolean) {
        synchronized(lock) {
            active = isActive
            playingHint = isPlaying
            if (isActive) needsSingleRedraw = true
            lock.notifyAll()
        }
    }

    fun onSurfaceAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        synchronized(lock) {
            surfaceTexture = surface
            viewportW = width.coerceAtLeast(1)
            viewportH = height.coerceAtLeast(1)
            sizeDirty = true
            needsSingleRedraw = true
            if (!running) {
                running = true
                workerThread = Thread(::renderLoop, "SadaParticleGL").apply {
                    priority = Thread.NORM_PRIORITY
                    start()
                }
            }
            lock.notifyAll()
        }
    }

    fun onSurfaceSizeChanged(width: Int, height: Int) {
        synchronized(lock) {
            viewportW = width.coerceAtLeast(1)
            viewportH = height.coerceAtLeast(1)
            sizeDirty = true
            needsSingleRedraw = true
            lock.notifyAll()
        }
    }

    fun onSurfaceDestroyed() {
        synchronized(lock) {
            running = false
            surfaceTexture = null
            lock.notifyAll()
        }
        runCatching { workerThread?.join(250L) }
        workerThread = null
    }

    fun shutdown() {
        onSurfaceDestroyed()
    }

    private fun renderLoop() {
        val surface = synchronized(lock) { surfaceTexture } ?: return

        var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
        var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
        var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
        var program = 0
        var vboId = 0

        try {
            eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (eglDisplay == EGL14.EGL_NO_DISPLAY) return
            val version = IntArray(2)
            if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) return

            val configAttribs = intArrayOf(
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfigs = IntArray(1)
            if (!EGL14.eglChooseConfig(eglDisplay, configAttribs, 0, configs, 0, 1, numConfigs, 0) || numConfigs[0] == 0) {
                return
            }
            val eglConfig = configs[0] ?: return

            val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
            eglContext = EGL14.eglCreateContext(eglDisplay, eglConfig, EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
            if (eglContext == EGL14.EGL_NO_CONTEXT) return

            eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, eglConfig, surface, intArrayOf(EGL14.EGL_NONE), 0)
            if (eglSurface == EGL14.EGL_NO_SURFACE) return

            if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) return

            program = buildProgram(VERTEX_SHADER, FRAGMENT_SHADER)
            if (program == 0) return

            val (particleBuffer, particleCount) = buildParticleMesh()
            val vbo = IntArray(1)
            GLES20.glGenBuffers(1, vbo, 0)
            vboId = vbo[0]
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
            GLES20.glBufferData(
                GLES20.GL_ARRAY_BUFFER,
                particleBuffer.capacity() * 4,
                particleBuffer,
                GLES20.GL_STATIC_DRAW
            )

            // Attribute & uniform locations (looked up once)
            val aParamLoc = GLES20.glGetAttribLocation(program, "aParam")
            val uFlowTimeLoc = GLES20.glGetUniformLocation(program, "uFlowTime")
            val uMorphLoc = GLES20.glGetUniformLocation(program, "uMorph")
            val uRotYLoc = GLES20.glGetUniformLocation(program, "uRotY")
            val uRotXLoc = GLES20.glGetUniformLocation(program, "uRotX")
            val uEnergyLoc = GLES20.glGetUniformLocation(program, "uEnergy")
            val uBassLoc = GLES20.glGetUniformLocation(program, "uBass")
            val uMidLoc = GLES20.glGetUniformLocation(program, "uMid")
            val uHighLoc = GLES20.glGetUniformLocation(program, "uHigh")
            val uAspectLoc = GLES20.glGetUniformLocation(program, "uAspect")
            val uPointScaleLoc = GLES20.glGetUniformLocation(program, "uPointScale")
            val uColor1Loc = GLES20.glGetUniformLocation(program, "uColor1")
            val uColor2Loc = GLES20.glGetUniformLocation(program, "uColor2")
            val uAlphaScaleLoc = GLES20.glGetUniformLocation(program, "uAlphaScale")

            GLES20.glDisable(GLES20.GL_DEPTH_TEST)
            GLES20.glEnable(GLES20.GL_BLEND)
            // Pre-multiplied alpha blend for crystal-clean composition over TextureView
            GLES20.glBlendFuncSeparate(
                GLES20.GL_ONE,
                GLES20.GL_ONE_MINUS_SRC_ALPHA,
                GLES20.GL_ONE,
                GLES20.GL_ONE_MINUS_SRC_ALPHA
            )

            val frameIntervalMs = 33L // Strictly 30 FPS
            var lastTickNs = System.nanoTime()

            while (running) {
                val frameStartMs = System.currentTimeMillis()
                val shouldRun: Boolean
                val isPlayingNow: Boolean
                val forceDraw: Boolean
                val w: Int
                val h: Int

                synchronized(lock) {
                    while (running && !active) {
                        runCatching { lock.wait() }
                    }
                    if (!running) break
                    shouldRun = active
                    isPlayingNow = playingHint
                    forceDraw = needsSingleRedraw
                    needsSingleRedraw = false
                    w = viewportW
                    h = viewportH
                    if (sizeDirty) {
                        sizeDirty = false
                    }
                }
                if (!shouldRun) continue

                val nowNs = System.nanoTime()
                val dtSec = ((nowNs - lastTickNs) / 1_000_000_000f).coerceIn(0.008f, 0.05f)
                lastTickNs = nowNs

                val bands = analyzer.sampleAndUpdate(frameStartMs)
                val changed = kinematics.step(bands, dtSec)

                if (changed || forceDraw) {
                    GLES20.glViewport(0, 0, w, h)
                    GLES20.glClearColor(0f, 0f, 0f, 0f)
                    GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

                    GLES20.glUseProgram(program)
                    GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
                    GLES20.glEnableVertexAttribArray(aParamLoc)
                    GLES20.glVertexAttribPointer(aParamLoc, 4, GLES20.GL_FLOAT, false, 16, 0)

                    val aspect = w.toFloat() / h.toFloat().coerceAtLeast(1f)
                    val minDim = minOf(w, h).toFloat().coerceAtLeast(200f)
                    val pointScale = (minDim / 260f).coerceIn(1.1f, 3.4f)
                    val c = themeUniforms

                    GLES20.glUniform1f(uFlowTimeLoc, kinematics.flowTime)
                    GLES20.glUniform1f(uMorphLoc, kinematics.morphPhase)
                    GLES20.glUniform1f(uRotYLoc, kinematics.rotY)
                    GLES20.glUniform1f(uRotXLoc, kinematics.rotX)
                    GLES20.glUniform1f(uEnergyLoc, kinematics.energy)
                    GLES20.glUniform1f(uBassLoc, kinematics.bass)
                    GLES20.glUniform1f(uMidLoc, kinematics.mid)
                    GLES20.glUniform1f(uHighLoc, kinematics.high)
                    GLES20.glUniform1f(uAspectLoc, aspect)
                    GLES20.glUniform1f(uPointScaleLoc, pointScale)
                    GLES20.glUniform3f(uColor1Loc, c.c1r, c.c1g, c.c1b)
                    GLES20.glUniform3f(uColor2Loc, c.c2r, c.c2g, c.c2b)
                    GLES20.glUniform1f(uAlphaScaleLoc, c.alphaScale)

                    GLES20.glDrawArrays(GLES20.GL_POINTS, 0, particleCount)
                    EGL14.eglSwapBuffers(eglDisplay, eglSurface)
                }

                // Pacing: 30 FPS when active/playing; low-power sleep when paused/silent
                val elapsed = System.currentTimeMillis() - frameStartMs
                val sleepMs = if (!isPlayingNow && bands.isSilent && !changed) {
                    120L
                } else {
                    (frameIntervalMs - elapsed).coerceAtLeast(4L)
                }
                synchronized(lock) {
                    if (running && !needsSingleRedraw) {
                        runCatching { lock.wait(sleepMs) }
                    }
                }
            }
        } finally {
            if (vboId != 0) {
                GLES20.glDeleteBuffers(1, intArrayOf(vboId), 0)
            }
            if (program != 0) {
                GLES20.glDeleteProgram(program)
            }
            if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(eglDisplay, eglSurface)
                if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(eglDisplay, eglContext)
                EGL14.eglTerminate(eglDisplay)
            }
        }
    }

    /**
     * Generates a 6,800-particle static parametric buffer uploaded once to GPU VRAM:
     * - 5,800 structured manifold points (u, v, layer=0, seed) forming interlocking 3D organic folds
     * - 1,000 fine orbital mist particles (u, v, layer=1, seed) for delicate depth & high-freq sparkle
     */
    private fun buildParticleMesh(): Pair<FloatBuffer, Int> {
        val uSteps = 116
        val vSteps = 50
        val manifoldCount = uSteps * vSteps // 5,800
        val mistCount = 1000
        val total = manifoldCount + mistCount

        val data = FloatArray(total * 4)
        var idx = 0

        // Structured parametric rose-sphere manifold (golden-jittered slightly to eliminate grid moire)
        for (iu in 0 until uSteps) {
            val uBase = iu.toFloat() / uSteps.toFloat()
            for (iv in 0 until vSteps) {
                val vBase = (iv.toFloat() + 0.5f) / vSteps.toFloat()
                val hash = pseudoRandom(iu * 73856093 xor iv * 19349663)
                data[idx++] = uBase + (hash - 0.5f) * (0.35f / uSteps)
                data[idx++] = vBase
                data[idx++] = 0.0f // manifold surface layer
                data[idx++] = hash
            }
        }

        // Delicate outer orbital dust particles (Fibonacci sphere distribution)
        val goldenAngle = PI * (3.0 - sqrt(5.0))
        for (i in 0 until mistCount) {
            val t = (i + 0.5) / mistCount.toDouble()
            val u = ((i * goldenAngle) / (2.0 * PI)).toFloat() % 1.0f
            val v = t.toFloat()
            val seed = pseudoRandom(i * 83492791 + 17)
            data[idx++] = u
            data[idx++] = v
            data[idx++] = 1.0f // atmospheric mist layer
            data[idx++] = seed
        }

        val buffer = ByteBuffer.allocateDirect(data.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(data)
        buffer.position(0)
        return buffer to total
    }

    private fun pseudoRandom(seed: Int): Float {
        var x = seed
        x = (x shl 13) xor x
        val n = (x * (x * x * 15731 + 789221) + 1376312589) and 0x7fffffff
        return n / 2147483647.0f
    }

    private fun buildProgram(vSrc: String, fSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vSrc)
        if (vs == 0) return 0
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fSrc)
        if (fs == 0) {
            GLES20.glDeleteShader(vs)
            return 0
        }
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        val status = IntArray(1)
        GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, status, 0)
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        if (status[0] == 0) {
            GLES20.glDeleteProgram(prog)
            return 0
        }
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            GLES20.glDeleteShader(shader)
            return 0
        }
        return shader
    }

    companion object {
        private const val VERTEX_SHADER = """
            precision highp float;

            attribute vec4 aParam; // x=u [0..1], y=v [0..1], z=layer (0=manifold,1=mist), w=seed

            uniform float uFlowTime;
            uniform float uMorph;
            uniform float uRotY;
            uniform float uRotX;
            uniform float uEnergy;
            uniform float uBass;
            uniform float uMid;
            uniform float uHigh;
            uniform float uAspect;
            uniform float uPointScale;
            uniform vec3 uColor1;
            uniform vec3 uColor2;
            uniform float uAlphaScale;

            varying vec3 vColor;
            varying float vAlpha;

            const float TWO_PI = 6.28318530718;
            const float PI = 3.14159265359;

            void main() {
                float u = aParam.x * TWO_PI;
                float v = aParam.y * PI;
                float layer = aParam.z;
                float seed = aParam.w;

                vec3 pos;
                float ridgeDensity = 0.5;

                if (layer < 0.5) {
                    // Organic 3D folded petal / spherical-harmonic manifold
                    // Mid frequencies smoothly evolve the fold curvature & harmonic twist
                    float petalWave = sin(3.0 * u + uMorph * 0.72 + sin(2.0 * v + uFlowTime * 0.45) * (0.85 + uMid * 0.95));
                    float ribbonWave = cos(2.0 * v - uMorph * 0.52 + cos(3.0 * u - uFlowTime * 0.35) * (0.55 + uMid * 0.65));

                    // Bass drives deep organic expansion & central lobe pulse
                    float baseR = 0.58 + 0.14 * uEnergy + 0.15 * uBass;
                    float foldR = baseR * (0.62 + 0.38 * abs(petalWave)) + 0.12 * ribbonWave * (0.35 + uMid * 0.85);

                    // High frequencies add crisp fine ripples along the silk-like folds
                    float microRipple = sin(14.0 * u + 9.0 * v + uFlowTime * 3.8 + seed * TWO_PI) * (0.042 * uHigh);
                    float r = foldR + microRipple;

                    // Twist the azimuth smoothly along latitude for intersecting sweeping veils
                    float twist = (0.78 + 0.55 * uMid + 0.25 * uBass) * sin(v * 2.0 - uFlowTime * 0.42);
                    float theta = u + twist;
                    float phi = v + 0.22 * sin(3.0 * u - uFlowTime * 0.5) * (0.4 + uMid * 0.8);

                    float sinPhi = sin(phi);
                    pos = vec3(
                        r * sinPhi * cos(theta),
                        r * cos(phi),
                        r * sinPhi * sin(theta)
                    );

                    // Subtle swirl displacement proportional to bass + mid
                    float swirl = (0.14 * uBass + 0.10 * uMid) * sin(pos.y * 4.0 + uFlowTime * 1.1);
                    float cs = cos(swirl);
                    float sn = sin(swirl);
                    pos.xz = mat2(cs, -sn, sn, cs) * pos.xz;

                    ridgeDensity = abs(petalWave);
                } else {
                    // Delicate outer mist particles orbiting softly with crisp high-frequency shimmer
                    float phi = acos(clamp(1.0 - 2.0 * aParam.y, -1.0, 1.0));
                    float theta = u + uFlowTime * (0.18 + seed * 0.22);
                    float radial = 0.72 + seed * 0.26 + uBass * 0.14 + sin(uFlowTime * 4.5 + seed * 24.0) * (0.045 * uHigh);
                    float sinPhi = sin(phi);
                    pos = vec3(
                        radial * sinPhi * cos(theta),
                        radial * cos(phi),
                        radial * sinPhi * sin(theta)
                    );
                    ridgeDensity = seed * 0.6;
                }

                // 3D Rotation driven purely by audio-accumulated angles
                float cy = cos(uRotY);
                float sy = sin(uRotY);
                vec3 p1 = vec3(pos.x * cy + pos.z * sy, pos.y, -pos.x * sy + pos.z * cy);

                float cx = cos(uRotX);
                float sx = sin(uRotX);
                vec3 p2 = vec3(p1.x, p1.y * cx - p1.z * sx, p1.y * sx + p1.z * cx);

                // Perspective projection strictly contained inside hero bounds
                float camZ = 2.65;
                float persp = 1.92 / (camZ - p2.z);
                vec2 ndc = p2.xy * persp;
                if (uAspect > 1.0) {
                    ndc.x /= uAspect;
                } else {
                    ndc.y *= uAspect;
                }

                // Soft radial containment clamp so particles never spill onto title/controls
                float radialDist = length(ndc);
                if (radialDist > 0.92) {
                    ndc *= (0.92 / radialDist);
                }

                gl_Position = vec4(ndc, 0.0, 1.0);

                // Depth shading & delicate fine point sizing (zero glow/neon)
                float depthNorm = clamp((p2.z + 1.0) * 0.5, 0.0, 1.0);
                float sizeBase = (layer < 0.5)
                    ? mix(1.05, 1.95, depthNorm)
                    : mix(0.75, 1.35, depthNorm);
                gl_PointSize = clamp(sizeBase * uPointScale * (1.0 + 0.16 * uHigh * seed), 1.2, 6.0);

                // Theme-matched tonal blend across depth & fold ridges
                float colorMix = clamp(depthNorm * 0.68 + ridgeDensity * 0.32, 0.0, 1.0);
                vColor = mix(uColor2, uColor1, colorMix);

                float baseAlpha = (layer < 0.5)
                    ? mix(0.16, 0.62, depthNorm) * (0.72 + 0.28 * ridgeDensity)
                    : mix(0.06, 0.28, depthNorm) * (0.6 + 0.55 * uHigh);
                vAlpha = baseAlpha * uAlphaScale * (0.86 + 0.14 * uEnergy);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;

            varying vec3 vColor;
            varying float vAlpha;

            void main() {
                vec2 d = gl_PointCoord - vec2(0.5);
                float r2 = dot(d, d);
                if (r2 > 0.25) discard;
                // Crisp circular micro-dot without artificial glow halo
                float edge = smoothstep(0.25, 0.05, r2);
                float a = clamp(vAlpha * edge, 0.0, 1.0);
                // Pre-multiplied alpha for artifact-free TextureView compositing
                gl_FragColor = vec4(vColor * a, a);
            }
        """
    }
}
