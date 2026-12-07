package com.jarves.mh.runtime

import android.util.Log
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean
import org.json.JSONObject

/**
 * Pass-through local proxy between an agent CLI and its OpenAI-compatible
 * endpoint. It forwards requests and streams responses untouched while
 * scanning the body for usage objects, so reply stats work for harnesses
 * whose protocol does not report tokens (plan B for DeepSeek Harness).
 */
internal class UsageProxyGateway(private val upstreamUrl: String) : AutoCloseable {
    private val running = AtomicBoolean(true)
    private val server = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
    val url: String = "http://127.0.0.1:${server.localPort}"

    fun start(): UsageProxyGateway = apply {
        Thread({ acceptLoop() }, "mh-usage-proxy").apply { isDaemon = true; start() }
    }

    private fun acceptLoop() {
        while (running.get()) {
            runCatching { server.accept() }.getOrNull()?.let { socket ->
                Thread({ runCatching { handle(socket) }.onFailure { Log.w(TAG, "proxy request failed", it) } }, "mh-usage-proxy-req")
                    .apply { isDaemon = true; start() }
            }
        }
    }

    private fun handle(socket: Socket) {
        socket.use { client ->
            val input = BufferedInputStream(client.getInputStream())
            val requestLine = readLine(input) ?: return
            val headers = mutableMapOf<String, String>()
            while (true) {
                val line = readLine(input) ?: return
                if (line.isEmpty()) break
                val split = line.indexOf(':')
                if (split > 0) headers[line.substring(0, split).lowercase()] = line.substring(split + 1).trim()
            }
            val length = headers["content-length"]?.toIntOrNull() ?: 0
            val bodyBytes = ByteArray(length)
            var offset = 0
            while (offset < length) {
                val count = input.read(bodyBytes, offset, length - offset)
                if (count < 0) break
                offset += count
            }
            val path = requestLine.split(' ').getOrNull(1).orEmpty().substringBefore('?')
            val connection = (URL(upstreamUrl.trimEnd('/') + path).openConnection() as HttpURLConnection).apply {
                requestMethod = if (requestLine.startsWith("GET", ignoreCase = true)) "GET" else "POST"
                headers.forEach { (name, value) ->
                    if (name !in SKIPPED_REQUEST_HEADERS) setRequestProperty(name, value)
                }
                if (length > 0) {
                    doOutput = true
                    setFixedLengthStreamingMode(length)
                }
                connectTimeout = 20_000
                readTimeout = 600_000
            }
            if (length > 0) connection.outputStream.use { it.write(bodyBytes) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream

            val out = BufferedOutputStream(client.getOutputStream())
            out.write("HTTP/1.1 $code ${connection.responseMessage.orEmpty()}\r\n".toByteArray())
            connection.headerFields.forEach { (name, values) ->
                if (name != null && name.lowercase() !in SKIPPED_RESPONSE_HEADERS && values.isNotEmpty()) {
                    out.write("$name: ${values[0]}\r\n".toByteArray())
                }
            }
            out.write("Connection: close\r\n\r\n".toByteArray())
            if (stream == null) {
                out.flush()
                return
            }
            val scanner = UsageScan { input, output, cached ->
                ReplyUsageRegistry.record(input, output, cached)
            }
            val buffer = ByteArray(8_192)
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                out.write(buffer, 0, count)
                out.flush()
                scanner.feed(String(buffer, 0, count, Charsets.UTF_8))
            }
            scanner.finish()
            out.flush()
        }
    }

    private fun readLine(input: BufferedInputStream): String? {
        val line = StringBuilder()
        while (true) {
            val value = input.read()
            if (value < 0) return if (line.isEmpty()) null else line.toString()
            if (value == '\n'.code) return line.toString().trimEnd('\r')
            line.append(value.toChar())
        }
    }

    override fun close() {
        running.set(false)
        server.close()
    }

    private companion object {
        const val TAG = "UsageProxy"
        val SKIPPED_REQUEST_HEADERS = setOf("host", "content-length", "connection")
        val SKIPPED_RESPONSE_HEADERS = setOf("content-length", "transfer-encoding", "connection")
    }
}

/**
 * Incremental scanner that extracts every balanced `{"usage": {...}}` object
 * from a (possibly chunked) response stream.
 */
internal class UsageScan(private val onUsage: (Long, Long, Long) -> Unit) {
    private val pending = StringBuilder()
    private var inside = false
    private var inString = false
    private var escaped = false
    private var depth = 0
    private var braceIndex = -1

    fun feed(chunk: String) {
        pending.append(chunk)
        process()
        // Keep a small tail: an unmatched partial `"usage"` key or an open object.
        if (!inside) {
            val keepFrom = maxOf(0, pending.length - 16)
            pending.delete(0, keepFrom)
        }
    }

    fun finish() = process()

    private fun process() {
        var index = 0
        while (index < pending.length) {
            val character = pending[index]
            if (!inside) {
                if (character == 'u' && pending.startsWith("\"usage\"", index)) {
                    val brace = pending.indexOf('{', index)
                    if (brace < 0) return // wait for the object to arrive
                    index = brace
                    inside = true
                    inString = false
                    escaped = false
                    depth = 0
                    braceIndex = brace
                    continue
                }
                index++
            } else {
                if (escaped) {
                    escaped = false
                } else if (character == '\\' && inString) {
                    escaped = true
                } else if (character == '"') {
                    inString = !inString
                } else if (!inString) {
                    if (character == '{') depth++
                    if (character == '}') {
                        depth--
                        if (depth == 0) {
                            val objectText = pending.substring(braceIndex, index + 1)
                            runCatching {
                                val usage = JSONObject(objectText)
                                val cached = usage.optLong("cache_read_input_tokens") +
                                    (usage.optJSONObject("prompt_tokens_details")?.optLong("cached_tokens") ?: 0L)
                                onUsage(
                                    usage.optLong("input_tokens") + usage.optLong("prompt_tokens"),
                                    usage.optLong("output_tokens") + usage.optLong("completion_tokens"),
                                    cached,
                                )
                            }
                            pending.delete(0, index + 1)
                            index = 0
                            inside = false
                            continue
                        }
                    }
                }
                index++
            }
        }
    }
}
