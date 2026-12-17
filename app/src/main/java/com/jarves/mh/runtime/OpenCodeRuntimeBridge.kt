package com.jarves.mh.runtime

import android.content.Context
import androidx.core.content.ContextCompat
import com.jarves.mh.R
import com.jarves.mh.ui.AppStrings
import com.jarves.mh.model.ApiCallUsage
import com.jarves.mh.model.ChatMessage
import com.jarves.mh.model.ChangeItem
import com.jarves.mh.model.ProjectKind
import com.jarves.mh.model.ProviderProfile
import com.jarves.mh.model.RuntimeEvent
import com.jarves.mh.model.ToolRequest
import java.io.File
import java.io.RandomAccessFile
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

internal sealed interface OpenCodeParsedEvent {
    data class Session(val id: String) : OpenCodeParsedEvent
    data class Text(val id: String, val value: String) : OpenCodeParsedEvent
    data class Tool(val id: String, val name: String, val detail: String, val output: String, val completed: Boolean) : OpenCodeParsedEvent
    data class StepUsage(val inputTokens: Long, val outputTokens: Long, val cachedTokens: Long) : OpenCodeParsedEvent
    data class Error(val message: String) : OpenCodeParsedEvent
}

/** Parses `opencode run --format json` NDJSON events. */
internal object OpenCodeEventParser {
    fun parse(line: String): OpenCodeParsedEvent? {
        val root = runCatching { JSONObject(line) }.getOrNull() ?: return null
        val sessionId = root.optString("sessionID").takeIf(String::isNotBlank)
        return when (root.optString("type")) {
            "step_start" -> sessionId?.let(OpenCodeParsedEvent::Session)
            "step_finish" -> {
                val tokens = root.optJSONObject("part")?.optJSONObject("tokens")
                if (tokens != null) {
                    val cache = tokens.optJSONObject("cache")
                    OpenCodeParsedEvent.StepUsage(
                        tokens.optLong("input"),
                        tokens.optLong("output"),
                        (cache?.optLong("read") ?: 0L) + (cache?.optLong("write") ?: 0L),
                    )
                } else {
                    sessionId?.let(OpenCodeParsedEvent::Session)
                }
            }
            "text" -> {
                val part = root.optJSONObject("part") ?: return sessionId?.let(OpenCodeParsedEvent::Session)
                val text = part.optString("text")
                if (text.isEmpty()) null else OpenCodeParsedEvent.Text(
                    part.optString("id").ifBlank { "text" },
                    text,
                )
            }
            "tool_use" -> {
                val part = root.optJSONObject("part") ?: return sessionId?.let(OpenCodeParsedEvent::Session)
                val state = part.optJSONObject("state")
                val status = state?.optString("status").orEmpty()
                val rawName = part.optString("tool").ifBlank { "tool" }
                val name = openCodeToolDisplayName(rawName)
                val detail = openCodeToolDetail(rawName, state)
                OpenCodeParsedEvent.Tool(
                    part.optString("id").ifBlank { "tool-${System.nanoTime()}" },
                    name,
                    detail,
                    openCodeToolOutput(state),
                    completed = status == "completed" || status == "error",
                )
            }
            "error" -> {
                val error = root.optJSONObject("error")
                val message = error?.optString("message").orEmpty()
                val type = error?.optString("type").orEmpty()
                OpenCodeParsedEvent.Error(message.ifBlank { type.ifBlank { "OpenCode error" } })
            }
            else -> sessionId?.let(OpenCodeParsedEvent::Session)
        }
    }
}

private fun openCodeToolDisplayName(name: String): String = when (name.lowercase()) {
    "write" -> "Write"
    "edit", "multiedit", "patch", "apply_patch" -> "Edit"
    "read" -> "Read"
    "glob" -> "Glob"
    "grep" -> "Grep"
    "bash", "shell" -> "Bash"
    "list" -> "List files"
    "webfetch" -> "Fetch"
    else -> name.replace('_', ' ').replaceFirstChar { it.uppercase() }
}

private fun openCodeToolDetail(rawName: String, state: JSONObject?): String {
    val input = state?.optJSONObject("input")
    val preferred = when (rawName.lowercase()) {
        "bash", "shell" -> listOf("command", "description")
        "write", "edit", "multiedit", "patch", "apply_patch", "read" ->
            listOf("path", "filePath", "file", "target_file")
        "glob", "grep" -> listOf("pattern", "query")
        else -> emptyList()
    }
    preferred.forEach { key ->
        input?.optString(key)?.takeIf(String::isNotBlank)?.let { return openCodeRedact(it) }
    }
    state?.optString("title")?.takeIf(String::isNotBlank)?.let { return openCodeRedact(it) }
    return ""
}

private fun openCodeRedact(value: String): String = value
    .replace(Regex("(?i)(api[_-]?key|token|secret|password)(\\s*[=:]\\s*)([^\\s'\"]+)"), "$1$2••••")
    .replace(Regex("(?i)(authorization:\\s*bearer\\s+)[^\\s'\"]+"), "$1••••")
    .replace(Regex("\\s+"), " ")
    .trim()
    .take(500)

private fun openCodeToolOutput(state: JSONObject?): String {
    val raw = state?.optString("output").orEmpty().ifBlank {
        state?.optJSONObject("error")?.optString("message").orEmpty()
    }
    val redacted = raw
        .replace(Regex("(?i)(api[_-]?key|token|secret|password)(\\s*[=:]\\s*)([^\\s'\"]+)"), "$1$2••••")
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        .trim()
    return if (redacted.length <= 6_000) redacted else "…\n" + redacted.takeLast(6_000)
}

private const val OPENCODE_HELLO_TIMEOUT_MILLIS = 90_000L

class OpenCodeRuntimeBridge(
    private val context: Context,
    private val model: () -> String,
    private val conversationId: (String) -> String?,
    private val saveConversationId: (String, String) -> Unit,
) : RuntimeBridge {
    private val installer = RuntimeInstaller(context)
    private val checkpoints = WorkspaceCheckpoints(context.filesDir, context)
    private val eventBus = MutableSharedFlow<RuntimeEvent>(extraBufferCapacity = 64)
    override val events: Flow<RuntimeEvent> = eventBus
    private val finished = ConcurrentHashMap.newKeySet<String>()
    @Volatile private var activeProcess: Process? = null
    @Volatile private var activeSessionId: String? = null
    @Volatile private var userStopRequested = false
    @Volatile private var foregroundResultPosted = false
    @Volatile private var activeProjectSlug = ""
    @Volatile private var taskStartedAtElapsedRealtime = 0L
    @Volatile private var lastForegroundProgressAt = 0L

    fun configureProjectRoot(projectId: String, rootPath: String) = checkpoints.configureProjectRoot(projectId, rootPath)

    suspend fun hello(timeoutMillis: Long = OPENCODE_HELLO_TIMEOUT_MILLIS): String = withContext(Dispatchers.IO) {
        if (!installer.isAgentInstalled(com.jarves.mh.model.AgentKind.OPENCODE)) {
            throw IllegalStateException("OpenCode is not installed.")
        }
        try {
            withTimeout(timeoutMillis) {
                val installed = installer.installedRuntime()
                val probeDir = File(context.cacheDir, "opencode-hello").apply { mkdirs() }
                val outputFile = File(context.cacheDir, "opencode-hello-${System.nanoTime()}.log")
                val process = installer.process(
                    installed.proot,
                    installed.rootfs,
                    probeDir,
                    emptyMap(),
                    openCodeRunCommand(model(), null, "Reply with exactly: ok"),
                    guestWorkspacePath = "/workspace/hello",
                    emulateHardLinks = false,
                    outputFile = outputFile,
                )
                try {
                    runCatching { process.outputStream.close() }
                    var offset = 0L
                    val pending = StringBuilder()
                    var reply: String? = null
                    fun handleLine(line: String) {
                        when (val event = OpenCodeEventParser.parse(line)) {
                            is OpenCodeParsedEvent.Text -> if (reply == null && event.value.isNotBlank()) reply = event.value
                            is OpenCodeParsedEvent.Error -> if (reply == null) reply = openCodeFriendlyError(event.message)
                            else -> Unit
                        }
                    }
                    while (process.isAlive || outputFile.length() > offset) {
                        val available = outputFile.length() - offset
                        if (available <= 0) {
                            delay(100)
                            continue
                        }
                        val bytes = ByteArray(minOf(available, 16L * 1024).toInt())
                        val count = RandomAccessFile(outputFile, "r").use { file ->
                            file.seek(offset)
                            file.read(bytes)
                        }
                        if (count <= 0) continue
                        offset += count
                        pending.append(bytes.decodeToString(0, count))
                        var newline = pending.indexOf("\n")
                        while (newline >= 0) {
                            val line = pending.substring(0, newline).trimEnd('\r')
                            pending.delete(0, newline + 1)
                            handleLine(line)
                            newline = pending.indexOf("\n")
                        }
                    }
                    pending.toString().trim().takeIf(String::isNotEmpty)?.let(::handleLine)
                    val exit = process.waitFor()
                    check(exit == 0) {
                        openCodeFriendlyError(pending.toString().takeLast(1_000).ifBlank { "OpenCode exited with code $exit" })
                    }
                    reply?.trim().takeUnless { it.isNullOrEmpty() } ?: "ok"
                } finally {
                    runCatching { process.destroy() }
                    runCatching { if (process.isAlive) process.destroyForcibly() }
                    runCatching { outputFile.delete() }
                    runCatching { probeDir.deleteRecursively() }
                }
            }
        } catch (e: TimeoutCancellationException) {
            throw IllegalStateException("OpenCode did not answer. Try again.")
        }
    }

    override suspend fun startSession(
        projectId: String,
        projectSlug: String,
        projectKind: ProjectKind,
        prompt: String,
        conversationHistory: List<ChatMessage>,
        provider: ProviderProfile,
        selectedSkill: String?,
    ): String = withContext(Dispatchers.IO + NonCancellable) {
        val sessionId = UUID.randomUUID().toString()
        activeSessionId = sessionId
        userStopRequested = false
        foregroundResultPosted = false
        activeProjectSlug = projectSlug
        taskStartedAtElapsedRealtime = android.os.SystemClock.elapsedRealtime()
        lastForegroundProgressAt = 0L
        finished.remove(sessionId)
        eventBus.emit(RuntimeEvent.SessionStarted(sessionId))
        if (!installer.isAgentInstalled(com.jarves.mh.model.AgentKind.OPENCODE)) {
            emitFailure(sessionId, "OpenCode is not installed. Open Settings → Coding agent to install it.")
            return@withContext sessionId
        }

        var skillSession: AgentSkillSession? = null
        runCatching {
            RuntimeTaskController.stopAction = {
                userStopRequested = true
                activeProcess?.destroy()
            }
            startForegroundRuntime(projectSlug)
            pushForegroundProgress(R.string.rt_bridge_starting, "OpenCode")
            val installed = installer.installedRuntime()
            val workspace = checkpoints.ensureWorkspace(projectId)
            checkpoints.createCheckpoint(projectId, workspace)
            val before = checkpoints.snapshot(workspace)
            val guestWorkspace = "/workspace/$projectSlug"
            skillSession = AgentSkillSession.prepare(context, installed, com.jarves.mh.model.AgentKind.OPENCODE,
                projectId, workspace, guestWorkspace, selectedSkill)
            val selectedPrompt = skillSession?.prompt(prompt, selectedSkill) ?: prompt
            val command = openCodeRunCommand(
                model(),
                conversationId(projectId),
                openCodeWorkspacePrompt(projectSlug, selectedPrompt),
            )
            val process = installer.process(
                installed.proot,
                installed.rootfs,
                workspace,
                emptyMap(),
                command,
                guestWorkspacePath = guestWorkspace,
                extraBinds = skillSession?.binds.orEmpty(),
                emulateHardLinks = false,
            )
            activeProcess = process
            if (userStopRequested) process.destroy()
            runCatching { process.outputStream.close() }

            val native = process as? NativeSpawnProcess ?: error("Unsupported OpenCode process")
            var offset = 0L
            val pending = StringBuilder()
            val textById = mutableMapOf<String, String>()
            val activeTools = mutableSetOf<String>()
            var activeToolName: String? = null
            var activeToolDetail = ""
            var activeToolStartedAtMillis = 0L
            var lastToolProgressAtMillis = 0L
            val usageCalls = mutableListOf<ApiCallUsage>()
            var usageInputTokens = 0L
            var usageOutputTokens = 0L
            var usageCachedTokens = 0L
            var errorMessage: String? = null

            suspend fun handleLine(line: String) {
                runCatching { JSONObject(line).optString("sessionID") }
                    .getOrNull()
                    ?.takeIf(String::isNotBlank)
                    ?.let { saveConversationId(projectId, it) }
                val parsed = OpenCodeEventParser.parse(line) ?: return
                if (parsed is OpenCodeParsedEvent.Session) return
                when (parsed) {
                    is OpenCodeParsedEvent.Text -> {
                        val previous = textById[parsed.id].orEmpty()
                        val delta = when {
                            previous.isEmpty() -> parsed.value
                            parsed.value.startsWith(previous) -> parsed.value.removePrefix(previous)
                            else -> parsed.value
                        }
                        textById[parsed.id] = parsed.value
                        if (delta.isEmpty()) return
                        pushForegroundProgress(R.string.rt_bridge_working, "OpenCode")
                        eventBus.emit(RuntimeEvent.AssistantDelta(sessionId, delta))
                    }
                    is OpenCodeParsedEvent.Tool -> {
                        if (!parsed.completed) {
                            activeTools += parsed.id
                            activeToolName = parsed.name
                            activeToolDetail = parsed.detail
                            activeToolStartedAtMillis = System.currentTimeMillis()
                            lastToolProgressAtMillis = activeToolStartedAtMillis
                            pushForegroundProgress(
                                AppStrings.get(context, R.string.rt_bridge_running_tool, parsed.name, parsed.detail),
                            )
                            eventBus.emit(RuntimeEvent.ToolStarted(sessionId, parsed.name, parsed.detail))
                        } else {
                            if (parsed.id !in activeTools) {
                                eventBus.emit(RuntimeEvent.ToolStarted(sessionId, parsed.name, parsed.detail))
                            }
                            activeTools -= parsed.id
                            if (activeToolName == parsed.name) activeToolName = null
                            pushForegroundProgress(R.string.rt_bridge_working, "OpenCode")
                            eventBus.emit(RuntimeEvent.ToolCompleted(sessionId, parsed.name, parsed.output.ifBlank { parsed.detail }))
                        }
                    }
                    is OpenCodeParsedEvent.StepUsage -> {
                        usageCalls += ApiCallUsage(usageCalls.size + 1, parsed.inputTokens, parsed.outputTokens, parsed.cachedTokens)
                        usageInputTokens += parsed.inputTokens
                        usageOutputTokens += parsed.outputTokens
                        usageCachedTokens += parsed.cachedTokens
                    }
                    is OpenCodeParsedEvent.Error -> {
                        val friendly = openCodeFriendlyError(parsed.message)
                        errorMessage = friendly
                        eventBus.emit(RuntimeEvent.RuntimeLog(sessionId, "OpenCode", friendly))
                    }
                    is OpenCodeParsedEvent.Session -> Unit
                }
            }

            outputLoop@ while (process.isAlive || native.outputFile.length() > offset) {
                val available = native.outputFile.length() - offset
                if (available <= 0) {
                    val now = System.currentTimeMillis()
                    pushForegroundProgress(
                        activeToolName?.let { name ->
                            AppStrings.get(context, R.string.rt_bridge_running_tool, name, activeToolDetail)
                        } ?: AppStrings.get(context, R.string.rt_bridge_working, "OpenCode"),
                    )
                    if (activeToolName == "Bash" && activeToolDetail.contains("gradle", ignoreCase = true) &&
                        now - activeToolStartedAtMillis >= 10_000L && now - lastToolProgressAtMillis >= 10_000L
                    ) {
                        lastToolProgressAtMillis = now
                        eventBus.emit(
                            RuntimeEvent.ToolProgress(
                                sessionId,
                                "Bash",
                                antigravityGradleProgress(activeToolDetail, now - activeToolStartedAtMillis),
                            ),
                        )
                    }
                    delay(50)
                    continue
                }
                val bytes = ByteArray(minOf(available, 16L * 1024).toInt())
                val count = RandomAccessFile(native.outputFile, "r").use { file ->
                    file.seek(offset)
                    file.read(bytes)
                }
                if (count <= 0) continue
                offset += count
                pending.append(bytes.decodeToString(0, count))
                var newline = pending.indexOf("\n")
                while (newline >= 0) {
                    val line = pending.substring(0, newline).trimEnd('\r')
                    pending.delete(0, newline + 1)
                    handleLine(line)
                    newline = pending.indexOf("\n")
                }
            }
            pending.toString().trim().takeIf(String::isNotEmpty)?.let { handleLine(it) }
            val exit = process.waitFor()
            if (exit != 0) {
                throw OpenCodeSessionException(
                    errorMessage
                        ?: openCodeFriendlyError(pending.toString().takeLast(1_000).ifBlank { "OpenCode exited with code $exit" }),
                )
            }

            val paths = checkpoints.changedFiles(workspace, before)
            checkpoints.saveChangedPaths(projectId, paths)
            if (paths.isNotEmpty()) {
                eventBus.emit(RuntimeEvent.FilesChanged(sessionId, checkpoints.buildChangeDetails(projectId, workspace, paths)))
            }
            if (usageCalls.isNotEmpty()) {
                eventBus.emit(
                    RuntimeEvent.ReplyUsage(
                        sessionId,
                        usageInputTokens,
                        usageOutputTokens,
                        usageCachedTokens,
                        0L,
                        model(),
                        usageCalls.toList(),
                    ),
                )
            }
            emitCompleted(sessionId)
            finishForegroundRuntime(true, projectSlug, AppStrings.get(context, R.string.rt_bridge_finished_in, "OpenCode", projectSlug))
        }.onFailure {
            val message = if (userStopRequested) "Stopped by user" else openCodeFriendlyError(it.message.orEmpty())
            emitFailure(sessionId, message)
            if (userStopRequested) cancelForegroundRuntime()
            else finishForegroundRuntime(false, projectSlug, message)
        }
        skillSession?.close()
        activeProcess = null
        activeSessionId = null
        activeProjectSlug = ""
        taskStartedAtElapsedRealtime = 0L
        RuntimeTaskController.stopAction = null
        sessionId
    }

    override suspend fun respondToApproval(request: ToolRequest, approved: Boolean) {
        // OpenCode is launched with --auto, so no interactive approval reaches the app.
    }

    override suspend fun stopSession(sessionId: String) {
        if (activeSessionId == sessionId) {
            userStopRequested = true
            activeProcess?.destroy()
            emitFailure(sessionId, "Stopped by user")
        }
    }

    override suspend fun stopActiveSession() = activeSessionId?.let { stopSession(it) } ?: Unit

    override suspend fun undoLastChanges(projectId: String): Boolean = withContext(Dispatchers.IO) {
        val checkpoint = checkpoints.checkpointDir(projectId)
        val backup = File(checkpoint, "project")
        val paths = checkpoints.readChangedPaths(projectId)
        if (!backup.isDirectory || paths.isEmpty()) return@withContext false
        val workspace = checkpoints.ensureWorkspace(projectId)
        paths.forEach { restore(workspace, backup, it) }
        checkpoint.deleteRecursively()
        true
    }

    override suspend fun acceptLastChanges(projectId: String): Unit = withContext(Dispatchers.IO) {
        checkpoints.checkpointDir(projectId).deleteRecursively()
        Unit
    }

    override suspend fun loadPendingChanges(projectId: String): List<ChangeItem> = withContext(Dispatchers.IO) {
        val paths = checkpoints.readChangedPaths(projectId)
        if (paths.isEmpty()) emptyList() else checkpoints.buildChangeDetails(projectId, checkpoints.ensureWorkspace(projectId), paths)
    }

    override suspend fun undoFileChange(projectId: String, path: String): Boolean = withContext(Dispatchers.IO) {
        if (path !in checkpoints.readChangedPaths(projectId)) return@withContext false
        restore(checkpoints.ensureWorkspace(projectId), File(checkpoints.checkpointDir(projectId), "project"), path)
        checkpoints.removeChangedPath(projectId, path)
        true
    }

    override suspend fun acceptFileChange(projectId: String, path: String): Boolean = withContext(Dispatchers.IO) {
        if (path !in checkpoints.readChangedPaths(projectId)) return@withContext false
        val workspace = checkpoints.ensureWorkspace(projectId)
        val backup = File(checkpoints.checkpointDir(projectId), "project")
        val current = checkpoints.safeWorkspaceFile(workspace, path)
        val baseline = checkpoints.safeWorkspaceFile(backup, path)
        if (current.isFile) {
            baseline.parentFile?.mkdirs()
            current.copyTo(baseline, overwrite = true)
        } else baseline.delete()
        checkpoints.removeChangedPath(projectId, path)
        true
    }

    private fun restore(workspace: File, backup: File, path: String) {
        val target = checkpoints.safeWorkspaceFile(workspace, path)
        val original = checkpoints.safeWorkspaceFile(backup, path)
        if (original.isFile) {
            target.parentFile?.mkdirs()
            original.copyTo(target, overwrite = true)
        } else target.delete()
    }

    private suspend fun emitCompleted(sessionId: String) {
        if (finished.add(sessionId)) eventBus.emit(RuntimeEvent.SessionCompleted(sessionId))
    }

    private suspend fun emitFailure(sessionId: String, reason: String) {
        if (finished.add(sessionId)) eventBus.emit(RuntimeEvent.SessionFailed(sessionId, reason))
    }

    private fun startForegroundRuntime(projectName: String) {
        ContextCompat.startForegroundService(
            context,
            android.content.Intent(context, RuntimeExecutionService::class.java)
                .setAction(RuntimeExecutionService.ACTION_START)
                .putExtra(RuntimeExecutionService.EXTRA_PROJECT_NAME, projectName),
        )
    }

    private fun pushForegroundProgress(@androidx.annotation.StringRes id: Int, vararg args: Any) {
        pushForegroundProgress(AppStrings.get(context, id, *args))
    }

    private fun pushForegroundProgress(detailRaw: String) {
        if (activeSessionId == null) return
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastForegroundProgressAt < FOREGROUND_PROGRESS_MIN_INTERVAL_MS) return
        lastForegroundProgressAt = now
        val detail = detailRaw.replace(Regex("\\s+"), " ").trim().take(110)
        val elapsed = (now - taskStartedAtElapsedRealtime).coerceAtLeast(0L) / 1_000L
        val minutes = elapsed / 60L
        val seconds = elapsed % 60L
        runCatching {
            context.startService(
                android.content.Intent(context, RuntimeExecutionService::class.java)
                    .setAction(RuntimeExecutionService.ACTION_PROGRESS)
                    .putExtra(RuntimeExecutionService.EXTRA_PROJECT_NAME, activeProjectSlug)
                    .putExtra(RuntimeExecutionService.EXTRA_DETAIL, "$detail · $minutes:${seconds.toString().padStart(2, '0')}"),
            )
        }
    }

    private fun finishForegroundRuntime(completed: Boolean, projectName: String, detail: String) {
        if (foregroundResultPosted) return
        foregroundResultPosted = true
        runCatching {
            context.startService(
                android.content.Intent(context, RuntimeExecutionService::class.java)
                    .setAction(if (completed) RuntimeExecutionService.ACTION_COMPLETE else RuntimeExecutionService.ACTION_FAILED)
                    .putExtra(RuntimeExecutionService.EXTRA_PROJECT_NAME, projectName)
                    .putExtra(RuntimeExecutionService.EXTRA_DETAIL, detail),
            )
        }.onFailure { context.stopService(android.content.Intent(context, RuntimeExecutionService::class.java)) }
    }

    private fun cancelForegroundRuntime() {
        if (foregroundResultPosted) return
        foregroundResultPosted = true
        runCatching {
            context.startService(
                android.content.Intent(context, RuntimeExecutionService::class.java)
                    .setAction(RuntimeExecutionService.ACTION_CANCELLED),
            )
        }.onFailure { context.stopService(android.content.Intent(context, RuntimeExecutionService::class.java)) }
    }

    private companion object {
        const val FOREGROUND_PROGRESS_MIN_INTERVAL_MS = 10_000L
    }
}

private class OpenCodeSessionException(message: String) : IllegalStateException(message)

internal fun openCodeFriendlyError(raw: String): String {
    val value = raw.replace(Regex("\\s+"), " ").trim()
    if (value.isBlank()) return "OpenCode could not complete the task."
    val lower = value.lowercase()
    return when {
        lower.contains("free usage limit") || lower.contains("free-limit") || lower.contains("http 429") || lower.contains("status 429") ->
            "Free model limit reached. Wait a while, switch to another model, or connect a provider."
        listOf("fetch failed", "network", "econnrefused", "enotfound", "getaddrinfo", "socket", "tls", "certificate", "timed out", "timeout").any { lower.contains(it) } ->
            "OpenCode could not reach its service. Check your internet connection, then try again."
        lower.contains("model") && (lower.contains("not found") || lower.contains("invalid") || lower.contains("unknown") || lower.contains("unavailable")) ->
            "The selected OpenCode model is unavailable. Refresh models in Settings."
        lower.contains("unauthorized") || lower.contains("http 401") || lower.contains("http 403") ->
            "OpenCode rejected the request. Refresh models or reinstall OpenCode in Settings."
        value.startsWith("OpenCode exited with code") -> value.take(500)
        else -> value.take(500)
    }
}

internal fun openCodeRunCommand(model: String, sessionId: String?, prompt: String): List<String> = buildList {
    add(RuntimeInstaller.OPENCODE_GUEST_PATH)
    addAll(listOf("run", "--standalone", "--format", "json", "--auto"))
    addAll(listOf("--model", model.ifBlank { DEFAULT_OPENCODE_MODEL }))
    sessionId?.takeIf(String::isNotBlank)?.let {
        addAll(listOf("--session", it))
    }
    add(prompt)
}

internal fun openCodeWorkspacePrompt(projectSlug: String, prompt: String): String = """
    <pocketdev_workspace>
    The active project workspace is /workspace/$projectSlug. Create, edit, read, run, and build project files only inside this directory.
    </pocketdev_workspace>

    $prompt
""".trimIndent()
