package com.toolbox.utilities.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FreeRunQuotaTest {

    @Test
    fun `no stored value means nothing used`() {
        assertTrue(FreeRunQuota.parse(null, "20261008").isEmpty())
        assertTrue(FreeRunQuota.parse("", "20261008").isEmpty())
    }

    @Test
    fun `counts from a previous day are ignored so the quota resets daily`() {
        val raw = FreeRunQuota.encode(mapOf("pdf_merge" to 2), "20261007")
        assertTrue(FreeRunQuota.parse(raw, "20261008").isEmpty())
    }

    @Test
    fun `encode and parse round-trip on the same day`() {
        val counts = mapOf("pdf_merge" to 2, "pdf_split" to 1)
        val raw = FreeRunQuota.encode(counts, "20261008")
        assertEquals(counts, FreeRunQuota.parse(raw, "20261008"))
    }

    @Test
    fun `malformed entries are skipped instead of crashing`() {
        val parsed = FreeRunQuota.parse("20261008|pdf_merge:2,broken,pdf_split:x,a:b:c", "20261008")
        assertEquals(mapOf("pdf_merge" to 2), parsed)
    }

    @Test
    fun `remaining never goes below zero`() {
        assertEquals(FreeRunQuota.FREE_RUNS_PER_TOOL_PER_DAY, FreeRunQuota.remaining(0))
        assertEquals(0, FreeRunQuota.remaining(FreeRunQuota.FREE_RUNS_PER_TOOL_PER_DAY))
        assertEquals(0, FreeRunQuota.remaining(99))
    }
}
