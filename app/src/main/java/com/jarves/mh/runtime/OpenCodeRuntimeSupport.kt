package com.jarves.mh.runtime

import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.zstandard.ZstdCompressorInputStream

internal const val DEFAULT_OPENCODE_MODEL = "opencode/deepseek-v4.1-flash-free"

internal val OPENCODE_FREE_MODELS: List<String> = listOf(
    "opencode/big-pickle",
    DEFAULT_OPENCODE_MODEL,
    "opencode/flint-40b-free",
    "opencode/hy4-flash-free",
    "opencode/iceman-free",
    "opencode/mimo-v2.6-flash-free",
    "opencode/nemotron-3.5-lightning-free",
    "opencode/nemotron-3.5-super-vl-free",
    "opencode/seaglass-alpha-free",
    "opencode/subq-savant-1.4-free",
    "opencode/tidepool-alpha-free",
    "opencode/tinsel-alpha-free",
)

private val openCodeModelLine = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.:/#@+-]+$")

/** Parses `opencode models --standalone`, which prints one provider/model id per line. */
internal fun parseOpenCodeModelList(lines: Sequence<String>): List<String> =
    lines.map { it.trim() }
        .filter { openCodeModelLine.matches(it) }
        .distinct()
        .toList()

/**
 * Rewrites the ELF64 PT_INTERP string in place. The replacement must fit in the original
 * segment; remaining bytes are NUL-padded so the segment size stays unchanged.
 */
internal fun patchOpenCodeElfInterpreter(file: File, interpreter: String) {
    require(interpreter.startsWith("/")) { "Interpreter must be an absolute path" }
    val replacement = interpreter.toByteArray(Charsets.US_ASCII)
    RandomAccessFile(file, "rw").use { raf ->
        val magic = ByteArray(5).also { raf.readFully(it) }
        require(magic.contentEquals(byteArrayOf(0x7f, 'E'.code.toByte(), 'L'.code.toByte(), 'F'.code.toByte(), 2))) {
            "OpenCode binary is not a 64-bit ELF"
        }
        raf.seek(5)
        require(raf.readUnsignedByte() == 1) { "OpenCode binary is not little-endian" }
        raf.seek(0x20)
        val phoff = raf.readLongLE()
        raf.seek(0x36)
        val phentsize = raf.readUnsignedShortLE()
        val phnum = raf.readUnsignedShortLE()
        require(phoff > 0 && phentsize >= 56 && phnum > 0) { "Invalid ELF program headers" }
        for (index in 0 until phnum) {
            val base = phoff + index.toLong() * phentsize
            raf.seek(base)
            val type = raf.readIntLE()
            if (type != 3) continue
            raf.seek(base + 8)
            val offset = raf.readLongLE()
            raf.seek(base + 32)
            val size = raf.readLongLE()
            require(offset > 0 && size > 0) { "Invalid ELF interpreter segment" }
            require(replacement.size <= size) { "ELF interpreter path is too long" }
            raf.seek(offset)
            raf.write(replacement)
            raf.write(ByteArray((size - replacement.size).toInt()))
            return
        }
        error("ELF interpreter segment not found")
    }
}

private fun RandomAccessFile.readUnsignedShortLE(): Int {
    val b0 = readUnsignedByte()
    val b1 = readUnsignedByte()
    return b0 or (b1 shl 8)
}

private fun RandomAccessFile.readIntLE(): Int {
    val bytes = ByteArray(4).also { readFully(it) }
    return ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).int
}

private fun RandomAccessFile.readLongLE(): Long {
    val bytes = ByteArray(8).also { readFully(it) }
    return ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).long
}

private const val AR_HEADER_SIZE = 60

/**
 * Extracts the glibc shared libraries OpenCode needs from an Ubuntu libc6 .deb.
 * Ubuntu 24.04 packages its payload as data.tar.zst, which commons-compress can read.
 */
internal fun extractOpenCodeDebLibraries(debFile: File, outputDir: File) {
    val wanted = mapOf(
        "ld-linux-aarch64.so.1" to "ld.so",
        "libc.so.6" to "libc.so.6",
        "libdl.so.2" to "libdl.so.2",
        "libm.so.6" to "libm.so.6",
        "libpthread.so.0" to "libpthread.so.0",
    )
    val archiveTemp = File.createTempFile("data-", ".tar.zst", outputDir.parentFile ?: outputDir)
    try {
        extractArMemberToFile(debFile, archiveTemp, "data.tar")
        val inferred = inferDataArchiveCompression(debFile) ?: "zst"
        require(inferred == "zst") { "Unsupported libc6 package compression: $inferred" }
        DataInputStream(ZstdCompressorInputStream(BufferedInputStream(FileInputStream(archiveTemp)))).use { input ->
            TarArchiveInputStream(input).use { tar ->
                while (true) {
                    val entry = tar.nextEntry ?: break
                    if (!entry.isFile) continue
                    val name = entry.name.removePrefix("./")
                    if (!name.startsWith("usr/lib/aarch64-linux-gnu/")) continue
                    val sourceName = name.substringAfterLast('/')
                    val destinationName = wanted[sourceName] ?: continue
                    FileOutputStream(File(outputDir, "$destinationName.installing")).use { out ->
                        tar.copyTo(out)
                    }
                }
            }
        }
        for (destinationName in wanted.values) {
            val installing = File(outputDir, "$destinationName.installing")
            require(installing.isFile) { "Missing $destinationName in libc6 package" }
            val target = File(outputDir, destinationName)
            target.delete()
            check(installing.renameTo(target)) { "Could not place $destinationName" }
        }
    } finally {
        archiveTemp.delete()
    }
}

private fun inferDataArchiveCompression(debFile: File): String? {
    FileInputStream(debFile).use { input ->
        val buffered = BufferedInputStream(input)
        val magic = ByteArray(8)
        if (buffered.read(magic) != 8 || !magic.contentEquals("!<arch>\n".toByteArray())) {
            error("Invalid Debian package")
        }
        val header = ByteArray(AR_HEADER_SIZE)
        while (true) {
            if (!readFullyOrEof(buffered, header)) return null
            val rawName = String(header, 0, 16, Charsets.US_ASCII).trim()
            val name = rawName.removeSuffix("/")
            val size = String(header, 48, 10, Charsets.US_ASCII).trim().toInt()
            if (name.startsWith("data.tar")) {
                return name.substringAfter("data.tar.").takeIf { it.isNotEmpty() }
            }
            skipExactly(buffered, size.toLong() + (size % 2))
        }
    }
}

private fun extractArMemberToFile(debFile: File, destination: File, memberPrefix: String) {
    FileInputStream(debFile).use { input ->
        val buffered = BufferedInputStream(input)
        val magic = ByteArray(8)
        if (buffered.read(magic) != 8 || !magic.contentEquals("!<arch>\n".toByteArray())) {
            error("Invalid Debian package")
        }
        val header = ByteArray(AR_HEADER_SIZE)
        while (true) {
            if (!readFullyOrEof(buffered, header)) error("Missing $memberPrefix in Debian package")
            val name = String(header, 0, 16, Charsets.US_ASCII).trim().removeSuffix("/")
            val size = String(header, 48, 10, Charsets.US_ASCII).trim().toInt()
            if (name.startsWith(memberPrefix)) {
                FileOutputStream(destination).use { out ->
                    var remaining = size.toLong()
                    val buffer = ByteArray(64 * 1024)
                    while (remaining > 0) {
                        val read = buffered.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                        if (read < 0) error("Truncated Debian package member")
                        out.write(buffer, 0, read)
                        remaining -= read
                    }
                }
                return
            }
            skipExactly(buffered, size.toLong() + (size % 2))
        }
    }
}

private fun readFullyOrEof(input: InputStream, buffer: ByteArray): Boolean {
    var offset = 0
    while (offset < buffer.size) {
        val read = input.read(buffer, offset, buffer.size - offset)
        if (read < 0) {
            if (offset == 0) return false
            error("Truncated ar header")
        }
        offset += read
    }
    return true
}

private fun skipExactly(input: InputStream, count: Long) {
    var remaining = count
    while (remaining > 0) {
        val skipped = input.skip(remaining)
        if (skipped <= 0) {
            if (input.read() < 0) return
            remaining--
        } else {
            remaining -= skipped
        }
    }
}
