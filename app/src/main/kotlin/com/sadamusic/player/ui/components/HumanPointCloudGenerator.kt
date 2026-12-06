package com.sadamusic.player.ui.components

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Bone indices matching the 8-bone GPU skinning palette (uBones[8]).
 */
object HumanBones {
    const val CHAIR = 0
    const val PELVIS = 1
    const val CHEST = 2
    const val HEAD = 3
    const val LEFT_ARM = 4
    const val RIGHT_ARM = 5
    const val LEGS = 6
    const val TAPPING_FOOT = 7
    const val COUNT = 8

    // Rest-pose joint pivots in character-local space (Y=0 floor, +Z forward, +X right)
    val PELVIS_PIVOT = floatArrayOf(0.00f, 0.50f, -0.05f)
    val CHEST_PIVOT = floatArrayOf(0.00f, 0.64f, -0.09f)
    val HEAD_PIVOT = floatArrayOf(0.00f, 1.08f, -0.12f)
    val LEFT_SHOULDER_PIVOT = floatArrayOf(-0.22f, 0.99f, -0.11f)
    val RIGHT_SHOULDER_PIVOT = floatArrayOf(0.22f, 0.99f, -0.11f)
    val LEGS_PIVOT = floatArrayOf(0.00f, 0.50f, 0.02f)
    val FOOT_PIVOT = floatArrayOf(0.17f, 0.045f, 0.47f)
}

/**
 * Semantic particle role encoded in vertex data for tonal emphasis & subtle breathing/shimmer.
 */
object ParticleRole {
    const val CHAIR = 0f
    const val BODY = 1f
    const val CHEST_BREATH = 2f
    const val HEADPHONES = 3f
}

/**
 * Packed GPU-ready vertex payload: 8 floats (32 bytes) per particle:
 * [x, y, z, boneA, boneB, weightA, role, seed]
 */
data class HumanPointCloudData(
    val vertices: FloatArray,
    val particleCount: Int
)

/**
 * Procedural 3D point-cloud sculptor generating a seated human listener wearing large
 * over-ear studio headphones in a relaxed mid-century lounge armchair (~7,400 points).
 * Pure Kotlin, deterministic, zero external 3D asset files.
 */
object HumanPointCloudGenerator {

    const val FLOATS_PER_VERTEX = 8

    fun generate(): HumanPointCloudData {
        val out = ArrayList<Float>(7800 * FLOATS_PER_VERTEX)
        val rng = FastRng(0x5ADA2026)

        // ─── 1. Mid-Century Lounge Armchair (Bone 0: CHAIR) ──────────────────
        // 4 tapered angled legs (Y = 0.00 -> 0.40)
        sampleTaperedTube(out, -0.34f, 0.00f, 0.30f, -0.29f, 0.40f, 0.24f, 0.014f, 0.022f, 95, HumanBones.CHAIR, HumanBones.CHAIR, 1f, ParticleRole.CHAIR, rng)
        sampleTaperedTube(out, 0.34f, 0.00f, 0.30f, 0.29f, 0.40f, 0.24f, 0.014f, 0.022f, 95, HumanBones.CHAIR, HumanBones.CHAIR, 1f, ParticleRole.CHAIR, rng)
        sampleTaperedTube(out, -0.33f, 0.00f, -0.34f, -0.28f, 0.38f, -0.24f, 0.014f, 0.022f, 95, HumanBones.CHAIR, HumanBones.CHAIR, 1f, ParticleRole.CHAIR, rng)
        sampleTaperedTube(out, 0.33f, 0.00f, -0.34f, 0.28f, 0.38f, -0.24f, 0.014f, 0.022f, 95, HumanBones.CHAIR, HumanBones.CHAIR, 1f, ParticleRole.CHAIR, rng)

        // Cross stretchers beneath seat
        sampleTaperedTube(out, -0.29f, 0.37f, 0.24f, 0.29f, 0.37f, 0.24f, 0.013f, 0.013f, 70, HumanBones.CHAIR, HumanBones.CHAIR, 1f, ParticleRole.CHAIR, rng)
        sampleTaperedTube(out, -0.28f, 0.35f, -0.24f, 0.28f, 0.35f, -0.24f, 0.013f, 0.013f, 70, HumanBones.CHAIR, HumanBones.CHAIR, 1f, ParticleRole.CHAIR, rng)

        // Seat cushion (gently reclined 6 deg)
        sampleRoundedBox(
            out,
            cx = 0.0f, cy = 0.43f, cz = 0.01f,
            hx = 0.31f, hy = 0.048f, hz = 0.27f,
            tiltXDeg = -6f,
            count = 540,
            boneA = HumanBones.CHAIR, boneB = HumanBones.CHAIR, weightA = 1f,
            role = ParticleRole.CHAIR, rng = rng
        )

        // Ergonomic reclined backrest (tilted 17 deg back)
        sampleRoundedBox(
            out,
            cx = 0.0f, cy = 0.77f, cz = -0.33f,
            hx = 0.30f, hy = 0.33f, hz = 0.048f,
            tiltXDeg = -17f,
            count = 640,
            boneA = HumanBones.CHAIR, boneB = HumanBones.CHAIR, weightA = 1f,
            role = ParticleRole.CHAIR, rng = rng
        )

        // Left & Right sculpted armrests + front supports
        sampleRoundedBox(out, -0.33f, 0.65f, -0.02f, 0.042f, 0.032f, 0.28f, -3f, 185, HumanBones.CHAIR, HumanBones.CHAIR, 1f, ParticleRole.CHAIR, rng)
        sampleRoundedBox(out, 0.33f, 0.65f, -0.02f, 0.042f, 0.032f, 0.28f, -3f, 185, HumanBones.CHAIR, HumanBones.CHAIR, 1f, ParticleRole.CHAIR, rng)
        sampleTaperedTube(out, -0.32f, 0.41f, 0.21f, -0.33f, 0.63f, 0.20f, 0.016f, 0.018f, 65, HumanBones.CHAIR, HumanBones.CHAIR, 1f, ParticleRole.CHAIR, rng)
        sampleTaperedTube(out, 0.32f, 0.41f, 0.21f, 0.33f, 0.63f, 0.20f, 0.016f, 0.018f, 65, HumanBones.CHAIR, HumanBones.CHAIR, 1f, ParticleRole.CHAIR, rng)

        // ─── 2. Seated Pelvis & Hips (Bone 1: PELVIS) ────────────────────────
        sampleSuperEllipsoid(
            out,
            cx = 0.0f, cy = 0.54f, cz = -0.05f,
            rx = 0.19f, ry = 0.11f, rz = 0.14f,
            p = 0.72f,
            count = 460,
            boneA = HumanBones.PELVIS, boneB = HumanBones.CHEST, weightA = 0.85f,
            role = ParticleRole.BODY, rng = rng
        )

        // ─── 3. Relaxed Reclined Torso, Ribcage & Shoulders (Bone 2: CHEST) ──
        // Waist / mid-back blending Pelvis -> Chest
        sampleSculptedTorso(out, count = 1150, rng = rng)
        // Left & right deltoid shoulder caps
        sampleSuperEllipsoid(out, -0.21f, 0.99f, -0.11f, 0.072f, 0.068f, 0.072f, 0.9f, 145, HumanBones.CHEST, HumanBones.LEFT_ARM, 0.65f, ParticleRole.BODY, rng)
        sampleSuperEllipsoid(out, 0.21f, 0.99f, -0.11f, 0.072f, 0.068f, 0.072f, 0.9f, 145, HumanBones.CHEST, HumanBones.RIGHT_ARM, 0.65f, ParticleRole.BODY, rng)

        // ─── 4. Neck, Sculpted Head & Over-Ear Headphones (Bone 3: HEAD) ─────
        // Neck leaning slightly forward naturally
        sampleTaperedTube(out, 0.0f, 1.03f, -0.13f, 0.0f, 1.15f, -0.09f, 0.055f, 0.048f, 160, HumanBones.HEAD, HumanBones.CHEST, 0.78f, ParticleRole.BODY, rng)
        // Cranium + sculpted face/jaw/nose silhouette
        sampleSculptedHead(out, count = 780, rng = rng)
        // Iconic Large Over-Ear Studio Headphones (high-density signature detail!)
        sampleOverEarHeadphones(out, rng = rng)

        // ─── 5. Relaxed Arms & Hands Resting on Armrests (Bones 4 & 5) ───────
        // Left arm (Bone 4)
        sampleTaperedTube(out, -0.22f, 0.98f, -0.11f, -0.31f, 0.72f, -0.07f, 0.052f, 0.042f, 220, HumanBones.LEFT_ARM, HumanBones.CHEST, 0.85f, ParticleRole.BODY, rng)
        sampleTaperedTube(out, -0.31f, 0.72f, -0.07f, -0.32f, 0.70f, 0.19f, 0.041f, 0.032f, 210, HumanBones.LEFT_ARM, HumanBones.LEFT_ARM, 1.0f, ParticleRole.BODY, rng)
        sampleSuperEllipsoid(out, -0.32f, 0.69f, 0.25f, 0.036f, 0.024f, 0.056f, 0.8f, 110, HumanBones.LEFT_ARM, HumanBones.LEFT_ARM, 1.0f, ParticleRole.BODY, rng)

        // Right arm (Bone 5)
        sampleTaperedTube(out, 0.22f, 0.98f, -0.11f, 0.31f, 0.72f, -0.07f, 0.052f, 0.042f, 220, HumanBones.RIGHT_ARM, HumanBones.CHEST, 0.85f, ParticleRole.BODY, rng)
        sampleTaperedTube(out, 0.31f, 0.72f, -0.07f, 0.32f, 0.70f, 0.19f, 0.041f, 0.032f, 210, HumanBones.RIGHT_ARM, HumanBones.RIGHT_ARM, 1.0f, ParticleRole.BODY, rng)
        sampleSuperEllipsoid(out, 0.32f, 0.69f, 0.25f, 0.036f, 0.024f, 0.056f, 0.8f, 110, HumanBones.RIGHT_ARM, HumanBones.RIGHT_ARM, 1.0f, ParticleRole.BODY, rng)

        // ─── 6. Seated Legs & Planted Left Foot (Bone 6: LEGS) ───────────────
        // Left thigh & calf
        sampleTaperedTube(out, -0.11f, 0.52f, 0.00f, -0.14f, 0.50f, 0.40f, 0.078f, 0.056f, 270, HumanBones.LEGS, HumanBones.PELVIS, 0.82f, ParticleRole.BODY, rng)
        sampleTaperedTube(out, -0.14f, 0.50f, 0.40f, -0.15f, 0.08f, 0.43f, 0.054f, 0.036f, 250, HumanBones.LEGS, HumanBones.LEGS, 1.0f, ParticleRole.BODY, rng)
        // Planted left foot
        sampleSculptedFoot(out, -0.15f, 0.042f, 0.50f, yawDeg = -6f, count = 190, bone = HumanBones.LEGS, rng = rng)

        // Right thigh & calf (angled slightly forward for rhythmic tapping!)
        sampleTaperedTube(out, 0.11f, 0.52f, 0.00f, 0.15f, 0.51f, 0.41f, 0.078f, 0.056f, 270, HumanBones.LEGS, HumanBones.PELVIS, 0.82f, ParticleRole.BODY, rng)
        sampleTaperedTube(out, 0.15f, 0.51f, 0.41f, 0.17f, 0.08f, 0.47f, 0.054f, 0.036f, 250, HumanBones.LEGS, HumanBones.LEGS, 1.0f, ParticleRole.BODY, rng)

        // ─── 7. Rhythmic Tapping Right Foot (Bone 7: TAPPING_FOOT) ───────────
        sampleSculptedFoot(out, 0.18f, 0.042f, 0.55f, yawDeg = 8f, count = 260, bone = HumanBones.TAPPING_FOOT, rng = rng)

        val arr = FloatArray(out.size) { out[it] }
        return HumanPointCloudData(
            vertices = arr,
            particleCount = arr.size / FLOATS_PER_VERTEX
        )
    }

    private fun sampleSculptedTorso(out: MutableList<Float>, count: Int, rng: FastRng) {
        val golden = PI * (3.0 - sqrt(5.0))
        for (i in 0 until count) {
            val t = (i + 0.5f) / count.toFloat() // 0 = waist, 1 = shoulders/collar
            val theta = (i * golden).toFloat()

            // Natural reclined spine centerline leaning gently back into the lounge chair
            val y = 0.61f + t * 0.44f
            val centerZ = -0.07f - t * 0.11f + sin(t * PI.toFloat()) * 0.025f

            // Anatomical width & depth taper (slim waist -> broad chest -> tapered collar)
            val rx = when {
                t < 0.78f -> 0.155f + (t / 0.78f) * 0.065f
                else -> 0.22f - ((t - 0.78f) / 0.22f) * 0.12f
            }
            val rz = 0.115f + sin(t * PI.toFloat()) * 0.022f

            val cosT = cos(theta)
            val sinT = sin(theta)
            val x = rx * cosT
            val z = centerZ + rz * sinT

            // Smooth skinning blend near waist (Pelvis <-> Chest)
            val chestWeight = ((t + 0.12f) / 0.35f).coerceIn(0.25f, 1.0f)
            val role = if (t in 0.28f..0.85f && sinT > -0.25f) ParticleRole.CHEST_BREATH else ParticleRole.BODY
            appendVertex(out, x, y, z, HumanBones.CHEST, HumanBones.PELVIS, chestWeight, role, rng.nextFloat())
        }
    }

    private fun sampleSculptedHead(out: MutableList<Float>, count: Int, rng: FastRng) {
        val golden = PI * (3.0 - sqrt(5.0))
        val headCx = 0.0f
        val headCy = 1.245f
        val headCz = -0.065f

        for (i in 0 until count) {
            val u = (i + 0.5f) / count.toFloat()
            val yNorm = 1f - 2f * u // +1 crown, -1 chin
            val rRing = sqrt((1f - yNorm * yNorm).coerceAtLeast(0f))
            val theta = (i * golden).toFloat()

            val nx = rRing * cos(theta)
            val nz = rRing * sin(theta)

            // Taper lower face naturally into jaw & chin; slightly fuller cranium in back
            val jawNarrow = if (yNorm < -0.15f) 1f + (yNorm + 0.15f) * 0.38f else 1f
            var x = headCx + nx * 0.102f * jawNarrow
            var y = headCy + yNorm * 0.132f
            var z = headCz + nz * 0.118f

            // Subtle anatomical facial profile (chin forward + nose bridge silhouette)
            if (nz > 0.65f && yNorm in -0.22f..0.12f && abs(nx) < 0.22f) {
                val noseBump = (1f - abs(nx) / 0.22f) * (1f - abs(yNorm + 0.05f) / 0.17f)
                z += noseBump * 0.024f
            }
            if (nz > 0.5f && yNorm < -0.55f) {
                z += 0.014f * (nz - 0.5f)
            }

            appendVertex(out, x, y, z, HumanBones.HEAD, HumanBones.HEAD, 1.0f, ParticleRole.BODY, rng.nextFloat())
        }
    }

    private fun sampleOverEarHeadphones(out: MutableList<Float>, rng: FastRng) {
        val headCy = 1.245f
        val headCz = -0.068f

        // 1. Thick curved studio headband arching cleanly over the crown
        val bandPoints = 320
        for (i in 0 until bandPoints) {
            val t = i.toFloat() / (bandPoints - 1).toFloat() // 0 left ear -> 1 right ear
            val angle = PI.toFloat() * (1f - t) // PI -> 0
            val ringAngle = rng.nextFloat() * (2f * PI.toFloat())
            val archRx = 0.136f
            val archRy = 0.152f
            val tubeThickX = 0.012f * cos(ringAngle)
            val tubeThickZ = 0.022f * sin(ringAngle)

            val bx = (archRx + tubeThickX) * cos(angle)
            val by = headCy + (archRy + tubeThickX) * sin(angle)
            val bz = headCz + tubeThickZ
            appendVertex(out, bx, by, bz, HumanBones.HEAD, HumanBones.HEAD, 1.0f, ParticleRole.HEADPHONES, rng.nextFloat())
        }

        // 2. Left & Right large over-ear studio cups (oval cushion + outer acoustic shell)
        val sides = floatArrayOf(-1f, 1f)
        for (side in sides) {
            val cupX = side * 0.126f
            val cupY = headCy - 0.012f
            val cupZ = headCz - 0.002f

            // Cushion torus + outer dome (260 pts per earcup -> unmistakable large headphones!)
            val cupPts = 280
            val golden = PI * (3.0 - sqrt(5.0))
            for (i in 0 until cupPts) {
                val u = (i + 0.5f) / cupPts.toFloat()
                val phi = (i * golden).toFloat()
                val yN = 1f - 2f * u
                val r = sqrt((1f - yN * yN).coerceAtLeast(0f))
                val lx = (r * cos(phi))
                val lz = (r * sin(phi))

                // Superellipsoid earcup (tall oval vertically, thick laterally)
                val sx = sign(lx) * abs(lx).pow(0.65f) * 0.032f
                val sy = sign(yN) * abs(yN).pow(0.75f) * 0.066f
                val sz = sign(lz) * abs(lz).pow(0.75f) * 0.054f

                appendVertex(
                    out,
                    cupX + sx,
                    cupY + sy,
                    cupZ + sz,
                    HumanBones.HEAD,
                    HumanBones.HEAD,
                    1.0f,
                    ParticleRole.HEADPHONES,
                    rng.nextFloat()
                )
            }

            // Crisp outer concentric acoustic rim on each earcup
            val rimPts = 70
            for (i in 0 until rimPts) {
                val a = (i.toFloat() / rimPts.toFloat()) * (2f * PI.toFloat())
                val ry = 0.044f * cos(a)
                val rz = 0.036f * sin(a)
                appendVertex(
                    out,
                    cupX + side * 0.033f,
                    cupY + ry,
                    cupZ + rz,
                    HumanBones.HEAD,
                    HumanBones.HEAD,
                    1.0f,
                    ParticleRole.HEADPHONES,
                    rng.nextFloat()
                )
            }
        }
    }

    private fun sampleSculptedFoot(
        out: MutableList<Float>,
        cx: Float,
        cy: Float,
        cz: Float,
        yawDeg: Float,
        count: Int,
        bone: Int,
        rng: FastRng
    ) {
        val yaw = Math.toRadians(yawDeg.toDouble()).toFloat()
        val cyaw = cos(yaw)
        val syaw = sin(yaw)
        val golden = PI * (3.0 - sqrt(5.0))

        for (i in 0 until count) {
            val u = (i + 0.5f) / count.toFloat()
            val yN = 1f - 2f * u
            val r = sqrt((1f - yN * yN).coerceAtLeast(0f))
            val theta = (i * golden).toFloat()

            val nx = r * cos(theta)
            val nz = r * sin(theta)

            // Flat sole at bottom, tapered toe forward
            val flatY = if (yN < 0f) yN * 0.55f else yN
            val toeTaper = if (nz > 0f) 1f - nz * 0.25f else 1f
            val lx = nx * 0.044f * toeTaper
            val ly = flatY * 0.036f * (if (nz > 0.2f) 0.72f else 1.0f)
            val lz = nz * 0.115f

            val wx = cx + lx * cyaw + lz * syaw
            val wz = cz - lx * syaw + lz * cyaw
            appendVertex(out, wx, cy + ly, wz, bone, bone, 1.0f, ParticleRole.BODY, rng.nextFloat())
        }
    }

    private fun sampleRoundedBox(
        out: MutableList<Float>,
        cx: Float,
        cy: Float,
        cz: Float,
        hx: Float,
        hy: Float,
        hz: Float,
        tiltXDeg: Float,
        count: Int,
        boneA: Int,
        boneB: Int,
        weightA: Float,
        role: Float,
        rng: FastRng
    ) {
        val rad = Math.toRadians(tiltXDeg.toDouble()).toFloat()
        val c = cos(rad)
        val s = sin(rad)
        val golden = PI * (3.0 - sqrt(5.0))

        for (i in 0 until count) {
            val u = (i + 0.5f) / count.toFloat()
            val yN = 1f - 2f * u
            val r = sqrt((1f - yN * yN).coerceAtLeast(0f))
            val theta = (i * golden).toFloat()
            val xN = r * cos(theta)
            val zN = r * sin(theta)

            // Superellipsoid p=0.38 creates crisp soft-beveled mid-century upholstery edges!
            val p = 0.38f
            val lx = sign(xN) * abs(xN).pow(p) * hx
            val ly = sign(yN) * abs(yN).pow(p) * hy
            val lz = sign(zN) * abs(zN).pow(p) * hz

            val ry = ly * c - lz * s
            val rz = ly * s + lz * c
            appendVertex(out, cx + lx, cy + ry, cz + rz, boneA, boneB, weightA, role, rng.nextFloat())
        }
    }

    private fun sampleSuperEllipsoid(
        out: MutableList<Float>,
        cx: Float,
        cy: Float,
        cz: Float,
        rx: Float,
        ry: Float,
        rz: Float,
        p: Float,
        count: Int,
        boneA: Int,
        boneB: Int,
        weightA: Float,
        role: Float,
        rng: FastRng
    ) {
        val golden = PI * (3.0 - sqrt(5.0))
        for (i in 0 until count) {
            val u = (i + 0.5f) / count.toFloat()
            val yN = 1f - 2f * u
            val r = sqrt((1f - yN * yN).coerceAtLeast(0f))
            val theta = (i * golden).toFloat()
            val xN = r * cos(theta)
            val zN = r * sin(theta)

            val lx = sign(xN) * abs(xN).pow(p) * rx
            val ly = sign(yN) * abs(yN).pow(p) * ry
            val lz = sign(zN) * abs(zN).pow(p) * rz
            appendVertex(out, cx + lx, cy + ly, cz + lz, boneA, boneB, weightA, role, rng.nextFloat())
        }
    }

    private fun sampleTaperedTube(
        out: MutableList<Float>,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        r0: Float, r1: Float,
        count: Int,
        boneA: Int, boneB: Int, weightA: Float,
        role: Float,
        rng: FastRng
    ) {
        val dx = x1 - x0
        val dy = y1 - y0
        val dz = z1 - z0
        val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.0001f)
        val ax = dx / len
        val ay = dy / len
        val az = dz / len

        // Orthonormal basis perpendicular to axis
        val upX = if (abs(ay) < 0.9f) 0f else 1f
        val upY = if (abs(ay) < 0.9f) 1f else 0f
        val upZ = 0f

        var bx = ay * upZ - az * upY
        var by = az * upX - ax * upZ
        var bz = ax * upY - ay * upX
        val bLen = sqrt(bx * bx + by * by + bz * bz).coerceAtLeast(0.0001f)
        bx /= bLen; by /= bLen; bz /= bLen

        val cx = ay * bz - az * by
        val cy = az * bx - ax * bz
        val cz = ax * by - ay * bx

        val golden = PI * (3.0 - sqrt(5.0))
        for (i in 0 until count) {
            val t = (i + 0.5f) / count.toFloat()
            val theta = (i * golden * 3.0).toFloat()
            val rad = r0 + (r1 - r0) * t
            val cosT = cos(theta)
            val sinT = sin(theta)

            val px = x0 + dx * t + (bx * cosT + cx * sinT) * rad
            val py = y0 + dy * t + (by * cosT + cy * sinT) * rad
            val pz = z0 + dz * t + (bz * cosT + cz * sinT) * rad

            // Smooth weight falloff near bone origin when blended with parent
            val w = if (boneA == boneB) 1.0f else (weightA + (1f - weightA) * t).coerceIn(0f, 1f)
            appendVertex(out, px, py, pz, boneA, boneB, w, role, rng.nextFloat())
        }
    }

    private fun appendVertex(
        out: MutableList<Float>,
        x: Float, y: Float, z: Float,
        boneA: Int, boneB: Int, weightA: Float,
        role: Float, seed: Float
    ) {
        out.add(x)
        out.add(y)
        out.add(z)
        out.add(boneA.toFloat())
        out.add(boneB.toFloat())
        out.add(weightA)
        out.add(role)
        out.add(seed)
    }

    private class FastRng(private var state: Int) {
        fun nextFloat(): Float {
            var x = state
            x = x xor (x shl 13)
            x = x xor (x ushr 17)
            x = x xor (x shl 5)
            state = x
            return (x and 0x7fffffff) / 2147483647.0f
        }
    }
}
