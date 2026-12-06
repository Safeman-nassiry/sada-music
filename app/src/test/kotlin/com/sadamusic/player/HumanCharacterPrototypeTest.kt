package com.sadamusic.player

import com.sadamusic.player.audio.AudioBands
import com.sadamusic.player.ui.components.HumanBones
import com.sadamusic.player.ui.components.HumanCharacterRig
import com.sadamusic.player.ui.components.HumanPointCloudGenerator
import com.sadamusic.player.ui.components.ParticleRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class HumanCharacterPrototypeTest {

    @Test
    fun generatesCompleteBoundedSeatedHumanHeadphonesAndChairPointCloud() {
        val cloud = HumanPointCloudGenerator.generate()
        assertTrue("Expected rich point cloud (> 6000 pts), got ${cloud.particleCount}", cloud.particleCount > 6000)

        var chairCount = 0
        var bodyCount = 0
        var breathCount = 0
        var headphoneCount = 0
        var tappingFootCount = 0

        val stride = HumanPointCloudGenerator.FLOATS_PER_VERTEX
        for (i in 0 until cloud.particleCount) {
            val base = i * stride
            val x = cloud.vertices[base + 0]
            val y = cloud.vertices[base + 1]
            val z = cloud.vertices[base + 2]
            val boneA = cloud.vertices[base + 3].toInt()
            val boneB = cloud.vertices[base + 4].toInt()
            val weightA = cloud.vertices[base + 5]
            val role = cloud.vertices[base + 6]

            assertTrue("Non-finite coordinate at $i", x.isFinite() && y.isFinite() && z.isFinite())
            assertTrue("X out of expected human+chair bounds: $x", abs(x) < 0.6f)
            assertTrue("Y out of expected bounds: $y", y in -0.1f..1.6f)
            assertTrue("Z out of expected bounds: $z", z in -0.65f..0.85f)
            assertTrue("Invalid boneA: $boneA", boneA in 0 until HumanBones.COUNT)
            assertTrue("Invalid boneB: $boneB", boneB in 0 until HumanBones.COUNT)
            assertTrue("Invalid weightA: $weightA", weightA in 0f..1f)

            if (boneA == HumanBones.TAPPING_FOOT) tappingFootCount++
            when (role) {
                ParticleRole.CHAIR -> chairCount++
                ParticleRole.BODY -> bodyCount++
                ParticleRole.CHEST_BREATH -> breathCount++
                ParticleRole.HEADPHONES -> headphoneCount++
            }
        }

        assertTrue("Chair points missing ($chairCount)", chairCount > 1500)
        assertTrue("Body points missing ($bodyCount)", bodyCount > 3000)
        assertTrue("Chest breathing points missing ($breathCount)", breathCount > 300)
        assertTrue("Over-ear headphone points missing ($headphoneCount)", headphoneCount > 800)
        assertTrue("Tapping foot points missing ($tappingFootCount)", tappingFootCount >= 200)
    }

    @Test
    fun silenceStopsMusicalMotionWhileKeepingCalmBreathing() {
        val rig = HumanCharacterRig()
        val loud = AudioBands(rms = 0.85f, bass = 0.90f, mid = 0.70f, high = 0.60f, flux = 0.75f, isSilent = false)

        // Excite character with loud music first
        repeat(18) { rig.step(loud, 1f / 30f, allowIdleBreathing = true) }
        assertTrue("Head should nod during bass/music (${rig.headNodDeg})", rig.headNodDeg > 4.0f)

        // Transition to silence -> all musical motion must decay to zero
        repeat(45) { rig.step(AudioBands.SILENT, 1f / 30f, allowIdleBreathing = true) }
        assertEquals("Head nod must stop on silence", 0f, rig.headNodDeg, 0.01f)
        assertEquals("Foot tap must stop on silence", 0f, rig.footTapDeg, 0.01f)
        assertEquals("Body sway must stop on silence", 0f, rig.bodySwayDeg, 0.01f)
        assertEquals("Hand groove must stop on silence", 0f, rig.handGrooveDeg, 0.01f)

        // Calm breathing stays alive gently when enabled
        var maxBreath = 0f
        repeat(90) {
            rig.step(AudioBands.SILENT, 1f / 30f, allowIdleBreathing = true)
            if (rig.breathAmount > maxBreath) maxBreath = rig.breathAmount
        }
        assertTrue("Gentle breathing should remain gently alive ($maxBreath)", maxBreath > 0.2f)
    }

    @Test
    fun bassAndMidDriveHeadNoddingFootTappingAndBodyGroove() {
        val rig = HumanCharacterRig()
        val bassBeat = AudioBands(rms = 0.78f, bass = 0.92f, mid = 0.55f, high = 0.40f, flux = 0.65f, isSilent = false)

        var maxHeadNod = 0f
        var maxFootTap = 0f
        var maxBodySway = 0f
        var maxHandGroove = 0f

        repeat(45) {
            rig.step(bassBeat, 1f / 30f, allowIdleBreathing = true)
            if (rig.headNodDeg > maxHeadNod) maxHeadNod = rig.headNodDeg
            if (rig.footTapDeg > maxFootTap) maxFootTap = rig.footTapDeg
            if (abs(rig.bodySwayDeg) > maxBodySway) maxBodySway = abs(rig.bodySwayDeg)
            if (abs(rig.handGrooveDeg) > maxHandGroove) maxHandGroove = abs(rig.handGrooveDeg)
        }

        assertTrue("Expected expressive head nodding ($maxHeadNod)", maxHeadNod > 8.0f)
        assertTrue("Expected rhythmic foot tapping ($maxFootTap)", maxFootTap > 8.0f)
        assertTrue("Expected subtle upper-body sway ($maxBodySway)", maxBodySway > 2.0f)
        assertTrue("Expected relaxed hand groove ($maxHandGroove)", maxHandGroove > 2.0f)
    }

    @Test
    fun cpuSkeletalRigPerformanceWellUnder30FpsBudget() {
        val rig = HumanCharacterRig()
        val active = AudioBands(rms = 0.7f, bass = 0.8f, mid = 0.6f, high = 0.5f, flux = 0.5f, isSilent = false)

        val startNs = System.nanoTime()
        repeat(1000) {
            rig.step(active, 1f / 30f, allowIdleBreathing = true)
        }
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0

        // 1,000 frames must complete far under 150ms (< 0.15ms per frame vs 33.3ms budget)
        assertTrue("Expected < 150ms for 1,000 frames, took ${elapsedMs}ms", elapsedMs < 150.0)
    }
}
