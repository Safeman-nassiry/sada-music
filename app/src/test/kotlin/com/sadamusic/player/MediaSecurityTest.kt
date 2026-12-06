package com.sadamusic.player

import com.sadamusic.player.data.MediaSecurity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaSecurityTest {

    @Test
    fun allowsValidLocalContentUri() {
        assertTrue(MediaSecurity.isSafeLocalAudioUri("content://media/external/audio/media/42"))
        assertTrue(MediaSecurity.isSafeLocalAudioUri("content://media/external/audio/albumart/7"))
    }

    @Test
    fun blocksNetworkAndFileSchemesAndTraversal() {
        assertFalse(MediaSecurity.isSafeLocalAudioUri("https://example.com/song.mp3"))
        assertFalse(MediaSecurity.isSafeLocalAudioUri("http://127.0.0.1/audio.mp3"))
        assertFalse(MediaSecurity.isSafeLocalAudioUri("file:///sdcard/Music/track.mp3"))
        assertFalse(MediaSecurity.isSafeLocalAudioUri("javascript:alert(1)"))
        assertFalse(MediaSecurity.isSafeLocalAudioUri("content://media/external/../../etc/passwd"))
        assertFalse(MediaSecurity.isSafeLocalAudioUri("content:///no-authority"))
        assertFalse(MediaSecurity.isSafeLocalAudioUri(""))
    }

    @Test
    fun stripsBidiAndControlCharacters() {
        val malicious = "Track\u202Egp3.mp3\u0000\nName"
        assertEquals("Track gp3.mp3 Name", MediaSecurity.sanitizeText(malicious))
    }

    @Test
    fun formatsDurationAndAudioBadges() {
        assertEquals("0:05", MediaSecurity.formatDuration(5_000L))
        assertEquals("3:42", MediaSecurity.formatDuration(222_000L))
        assertEquals("1:02:09", MediaSecurity.formatDuration(3_729_000L))
        assertEquals("FLAC · 940k", MediaSecurity.formatAudioBadge("audio/flac", 940))
        assertEquals("MP3 · 320k", MediaSecurity.formatAudioBadge("audio/mpeg", 320))
        assertEquals("OPUS", MediaSecurity.formatAudioBadge("audio/opus", 0))
    }
}
