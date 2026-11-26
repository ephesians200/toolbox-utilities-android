package com.toolbox.utilities.tools

import com.toolbox.utilities.tools.framework.ToolException
import com.toolbox.utilities.tools.pdf.PdfTools
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class PdfRangesTest {

    @Test
    fun `blank spec selects every page`() {
        assertEquals(listOf(0, 1, 2, 3), PdfTools.parseRanges("", 4))
    }

    @Test
    fun `single pages and ranges are converted to zero-based indices`() {
        assertEquals(listOf(0, 1, 2, 4), PdfTools.parseRanges("1-3, 5", 6))
    }

    @Test
    fun `open ended range runs to the last page`() {
        assertEquals(listOf(2, 3, 4), PdfTools.parseRanges("3-", 5))
    }

    @Test
    fun `out of range pages are dropped and duplicates collapsed`() {
        assertEquals(listOf(0, 1), PdfTools.parseRanges("1,1,2,99", 3))
    }

    @Test
    fun `a spec with no valid page fails with a friendly error`() {
        try {
            PdfTools.parseRanges("40-50", 3)
            fail("expected a ToolException")
        } catch (expected: ToolException) {
            // ok
        }
    }
}
