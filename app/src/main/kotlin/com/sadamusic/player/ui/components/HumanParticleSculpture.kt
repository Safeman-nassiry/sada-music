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
import com.sadamusic.player.audio.AudioSpectrumAnalyzer
import com.sadamusic.player.ui.theme.StudioThemeSpec
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sin

private data class HumanThemeColors(
    val bodyR: Float, val bodyG: Float, val bodyB: Float,
    val chairR: Float, val chairG: Float, val chairB: Float,
    val hpR: Float, val hpG: Float, val hpB: Float,
    val alphaScale: Float
)

private fun deriveHumanThemeColors(theme: StudioThemeSpec): HumanThemeColors {
    val orb0 = theme.orbs.getOrNull(0)?.color
    val orb2 = theme.orbs.getOrNull(2)?.color

    return if (theme.isDark) {
        val body = if (orb2 != null) lerp(orb2, Color.White, 0.56f)
            else if (orb0 != null) lerp(orb0, Color.White, 0.62f)
            else Color(0xFFE6E9F2)
        val chair = if (orb0 != null) lerp(orb0, Color.White, 0.28f)
            else Color(0xFF9AA3B5)
        val hp = if (orb2 != null) lerp(orb2, Color.White, 0.78f)
            else Color.White
        HumanThemeColors(
            bodyR = body.red, bodyG = body.green, bodyB = body.blue,
            chairR = chair.red, chairG = chair.green, chairB = chair.blue,
            hpR = hp.red, hpG = hp.green, hpB = hp.blue,
            alphaScale = 0.92f
        )
    } else {
        // Light themes (Daylight Mist / Pure White / Warm Paper / Album Light):
        // Refined dark charcoal & tinted studio stipple particles
        val body = if (orb0 != null) lerp(theme.text, orb0, 0.24f) else theme.text
        val chair = if (orb0 != null) lerp(theme.textMuted, orb0, 0.35f) else theme.textMuted
        val hp = theme.text
        HumanThemeColors(
            bodyR = body.red, bodyG = body.green, bodyB = body.blue,
            chairR = chair.red, chairG = chair.green, chairB = chair.blue,
            hpR = hp.red, hpG = hp.green, hpB = hp.blue,
            alphaScale = 0.84f
        )
    }
}

/**
 * Transparent GPU-accelerated 3D Audio-Reactive Human Listener Particle Simulation.
 * - Seated person wearing large over-ear studio headphones in a mid-century lounge chair.
 * - Entirely composed of ~7,400 fine 3D points skinned via 8 hierarchical bones on the GPU.
 * - Zero box, zero frame, zero glow/neon; composites cleanly over Sada's LivingBackdrop.
 * - Locked 30 FPS; pauses automatically when hidden, backgrounded, or settled.
 */
@Composable
fun HumanParticleSculpture(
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

    val renderer = remember { HumanParticleGlThread(analyzer) }

    LaunchedEffect(theme) {
        renderer.setThemeColors(deriveHumanThemeColors(theme))
    }

    LaunchedEffect(isVisible, isResumed, isPlaying) {
        renderer.setActive(isVisible && isResumed, isPlaying)
    }

    DisposableEffect(Unit) {
        onDispose { renderer.shutdown() }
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

private class HumanParticleGlThread(
    private val analyzer: AudioSpectrumAnalyzer
) {
    private val lock = Any()
    private val rig = HumanCharacterRig()

    @Volatile private var running = false
    @Volatile private var active = true
    @Volatile private var playingHint = false
    @Volatile private var needsRedraw = true
    @Volatile private var themeColors = HumanThemeColors(0.88f, 0.93f, 1f, 0.50f, 0.72f, 1f, 1f, 1f, 1f, 0.92f)

    private var surfaceTexture: SurfaceTexture? = null
    private var viewportW = 1
    private var viewportH = 1
    private var workerThread: Thread? = null

    fun setThemeColors(colors: HumanThemeColors) {
        themeColors = colors
        synchronized(lock) {
            needsRedraw = true
            (lock as java.lang.Object).notifyAll()
        }
    }

    fun setActive(isActive: Boolean, isPlaying: Boolean) {
        synchronized(lock) {
            active = isActive
            playingHint = isPlaying
            if (isActive) needsRedraw = true
            (lock as java.lang.Object).notifyAll()
        }
    }

    fun onSurfaceAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        synchronized(lock) {
            surfaceTexture = surface
            viewportW = width.coerceAtLeast(1)
            viewportH = height.coerceAtLeast(1)
            needsRedraw = true
            if (!running) {
                running = true
                workerThread = Thread(::renderLoop, "SadaHumanGL").apply {
                    priority = Thread.NORM_PRIORITY
                    start()
                }
            }
            (lock as java.lang.Object).notifyAll()
        }
    }

    fun onSurfaceSizeChanged(width: Int, height: Int) {
        synchronized(lock) {
            viewportW = width.coerceAtLeast(1)
            viewportH = height.coerceAtLeast(1)
            needsRedraw = true
            (lock as java.lang.Object).notifyAll()
        }
    }

    fun onSurfaceDestroyed() {
        synchronized(lock) {
            running = false
            surfaceTexture = null
            (lock as java.lang.Object).notifyAll()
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

            val cloud = HumanPointCloudGenerator.generate()
            val vboBuffer = ByteBuffer.allocateDirect(cloud.vertices.size * 4)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer()
                .put(cloud.vertices)
            vboBuffer.position(0)

            val vbo = IntArray(1)
            GLES20.glGenBuffers(1, vbo, 0)
            vboId = vbo[0]
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
            GLES20.glBufferData(
                GLES20.GL_ARRAY_BUFFER,
                cloud.vertices.size * 4,
                vboBuffer,
                GLES20.GL_STATIC_DRAW
            )

            // Attribute & uniform locations
            val aPosLoc = GLES20.glGetAttribLocation(program, "aPos")
            val aSkinLoc = GLES20.glGetAttribLocation(program, "aSkin")
            val aMetaLoc = GLES20.glGetAttribLocation(program, "aMeta")

            val uBonesLoc = GLES20.glGetUniformLocation(program, "uBones")
            val uCamYawLoc = GLES20.glGetUniformLocation(program, "uCamYaw")
            val uCamPitchLoc = GLES20.glGetUniformLocation(program, "uCamPitch")
            val uAspectLoc = GLES20.glGetUniformLocation(program, "uAspect")
            val uPointScaleLoc = GLES20.glGetUniformLocation(program, "uPointScale")
            val uBreathLoc = GLES20.glGetUniformLocation(program, "uBreath")
            val uHighLoc = GLES20.glGetUniformLocation(program, "uHigh")
            val uTimeLoc = GLES20.glGetUniformLocation(program, "uTime")
            val uBodyColorLoc = GLES20.glGetUniformLocation(program, "uBodyColor")
            val uChairColorLoc = GLES20.glGetUniformLocation(program, "uChairColor")
            val uHpColorLoc = GLES20.glGetUniformLocation(program, "uHpColor")
            val uAlphaScaleLoc = GLES20.glGetUniformLocation(program, "uAlphaScale")

            GLES20.glDisable(GLES20.GL_DEPTH_TEST)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFuncSeparate(
                GLES20.GL_ONE,
                GLES20.GL_ONE_MINUS_SRC_ALPHA,
                GLES20.GL_ONE,
                GLES20.GL_ONE_MINUS_SRC_ALPHA
            )

            val strideBytes = HumanPointCloudGenerator.FLOATS_PER_VERTEX * 4
            val frameIntervalMs = 33L // Strictly 30 FPS
            var lastTickNs = System.nanoTime()
            var parallaxPhase = 0f

            while (running) {
                val frameStartMs = System.currentTimeMillis()
                val shouldRun: Boolean
                val isPlayingNow: Boolean
                val forceDraw: Boolean
                val w: Int
                val h: Int

                synchronized(lock) {
                    while (running && !active) {
                        runCatching { (lock as java.lang.Object).wait() }
                    }
                    if (!running) break
                    shouldRun = active
                    isPlayingNow = playingHint
                    forceDraw = needsRedraw
                    needsRedraw = false
                    w = viewportW
                    h = viewportH
                }
                if (!shouldRun) continue

                val nowNs = System.nanoTime()
                val dtSec = ((nowNs - lastTickNs) / 1_000_000_000f).coerceIn(0.008f, 0.05f)
                lastTickNs = nowNs

                val bands = analyzer.sampleAndUpdate(frameStartMs)
                // Gentle natural breathing remains alive when playing/active; slows gracefully when paused
                rig.step(bands, dtSec, allowIdleBreathing = isPlayingNow || !bands.isSilent)

                if (!bands.isSilent) {
                    parallaxPhase += dtSec * (0.28f + bands.rms * 0.45f)
                }

                val shouldDraw = isPlayingNow || !bands.isSilent || rig.breathAmount > 0.003f || forceDraw
                if (shouldDraw) {
                    GLES20.glViewport(0, 0, w, h)
                    GLES20.glClearColor(0f, 0f, 0f, 0f)
                    GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

                    GLES20.glUseProgram(program)
                    GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)

                    GLES20.glEnableVertexAttribArray(aPosLoc)
                    GLES20.glVertexAttribPointer(aPosLoc, 3, GLES20.GL_FLOAT, false, strideBytes, 0)

                    GLES20.glEnableVertexAttribArray(aSkinLoc)
                    GLES20.glVertexAttribPointer(aSkinLoc, 3, GLES20.GL_FLOAT, false, strideBytes, 3 * 4)

                    GLES20.glEnableVertexAttribArray(aMetaLoc)
                    GLES20.glVertexAttribPointer(aMetaLoc, 2, GLES20.GL_FLOAT, false, strideBytes, 6 * 4)

                    val aspect = w.toFloat() / h.toFloat().coerceAtLeast(1f)
                    val minDim = minOf(w, h).toFloat().coerceAtLeast(200f)
                    val pointScale = (minDim / 270f).coerceIn(1.05f, 3.1f)
                    val c = themeColors

                    // Classic 3/4 studio profile angle (-36 deg) with whisper-subtle parallax during playback
                    val camYawRad = (-0.63f + sin(parallaxPhase) * 0.055f)
                    val camPitchRad = 0.16f

                    GLES20.glUniformMatrix4fv(uBonesLoc, HumanBones.COUNT, false, rig.boneMatrices, 0)
                    GLES20.glUniform1f(uCamYawLoc, camYawRad)
                    GLES20.glUniform1f(uCamPitchLoc, camPitchRad)
                    GLES20.glUniform1f(uAspectLoc, aspect)
                    GLES20.glUniform1f(uPointScaleLoc, pointScale)
                    GLES20.glUniform1f(uBreathLoc, rig.breathAmount)
                    GLES20.glUniform1f(uHighLoc, rig.headphoneShimmer)
                    GLES20.glUniform1f(uTimeLoc, parallaxPhase)
                    GLES20.glUniform3f(uBodyColorLoc, c.bodyR, c.bodyG, c.bodyB)
                    GLES20.glUniform3f(uChairColorLoc, c.chairR, c.chairG, c.chairB)
                    GLES20.glUniform3f(uHpColorLoc, c.hpR, c.hpG, c.hpB)
                    GLES20.glUniform1f(uAlphaScaleLoc, c.alphaScale)

                    GLES20.glDrawArrays(GLES20.GL_POINTS, 0, cloud.particleCount)
                    EGL14.eglSwapBuffers(eglDisplay, eglSurface)
                }

                val elapsed = System.currentTimeMillis() - frameStartMs
                val sleepMs = if (!isPlayingNow && bands.isSilent && rig.breathAmount <= 0.003f) {
                    120L
                } else {
                    (frameIntervalMs - elapsed).coerceAtLeast(4L)
                }
                synchronized(lock) {
                    if (running && !needsRedraw) {
                        runCatching { (lock as java.lang.Object).wait(sleepMs) }
                    }
                }
            }
        } finally {
            if (vboId != 0) GLES20.glDeleteBuffers(1, intArrayOf(vboId), 0)
            if (program != 0) GLES20.glDeleteProgram(program)
            if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(eglDisplay, eglSurface)
                if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(eglDisplay, eglContext)
                EGL14.eglTerminate(eglDisplay)
            }
        }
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

            attribute vec3 aPos;   // Rest-pose 3D point
            attribute vec3 aSkin;  // x=boneA, y=boneB, z=weightA
            attribute vec2 aMeta;  // x=role (0=chair,1=body,2=chestBreath,3=headphones), y=seed

            uniform mat4 uBones[8];
            uniform float uCamYaw;
            uniform float uCamPitch;
            uniform float uAspect;
            uniform float uPointScale;
            uniform float uBreath;
            uniform float uHigh;
            uniform float uTime;
            uniform vec3 uBodyColor;
            uniform vec3 uChairColor;
            uniform vec3 uHpColor;
            uniform float uAlphaScale;

            varying vec3 vColor;
            varying float vAlpha;

            void main() {
                float role = aMeta.x;
                float seed = aMeta.y;
                vec3 localPos = aPos;

                // Subtle organic ribcage expansion on chest points during breathing
                if (role > 1.5 && role < 2.5) {
                    vec2 chestCenter = vec2(0.0, -0.10);
                    vec2 radial = localPos.xz - chestCenter;
                    localPos.xz += radial * (uBreath * 0.055);
                }

                // Crisp subtle acoustic micro-shimmer on headphone cups during high frequencies
                if (role > 2.5) {
                    float vib = sin(uTime * 18.0 + seed * 37.0) * (0.0038 * uHigh);
                    localPos.x += sign(localPos.x) * vib;
                }

                // 2-Bone GPU Linear Blend Skinning
                int bA = int(aSkin.x + 0.5);
                int bB = int(aSkin.y + 0.5);
                float wA = clamp(aSkin.z, 0.0, 1.0);
                float wB = 1.0 - wA;

                vec4 p4 = vec4(localPos, 1.0);
                vec3 worldPos = (uBones[bA] * p4).xyz * wA + (uBones[bB] * p4).xyz * wB;

                // Center figure cleanly in hero viewport
                vec3 centered = worldPos - vec3(0.02, 0.70, 0.08);

                // 3/4 Studio Camera Transform
                float cy = cos(uCamYaw);
                float sy = sin(uCamYaw);
                vec3 p1 = vec3(
                    centered.x * cy + centered.z * sy,
                    centered.y,
                    -centered.x * sy + centered.z * cy
                );

                float cx = cos(uCamPitch);
                float sx = sin(uCamPitch);
                vec3 p2 = vec3(
                    p1.x,
                    p1.y * cx - p1.z * sx,
                    p1.y * sx + p1.z * cx
                );

                // Perspective Projection framed strictly within hero bounds (never overlaps text/controls)
                float camZ = 2.45;
                float persp = 2.25 / (camZ - p2.z);
                vec2 ndc = p2.xy * persp;
                if (uAspect > 1.0) {
                    ndc.x /= uAspect;
                } else {
                    ndc.y *= uAspect;
                }

                gl_Position = vec4(ndc, 0.0, 1.0);

                // Depth cue & minimalist semantic emphasis (zero glow, zero neon)
                float depthNorm = clamp((p2.z + 0.75) / 1.50, 0.0, 1.0);

                float sizeBase;
                float alphaBase;
                if (role < 0.5) {
                    // Chair: delicate architectural particle frame
                    vColor = uChairColor;
                    sizeBase = mix(0.95, 1.55, depthNorm);
                    alphaBase = mix(0.24, 0.54, depthNorm);
                } else if (role > 2.5) {
                    // Headphones: crisp signature accent
                    vColor = uHpColor;
                    sizeBase = mix(1.30, 2.05, depthNorm);
                    alphaBase = mix(0.56, 0.94, depthNorm);
                } else {
                    // Human body: clear organic volumetric silhouette
                    vColor = mix(uChairColor, uBodyColor, 0.45 + 0.55 * depthNorm);
                    sizeBase = mix(1.10, 1.85, depthNorm);
                    alphaBase = mix(0.36, 0.80, depthNorm);
                }

                gl_PointSize = clamp(sizeBase * uPointScale, 1.3, 5.6);
                vAlpha = alphaBase * uAlphaScale;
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
                float edge = smoothstep(0.25, 0.05, r2);
                float a = clamp(vAlpha * edge, 0.0, 1.0);
                // Pre-multiplied alpha for artifact-free compositing over LivingBackdrop
                gl_FragColor = vec4(vColor * a, a);
            }
        """
    }
}
