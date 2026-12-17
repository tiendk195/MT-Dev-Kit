package com.jarves.mh.runtime

import com.jarves.mh.model.AgentKind
import com.jarves.mh.model.providersForAgent
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenCodeBridgeTest {
    @Test
    fun `parses one provider model id per line and drops noise`() {
        val lines = sequenceOf(
            "",
            "opencode/big-pickle",
            "  opencode/deepseek-v4.1-flash-free  ",
            "opencode/big-pickle",
            "opencode v2.4.6",
            "error: could not reach registry",
        )
        assertEquals(
            listOf("opencode/big-pickle", "opencode/deepseek-v4.1-flash-free"),
            parseOpenCodeModelList(lines),
        )
    }

    @Test
    fun `run command uses the default model and appends the prompt last`() {
        val command = openCodeRunCommand("", null, "list files")
        assertEquals(
            listOf(
                "/opt/oc/opencode",
                "run",
                "--standalone",
                "--format",
                "json",
                "--auto",
                "--model",
                "opencode/deepseek-v4.1-flash-free",
                "list files",
            ),
            command,
        )
    }

    @Test
    fun `run command resumes the stored session`() {
        val command = openCodeRunCommand("opencode/iceman-free", "ses_123", "next step")
        val sessionIndex = command.indexOf("--session")
        assertTrue(sessionIndex > 0)
        assertEquals("ses_123", command[sessionIndex + 1])
        assertEquals("next step", command.last())
        assertEquals("opencode/iceman-free", command[command.indexOf("--model") + 1])
    }

    @Test
    fun `workspace prompt pins the guest directory`() {
        val prompt = openCodeWorkspacePrompt("demo", "add tests")
        assertTrue(prompt.contains("/workspace/demo"))
        assertTrue(prompt.endsWith("add tests"))
    }

    @Test
    fun `patches the ELF interpreter and keeps the segment size`() {
        val binary = File.createTempFile("opencode-elf", ".bin")
        try {
            val bytes = ByteArray(512)
            bytes[0] = 0x7f
            bytes[1] = 'E'.code.toByte()
            bytes[2] = 'L'.code.toByte()
            bytes[3] = 'F'.code.toByte()
            bytes[4] = 2
            bytes[5] = 1
            val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            buffer.putLong(0x20, 64L)
            buffer.putShort(0x36, 56)
            buffer.putShort(0x38, 1)
            buffer.putInt(64, 3)
            buffer.putLong(64 + 8, 200L)
            buffer.putLong(64 + 32, 32L)
            val original = "/lib/ld-linux-aarch64.so.1".toByteArray(Charsets.US_ASCII)
            original.copyInto(bytes, 200)
            binary.writeBytes(bytes)

            patchOpenCodeElfInterpreter(binary, "/opt/oc/ld.so")

            val patched = binary.readBytes()
            val interpreter = "/opt/oc/ld.so"
            assertEquals(interpreter, patched.copyOfRange(200, 200 + interpreter.length).toString(Charsets.US_ASCII))
            assertTrue(patched.copyOfRange(200 + interpreter.length, 232).all { it == 0.toByte() })
        } finally {
            binary.delete()
        }
    }

    @Test
    fun `friendly error keeps an exit code and hides raw json`() {
        assertEquals("OpenCode exited with code 2", openCodeFriendlyError("OpenCode exited with code 2"))
        assertEquals(
            "OpenCode could not complete the task.",
            openCodeFriendlyError("   "),
        )
    }

    @Test
    fun `parses step finish token usage`() {
        val parsed = OpenCodeEventParser.parse(
            """{"type":"step_finish","sessionID":"ses_1","part":{"type":"step-finish","tokens":{"input":1000,"output":200,"reasoning":34,"cache":{"read":480,"write":20}}}}""",
        )
        assertEquals(OpenCodeParsedEvent.StepUsage(1000L, 200L, 500L), parsed)
    }

    @Test
    fun `step finish without tokens falls back to session`() {
        val parsed = OpenCodeEventParser.parse(
            """{"type":"step_finish","sessionID":"ses_2","part":{"type":"step-finish"}}""",
        )
        assertEquals(OpenCodeParsedEvent.Session("ses_2"), parsed)
    }

    @Test
    fun `parses error events with their provider message`() {
        val parsed = OpenCodeEventParser.parse(
            """{"type":"error","sessionID":"ses_3","error":{"type":"provider.free-limit","message":"Free usage limit reached. Connect a provider or subscribe to OpenCode Go to keep going, or switch models.","status":429}}""",
        )
        assertEquals(
            OpenCodeParsedEvent.Error("Free usage limit reached. Connect a provider or subscribe to OpenCode Go to keep going, or switch models."),
            parsed,
        )
    }

    @Test
    fun `friendly error explains the free model limit`() {
        assertEquals(
            "Free model limit reached. Wait a while, switch to another model, or connect a provider.",
            openCodeFriendlyError("Free usage limit reached. Connect a provider or subscribe to OpenCode Go to keep going, or switch models."),
        )
    }

    @Test
    fun `opencode agent has no api key providers`() {
        assertTrue(providersForAgent(AgentKind.OPENCODE).isEmpty())
        assertFalse(providersForAgent(AgentKind.CLAUDE_CODE).isEmpty())
    }
}
