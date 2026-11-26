package com.toolbox.utilities.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolRegistryTest {

    @Test
    fun `tool ids are unique`() {
        val ids = ToolRegistry.tools.map { it.id }
        assertEquals("duplicate tool ids: ${ids.groupBy { it }.filter { it.value.size > 1 }.keys}", ids.size, ids.toSet().size)
    }

    @Test
    fun `popular tools exist and are never Pro-locked`() {
        ToolRegistry.popularFreeIds.forEach { id ->
            val tool = ToolRegistry.find(id)
            assertNotNull("popular tool $id is missing", tool)
            assertFalse("popular tool $id must be free so the first impression is never a lock", tool!!.isPro)
        }
    }

    @Test
    fun `Ghana list only references real tools`() {
        ToolRegistry.ghanaToolIds.forEach { assertNotNull("ghana tool $it is missing", ToolRegistry.find(it)) }
    }

    @Test
    fun `blank query finds nothing`() {
        assertTrue(ToolRegistry.search("").isEmpty())
        assertTrue(ToolRegistry.search("   ").isEmpty())
    }

    @Test
    fun `search finds a tool by name`() {
        assertTrue(ToolRegistry.search("merge").any { it.id == "pdf_merge" })
    }

    @Test
    fun `search understands synonyms`() {
        assertTrue(ToolRegistry.search("combine").any { it.id == "pdf_merge" })
        assertTrue(ToolRegistry.search("shrink").any { it.id == "pdf_compress" })
    }

    @Test
    fun `search tolerates one typo on longer words`() {
        assertTrue(ToolRegistry.search("compres").any { it.id == "pdf_compress" })
    }

    @Test
    fun `every category has at least one tool`() {
        Category.entries.forEach { assertTrue("${it.id} has no tools", ToolRegistry.byCategory(it).isNotEmpty()) }
    }
}
