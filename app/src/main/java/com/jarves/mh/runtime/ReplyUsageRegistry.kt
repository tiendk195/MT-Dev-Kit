package com.jarves.mh.runtime

import com.jarves.mh.model.ApiCallUsage

/**
 * Records per-API-call token usage observed by the local gateways and hands
 * the calls a single reply consumed to the ViewModel. The Anthropic SSE pair
 * (message_start carries the input tokens, message_delta the output total) is
 * aggregated into one call so the numbers are not double-counted.
 */
internal object ReplyUsageRegistry {
    private const val KEEP_MILLIS = 24L * 60L * 60L * 1000L
    private data class Entry(val recordedAt: Long, val call: ApiCallUsage)
    private val entries = mutableListOf<Entry>()
    private var pendingInput: Long? = null
    private var pendingCached: Long = 0L

    fun record(inputTokens: Long, outputTokens: Long, cachedTokens: Long) = synchronized(this) {
        val now = System.currentTimeMillis()
        when {
            // Anthropic message_start: input known, output just started.
            outputTokens in 1..5 && inputTokens > 0L -> {
                pendingInput = inputTokens
                pendingCached = cachedTokens
            }
            // Anthropic message_delta: output cumulative, no input.
            inputTokens == 0L && outputTokens > 0L && pendingInput != null -> {
                entries += Entry(now, ApiCallUsage(entries.size + 1, pendingInput ?: 0L, outputTokens, pendingCached))
                pendingInput = null
                pendingCached = 0L
            }
            else -> entries += Entry(now, ApiCallUsage(entries.size + 1, inputTokens, outputTokens, cachedTokens))
        }
    }

    /** Calls recorded since [sinceMillis], oldest first, sequentially renumbered. */
    fun snapshotSince(sinceMillis: Long): List<ApiCallUsage> = synchronized(this) {
        val cutoff = System.currentTimeMillis() - KEEP_MILLIS
        entries.removeAll { it.recordedAt < cutoff }
        flushPending()
        entries
            .filter { it.recordedAt >= sinceMillis }
            .mapIndexed { index, entry -> entry.call.copy(index = index + 1) }
    }

    private fun flushPending() {
        pendingInput?.let { input ->
            entries += Entry(System.currentTimeMillis(), ApiCallUsage(entries.size + 1, input, 0L, pendingCached))
        }
        pendingInput = null
        pendingCached = 0L
    }
}
