package com.jarves.mh.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogRedactionTest {
    @Test
    fun `masks credential assignments and bearer tokens`() {
        val redacted = redactLogText("api_key=sk-live-123456789 token: abcdef password=hunter2 Authorization=Bearer xyz789")
        assertFalse(redacted.contains("sk-live-123456789"))
        assertFalse(redacted.contains("abcdef"))
        assertFalse(redacted.contains("hunter2"))
        assertFalse(redacted.contains("xyz789"))
        assertTrue(redacted.contains("api_key=•••"))
    }

    @Test
    fun `masks e-mails and IP addresses but keeps the rest`() {
        val redacted = redactLogText("user tiendk195@example.com from 192.168.1.20 port 8080 version 2.4.6 ok")
        assertFalse(redacted.contains("tiendk195@example.com"))
        assertFalse(redacted.contains("192.168.1.20"))
        assertTrue(redacted.contains("port 8080"))
        assertTrue(redacted.contains("version 2.4.6"))
    }
}
