package com.aqzey.marktive

import com.aqzey.marktive.data.model.DefaultTemplates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultTemplatesTest {

    @Test
    fun `at least 10 built-in templates exist with unique ids`() {
        val all = DefaultTemplates.all
        assertTrue(all.size >= 10)
        assertEquals(all.size, all.map { it.id }.distinct().size)
    }

    @Test
    fun `all built-in templates use valid normalized coordinates and hex colors`() {
        val hexRegex = Regex("^#[0-9A-Fa-f]{6}$")
        DefaultTemplates.all.forEach { tpl ->
            assertTrue(tpl.isBuiltIn)
            assertTrue(tpl.offsetX in 0f..1f)
            assertTrue(tpl.offsetY in 0f..1f)
            assertTrue(tpl.widthFraction in 0.4f..1f)
            assertTrue(tpl.opacity in 0f..1f)
            assertTrue("Invalid text color in ${tpl.id}", hexRegex.matches(tpl.textColorHex))
            assertTrue("Invalid accent color in ${tpl.id}", hexRegex.matches(tpl.accentColorHex))
            assertTrue("Invalid background color in ${tpl.id}", hexRegex.matches(tpl.backgroundColorHex))
        }
    }
}
