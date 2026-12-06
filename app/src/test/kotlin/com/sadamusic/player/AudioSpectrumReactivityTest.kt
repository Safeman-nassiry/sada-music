package com.sadamusic.player

import com.sadamusic.player.audio.AudioSpectrumAnalyzer
import com.sadamusic.player.ui.components.ParticleKinematicState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class AudioSpectrumReactivityTest {

    private fun generateSineWave(freqHz: Float, amplitude: Float, sampleRate: Int = 44100, count: Int = 1024): FloatArray {
        return FloatArray(count) { i ->
            (amplitude * sin(2.0 * PI * freqHz * i / sampleRate)).toFloat()
        }
    }

    @Test
    fun silenceFreezesParticlesCompletely() {
        val analyzer = AudioSpectrumAnalyzer()
        analyzer.setSampleRate(44100)
        analyzer.setPlaying(true)

        val silence = FloatArray(1024) { 0f }
        val now = 10_000L
        analyzer.pushMonoSamples(silence, nowMs = now)
        val bands = analyzer.sampleAndUpdate(nowMs = now)

        assertTrue("Silence must be flagged silent", bands.isSilent)
        assertEquals(0f, bands.rms, 0.0001f)
        assertEquals(0f, bands.bass, 0.0001f)
        assertEquals(0f, bands.mid, 0.0001f)
        assertEquals(0f, bands.high, 0.0001f)

        val kinematics = ParticleKinematicState()
        val initialFlow = kinematics.flowTime
        val initialRotY = kinematics.rotY
        val initialRotX = kinematics.rotX

        // Multiple render steps during silence must keep particles completely stationary
        repeat(15) {
            kinematics.step(bands, 1f / 30f)
        }
        assertEquals(initialFlow, kinematics.flowTime, 0.0001f)
        assertEquals(initialRotY, kinematics.rotY, 0.0001f)
        assertEquals(initialRotX, kinematics.rotX, 0.0001f)
    }

    @Test
    fun bassFrequencyDrivesBassBandPrimarily() {
        val analyzer = AudioSpectrumAnalyzer()
        analyzer.setSampleRate(44100)
        analyzer.setPlaying(true)

        val bassPcm = generateSineWave(freqHz = 80f, amplitude = 0.75f)
        val now = 20_000L
        var bands = analyzer.latestBands
        repeat(8) { step ->
            analyzer.pushMonoSamples(bassPcm, nowMs = now + step * 33L)
            bands = analyzer.sampleAndUpdate(nowMs = now + step * 33L)
        }

        assertFalse(bands.isSilent)
        assertTrue("Expected strong bass (${bands.bass})", bands.bass > 0.45f)
        assertTrue("Expected bass (${bands.bass}) > mid (${bands.mid})", bands.bass > bands.mid * 1.5f)
        assertTrue("Expected bass (${bands.bass}) > high (${bands.high})", bands.bass > bands.high * 2.0f)
    }

    @Test
    fun midFrequencyDrivesMidBandAndOrganicMorphing() {
        val analyzer = AudioSpectrumAnalyzer()
        analyzer.setSampleRate(44100)
        analyzer.setPlaying(true)

        val midPcm = generateSineWave(freqHz = 950f, amplitude = 0.65f)
        val now = 30_000L
        var bands = analyzer.latestBands
        val kinematics = ParticleKinematicState()
        val initialMorph = kinematics.morphPhase

        repeat(8) { step ->
            analyzer.pushMonoSamples(midPcm, nowMs = now + step * 33L)
            bands = analyzer.sampleAndUpdate(nowMs = now + step * 33L)
            kinematics.step(bands, 1f / 30f)
        }

        assertFalse(bands.isSilent)
        assertTrue("Expected strong mid (${bands.mid})", bands.mid > 0.35f)
        assertTrue("Expected mid (${bands.mid}) > bass (${bands.bass})", bands.mid > bands.bass * 1.5f)
        assertTrue("Expected morphPhase to advance on mid audio", kinematics.morphPhase > initialMorph + 0.05f)
    }

    @Test
    fun highFrequencyDrivesHighBandPrimarily() {
        val analyzer = AudioSpectrumAnalyzer()
        analyzer.setSampleRate(44100)
        analyzer.setPlaying(true)

        val highPcm = generateSineWave(freqHz = 6500f, amplitude = 0.55f)
        val now = 40_000L
        var bands = analyzer.latestBands
        repeat(8) { step ->
            analyzer.pushMonoSamples(highPcm, nowMs = now + step * 33L)
            bands = analyzer.sampleAndUpdate(nowMs = now + step * 33L)
        }

        assertFalse(bands.isSilent)
        assertTrue("Expected strong high (${bands.high})", bands.high > 0.35f)
        assertTrue("Expected high (${bands.high}) > bass (${bands.bass})", bands.high > bands.bass * 2.0f)
    }

    @Test
    fun gradualTransitionFromQuietToLoudToSilence() {
        val analyzer = AudioSpectrumAnalyzer()
        analyzer.setSampleRate(44100)
        analyzer.setPlaying(true)

        val quietPcm = generateSineWave(freqHz = 220f, amplitude = 0.05f)
        val loudPcm = generateSineWave(freqHz = 220f, amplitude = 0.80f)
        val silentPcm = FloatArray(1024) { 0f }

        val quietState = ParticleKinematicState()
        val loudState = ParticleKinematicState()
        var t = 50_000L

        // Quiet passage -> subtle light movement
        repeat(6) {
            analyzer.pushMonoSamples(quietPcm, nowMs = t)
            val b = analyzer.sampleAndUpdate(nowMs = t)
            quietState.step(b, 1f / 30f)
            t += 33L
        }
        val quietDelta = quietState.flowTime - 1.85f

        // Loud passage -> faster & broader movement
        val analyzerLoud = AudioSpectrumAnalyzer().apply {
            setSampleRate(44100)
            setPlaying(true)
        }
        repeat(6) {
            analyzerLoud.pushMonoSamples(loudPcm, nowMs = t)
            val b = analyzerLoud.sampleAndUpdate(nowMs = t)
            loudState.step(b, 1f / 30f)
            t += 33L
        }
        val loudDelta = loudState.flowTime - 1.85f

        assertTrue("Quiet sound should produce gentle movement ($quietDelta)", quietDelta > 0.01f)
        assertTrue("Loud sound ($loudDelta) must drive faster movement than quiet ($quietDelta)", loudDelta > quietDelta * 1.4f)

        // Transition back to silence -> smoothly decays to rest and freezes
        repeat(30) {
            analyzerLoud.pushMonoSamples(silentPcm, nowMs = t)
            val b = analyzerLoud.sampleAndUpdate(nowMs = t)
            loudState.step(b, 1f / 30f)
            t += 33L
        }
        val settledFlow = loudState.flowTime
        val settledBands = analyzerLoud.sampleAndUpdate(nowMs = t + 33L)
        loudState.step(settledBands, 1f / 30f)
        assertTrue("Should settle to silent after silence passage", settledBands.isSilent)
        assertEquals("Flow should freeze completely once silent", settledFlow, loudState.flowTime, 0.0001f)
    }
}
