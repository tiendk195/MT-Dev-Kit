package com.jarves.mh.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReplyReaderTest {
    @Test
    fun `splits sentences on terminators`() {
        assertEquals(
            listOf("Hello world.", "How are you?", "Fine now!"),
            splitForReading("Hello world. How are you? Fine now!"),
        )
    }

    @Test
    fun `strips markdown noise and code fences`() {
        val sentences = splitForReading("# Title\n**Bold** claim here.\n```\nval x = 1\n```\nDone.")
        assertTrue(sentences.first().contains("Title"))
        assertTrue(sentences.none { it.contains('*') || it.contains('#') })
    }

    @Test
    fun `keeps single fragment as one sentence`() {
        assertEquals(listOf("just text"), splitForReading("  just text  "))
    }
}
