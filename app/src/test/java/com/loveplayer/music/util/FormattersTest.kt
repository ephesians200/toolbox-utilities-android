package com.loveplayer.music.util

import org.junit.Assert.assertEquals
import org.junit.Test

class FormattersTest {

    @Test
    fun `formatDuration returns zero for non-positive values`() {
        assertEquals("0:00", formatDuration(0))
        assertEquals("0:00", formatDuration(-500))
    }

    @Test
    fun `formatDuration formats under a minute`() {
        assertEquals("0:09", formatDuration(9_000))
    }

    @Test
    fun `formatDuration formats minutes and seconds`() {
        assertEquals("3:05", formatDuration(185_000))
    }

    @Test
    fun `formatDuration formats hours once duration reaches an hour`() {
        assertEquals("1:15:30", formatDuration(4_530_000))
    }

    @Test
    fun `formatFileSize returns dash for non-positive values`() {
        assertEquals("-", formatFileSize(0))
        assertEquals("-", formatFileSize(-1))
    }

    @Test
    fun `formatFileSize formats megabytes`() {
        assertEquals("5 MB", formatFileSize(5L * 1024 * 1024))
    }

    @Test
    fun `formatFileSize formats gigabytes once it reaches 1024 MB`() {
        assertEquals("2.0 GB", formatFileSize(2L * 1024 * 1024 * 1024))
    }
}
