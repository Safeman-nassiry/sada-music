package com.sadamusic.player.ui.components

import com.sadamusic.player.audio.AudioBands
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Pure Kotlin, zero-allocation hierarchical 8-bone skeletal rig driven strictly by live AudioBands.
 *
 * Organic animation mapping:
 * - Natural calm breathing (slow ~0.22 Hz ribcage & shoulder rise, gentle even during silence)
 * - Rhythmic head nodding / bobbing (downward-accented pitch + micro-tilt on Bass & beat)
 * - Synchronized right-foot tapping (ankle pivot lifted cleanly on rhythm & Bass hits)
 * - Subtle relaxed upper-body groove & hand sway on armrests (Mid & RMS energy)
 * - Complete halt of all musical movement during silence (only gentle calm breathing remains)
 */
class HumanCharacterRig {

    // Packed 8 column-major 4x4 bone matrices (8 * 16 = 128 floats) ready for glUniformMatrix4fv
    val boneMatrices = FloatArray(HumanBones.COUNT * 16)

    // Preallocated scratch matrices (zero per-frame heap allocations!)
    private val tmpA = FloatArray(16)
    private val tmpB = FloatArray(16)
    private val tmpC = FloatArray(16)

    // Exposed telemetry for unit testing & GPU breathing/shimmer uniforms
    var breathAmount: Float = 0f
        private set
    var headNodDeg: Float = 0f
        private set
    var footTapDeg: Float = 0f
        private set
    var bodySwayDeg: Float = 0f
        private set
    var handGrooveDeg: Float = 0f
        private set
    var headphoneShimmer: Float = 0f
        private set

    // Internal continuous phases & smoothed envelopes
    private var breathPhase = 0f
    private var groovePhase = 0f
    private var prevBass = 0f
    private var bassImpulse = 0f

    private var smoothEnergy = 0f
    private var smoothBass = 0f
    private var smoothMid = 0f
    private var smoothHigh = 0f

    init {
        buildBoneMatrices()
    }

    /**
     * Advances the skeletal character by [dtSec] using real-time [bands].
     * When [allowIdleBreathing] is true, gentle slow breathing stays alive during silence while
     * all musical motion (head nod, foot tap, body sway, hand groove) decays cleanly to 0.
     */
    fun step(bands: AudioBands, dtSec: Float, allowIdleBreathing: Boolean = true): Boolean {
        val dt = dtSec.coerceIn(0f, 0.06f)

        // 1. Calm organic breathing (~13 breaths/min = 0.22 Hz), slightly deeper during music
        if (allowIdleBreathing || !bands.isSilent) {
            breathPhase += dt * (1.38f + smoothEnergy * 0.45f)
            if (breathPhase > (2.0 * PI).toFloat()) {
                breathPhase -= (2.0 * PI).toFloat()
            }
            breathAmount = (0.5f + 0.5f * sin(breathPhase - (PI / 2.0).toFloat())) * (0.45f + smoothEnergy * 0.55f)
        } else {
            breathAmount *= 0.85f
            if (breathAmount < 0.002f) breathAmount = 0f
        }

        // 2. Real-time audio-driven musical kinetics
        if (bands.isSilent) {
            val settle = 0.78f
            smoothEnergy *= settle
            smoothBass *= settle
            smoothMid *= settle
            smoothHigh *= settle
            bassImpulse *= 0.72f
            prevBass = 0f

            // Snap tiny residuals to exact zero so silence truly stops musical motion
            if (smoothEnergy < 0.003f) smoothEnergy = 0f
            if (smoothBass < 0.003f) smoothBass = 0f
            if (smoothMid < 0.003f) smoothMid = 0f
            if (smoothHigh < 0.003f) smoothHigh = 0f
            if (bassImpulse < 0.003f) bassImpulse = 0f
        } else {
            smoothEnergy += (bands.rms - smoothEnergy) * 0.30f
            smoothBass += (bands.bass - smoothBass) * 0.36f
            smoothMid += (bands.mid - smoothMid) * 0.26f
            smoothHigh += (bands.high - smoothHigh) * 0.44f

            // Detect real Bass kick onsets for crisp organic head-nod & foot-tap accents
            val bassRise = (bands.bass - prevBass).coerceAtLeast(0f)
            prevBass = bands.bass
            bassImpulse = max(bassImpulse * 0.76f, (bassRise * 2.4f + bands.bass * 0.38f).coerceIn(0f, 1.0f))

            // Advance continuous groove oscillator strictly proportional to real audio energy
            val tempoDrive = (0.75f + smoothEnergy * 1.65f + smoothBass * 0.95f + bands.flux * 1.15f)
            groovePhase += dt * tempoDrive * 3.8f
            if (groovePhase > (4.0 * PI).toFloat()) {
                groovePhase -= (4.0 * PI).toFloat()
            }
        }

        // 3. Map smoothed audio states into natural anatomical joint angles (degrees)
        val grooveSin = sin(groovePhase)
        val grooveHalfSin = sin(groovePhase * 0.5f)
        val doubleTap = max(0f, sin(groovePhase))

        // Head nodding: downward-accented bob driven by Bass + beat + energy
        val nodDrive = (smoothBass * 10.5f + bassImpulse * 8.5f + smoothEnergy * 4.5f)
        headNodDeg = nodDrive * (0.45f + 0.55f * max(0f, sin(groovePhase + 0.3f)))
        val headTiltRollDeg = grooveHalfSin * (smoothMid * 6.5f + smoothEnergy * 2.5f)
        val headYawDeg = sin(groovePhase * 0.25f) * (smoothMid * 5.0f)

        // Foot tapping: natural upward ankle lift synced to beat & Bass (always >= 0 so sole never penetrates floor!)
        val tapAmp = (smoothBass * 15.0f + bassImpulse * 9.0f + smoothEnergy * 6.0f).coerceIn(0f, 24f)
        footTapDeg = tapAmp * (doubleTap * doubleTap)

        // Upper-body relaxed sway & slight Bass lean
        bodySwayDeg = grooveHalfSin * (smoothMid * 4.8f + smoothEnergy * 2.2f)
        val chestLeanPitchDeg = smoothBass * 3.4f + breathAmount * 1.2f

        // Relaxed hands resting on armrests: subtle finger/wrist groove on Mid + High
        handGrooveDeg = (smoothMid * 4.2f + smoothHigh * 4.5f) * grooveSin
        headphoneShimmer = smoothHigh

        buildBoneMatrices(
            chestPitchDeg = chestLeanPitchDeg,
            chestRollDeg = bodySwayDeg,
            headPitchDeg = headNodDeg,
            headRollDeg = headTiltRollDeg,
            headYawDeg = headYawDeg,
            leftArmPitchDeg = handGrooveDeg,
            rightArmPitchDeg = -handGrooveDeg * 0.85f + bassImpulse * 2.4f,
            legBounceY = smoothBass * 0.008f * doubleTap,
            footPitchDeg = -footTapDeg // negative X rotation lifts forefoot upward around heel!
        )
        return true
    }

    private fun buildBoneMatrices(
        chestPitchDeg: Float = 0f,
        chestRollDeg: Float = 0f,
        headPitchDeg: Float = 0f,
        headRollDeg: Float = 0f,
        headYawDeg: Float = 0f,
        leftArmPitchDeg: Float = 0f,
        rightArmPitchDeg: Float = 0f,
        legBounceY: Float = 0f,
        footPitchDeg: Float = 0f
    ) {
        // Bone 0: CHAIR (Identity — solid grounded reference frame)
        setIdentity(boneMatrices, HumanBones.CHAIR * 16)

        // Bone 1: PELVIS (subtle seated anchor + tiny groove roll)
        buildPivotTransform(
            out = boneMatrices, outOffset = HumanBones.PELVIS * 16,
            px = HumanBones.PELVIS_PIVOT[0], py = HumanBones.PELVIS_PIVOT[1], pz = HumanBones.PELVIS_PIVOT[2],
            rxDeg = 0f, ryDeg = 0f, rzDeg = chestRollDeg * 0.25f,
            tx = 0f, ty = 0f, tz = 0f
        )

        // Bone 2: CHEST (child of Pelvis: breathing rise + upper body sway + Bass lean)
        buildPivotTransform(
            out = tmpA, outOffset = 0,
            px = HumanBones.CHEST_PIVOT[0], py = HumanBones.CHEST_PIVOT[1], pz = HumanBones.CHEST_PIVOT[2],
            rxDeg = chestPitchDeg, ryDeg = 0f, rzDeg = chestRollDeg,
            tx = 0f, ty = breathAmount * 0.011f, tz = breathAmount * 0.005f
        )
        multiplyMat4(
            out = boneMatrices, outOffset = HumanBones.CHEST * 16,
            a = boneMatrices, aOffset = HumanBones.PELVIS * 16,
            b = tmpA, bOffset = 0
        )

        // Bone 3: HEAD & HEADPHONES (child of Chest: organic Bass nodding + micro tilt)
        buildPivotTransform(
            out = tmpA, outOffset = 0,
            px = HumanBones.HEAD_PIVOT[0], py = HumanBones.HEAD_PIVOT[1], pz = HumanBones.HEAD_PIVOT[2],
            rxDeg = headPitchDeg, ryDeg = headYawDeg, rzDeg = headRollDeg,
            tx = 0f, ty = 0f, tz = 0f
        )
        multiplyMat4(
            out = boneMatrices, outOffset = HumanBones.HEAD * 16,
            a = boneMatrices, aOffset = HumanBones.CHEST * 16,
            b = tmpA, bOffset = 0
        )

        // Bone 4: LEFT ARM & HAND (child of Chest: gentle armrest groove)
        buildPivotTransform(
            out = tmpA, outOffset = 0,
            px = HumanBones.LEFT_SHOULDER_PIVOT[0], py = HumanBones.LEFT_SHOULDER_PIVOT[1], pz = HumanBones.LEFT_SHOULDER_PIVOT[2],
            rxDeg = leftArmPitchDeg, ryDeg = 0f, rzDeg = -breathAmount * 1.1f,
            tx = 0f, ty = 0f, tz = 0f
        )
        multiplyMat4(
            out = boneMatrices, outOffset = HumanBones.LEFT_ARM * 16,
            a = boneMatrices, aOffset = HumanBones.CHEST * 16,
            b = tmpA, bOffset = 0
        )

        // Bone 5: RIGHT ARM & HAND (child of Chest: complementary armrest groove)
        buildPivotTransform(
            out = tmpA, outOffset = 0,
            px = HumanBones.RIGHT_SHOULDER_PIVOT[0], py = HumanBones.RIGHT_SHOULDER_PIVOT[1], pz = HumanBones.RIGHT_SHOULDER_PIVOT[2],
            rxDeg = rightArmPitchDeg, ryDeg = 0f, rzDeg = breathAmount * 1.1f,
            tx = 0f, ty = 0f, tz = 0f
        )
        multiplyMat4(
            out = boneMatrices, outOffset = HumanBones.RIGHT_ARM * 16,
            a = boneMatrices, aOffset = HumanBones.CHEST * 16,
            b = tmpA, bOffset = 0
        )

        // Bone 6: LEGS (child of Pelvis: subtle seated knee bounce)
        buildPivotTransform(
            out = tmpA, outOffset = 0,
            px = HumanBones.LEGS_PIVOT[0], py = HumanBones.LEGS_PIVOT[1], pz = HumanBones.LEGS_PIVOT[2],
            rxDeg = -legBounceY * 95f, ryDeg = 0f, rzDeg = 0f,
            tx = 0f, ty = 0f, tz = 0f
        )
        multiplyMat4(
            out = boneMatrices, outOffset = HumanBones.LEGS * 16,
            a = boneMatrices, aOffset = HumanBones.PELVIS * 16,
            b = tmpA, bOffset = 0
        )

        // Bone 7: TAPPING FOOT (pivots cleanly at right heel/ankle on floor!)
        buildPivotTransform(
            out = boneMatrices, outOffset = HumanBones.TAPPING_FOOT * 16,
            px = HumanBones.FOOT_PIVOT[0], py = HumanBones.FOOT_PIVOT[1], pz = HumanBones.FOOT_PIVOT[2],
            rxDeg = footPitchDeg, ryDeg = 0f, rzDeg = 0f,
            tx = 0f, ty = 0f, tz = 0f
        )
    }

    /**
     * Computes T(p + t) * Rz * Ry * Rx * T(-p) in column-major OpenGL layout without allocations.
     */
    private fun buildPivotTransform(
        out: FloatArray,
        outOffset: Int,
        px: Float, py: Float, pz: Float,
        rxDeg: Float, ryDeg: Float, rzDeg: Float,
        tx: Float, ty: Float, tz: Float
    ) {
        val rx = (rxDeg * PI / 180.0).toFloat()
        val ry = (ryDeg * PI / 180.0).toFloat()
        val rz = (rzDeg * PI / 180.0).toFloat()

        val cx = cos(rx); val sx = sin(rx)
        val cy = cos(ry); val sy = sin(ry)
        val cz = cos(rz); val sz = sin(rz)

        // Combined rotation R = Rz * Ry * Rx
        val r00 = cz * cy
        val r01 = cz * sy * sx - sz * cx
        val r02 = cz * sy * cx + sz * sx

        val r10 = sz * cy
        val r11 = sz * sy * sx + cz * cx
        val r12 = sz * sy * cx - cz * sx

        val r20 = -sy
        val r21 = cy * sx
        val r22 = cy * cx

        // Translation = (p + t) - R * p
        val m03 = (px + tx) - (r00 * px + r01 * py + r02 * pz)
        val m13 = (py + ty) - (r10 * px + r11 * py + r12 * pz)
        val m23 = (pz + tz) - (r20 * px + r21 * py + r22 * pz)

        // Column 0
        out[outOffset + 0] = r00
        out[outOffset + 1] = r10
        out[outOffset + 2] = r20
        out[outOffset + 3] = 0f
        // Column 1
        out[outOffset + 4] = r01
        out[outOffset + 5] = r11
        out[outOffset + 6] = r21
        out[outOffset + 7] = 0f
        // Column 2
        out[outOffset + 8] = r02
        out[outOffset + 9] = r12
        out[outOffset + 10] = r22
        out[outOffset + 11] = 0f
        // Column 3
        out[outOffset + 12] = m03
        out[outOffset + 13] = m13
        out[outOffset + 14] = m23
        out[outOffset + 15] = 1f
    }

    private fun setIdentity(m: FloatArray, offset: Int) {
        for (i in 0 until 16) m[offset + i] = 0f
        m[offset + 0] = 1f
        m[offset + 5] = 1f
        m[offset + 10] = 1f
        m[offset + 15] = 1f
    }

    private fun multiplyMat4(
        out: FloatArray, outOffset: Int,
        a: FloatArray, aOffset: Int,
        b: FloatArray, bOffset: Int
    ) {
        for (col in 0 until 4) {
            val b0 = b[bOffset + col * 4 + 0]
            val b1 = b[bOffset + col * 4 + 1]
            val b2 = b[bOffset + col * 4 + 2]
            val b3 = b[bOffset + col * 4 + 3]
            for (row in 0 until 4) {
                tmpC[col * 4 + row] =
                    a[aOffset + 0 + row] * b0 +
                    a[aOffset + 4 + row] * b1 +
                    a[aOffset + 8 + row] * b2 +
                    a[aOffset + 12 + row] * b3
            }
        }
        System.arraycopy(tmpC, 0, out, outOffset, 16)
    }
}
