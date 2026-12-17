package com.jarves.mh.ui

import android.content.Intent
import android.os.StatFs
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarves.mh.BuildConfig
import com.jarves.mh.R
import com.jarves.mh.model.AgentKind
import com.jarves.mh.runtime.RuntimeInstaller
import java.io.File
import java.io.RandomAccessFile
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Masks secrets in log text before it is shown or shared: credential assignments,
 * bearer tokens, common API key shapes, e-mail addresses and IP addresses.
 */
internal fun redactLogText(text: String): String = text
    .replace(Regex("(?i)(bearer\\s+)[^\\s'\"]+"), "$1•••")
    .replace(Regex("(?i)(api[_-]?key|token|secret|password|authorization)(\\s*[=:]\\s*)([^\\s'\"]+)"), "$1$2•••")
    .replace(Regex("\\b(sk|ghp|github_pat)_[A-Za-z0-9_\\-]{8,}"), "•••")
    .replace(Regex("[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}"), "•••@•••")
    .replace(Regex("\\b\\d{1,3}(\\.\\d{1,3}){3}(:\\d+)?\\b"), "•••")

private data class TroubleshootChecks(
    val coreInstalled: Boolean,
    val agentVersions: Map<AgentKind, String?>,
    val gitHubCliInstalled: Boolean,
    val freeStorageBytes: Long,
)

private fun readTailText(file: File, maxBytes: Int = 512 * 1024): String {
    if (!file.isFile) return ""
    val length = file.length()
    val start = (length - maxBytes).coerceAtLeast(0L)
    val bytes = ByteArray((length - start).toInt())
    RandomAccessFile(file, "r").use { raf ->
        raf.seek(start)
        raf.readFully(bytes)
    }
    return bytes.toString(Charsets.UTF_8)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TroubleshootScreen(
    state: AppUiState,
    onRefreshDiagnostics: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var checks by remember { mutableStateOf<TroubleshootChecks?>(null) }
    var logFiles by remember { mutableStateOf<List<File>>(emptyList()) }
    var selectedLog by remember { mutableStateOf<File?>(null) }
    var logText by remember { mutableStateOf("") }
    var logFilter by remember { mutableStateOf("") }

    fun loadChecks() {
        val installer = RuntimeInstaller(context.applicationContext)
        val versions = installer.installedAgentVersions()
        checks = TroubleshootChecks(
            coreInstalled = installer.isInstalled(),
            agentVersions = AgentKind.entries.associateWith { versions[it] },
            gitHubCliInstalled = installer.isGitHubCliInstalled(),
            freeStorageBytes = runCatching { StatFs(context.filesDir.path).availableBytes }.getOrDefault(0L),
        )
        logFiles = context.cacheDir.listFiles().orEmpty()
            .filter { it.isFile && it.name.startsWith("runtime-output-") && it.name.endsWith(".log") }
            .sortedByDescending { it.lastModified() }
            .take(20)
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { loadChecks() }
        onRefreshDiagnostics()
    }

    LaunchedEffect(selectedLog) {
        val file = selectedLog
        logText = if (file == null) "" else withContext(Dispatchers.IO) { readTailText(file) }
    }

    val filteredLines = remember(logText, logFilter) {
        val lines = logText.lines()
        val filtered = if (logFilter.isBlank()) lines else lines.filter { it.contains(logFilter, ignoreCase = true) }
        filtered.takeLast(800)
    }
    val logScroll = rememberScrollState()
    LaunchedEffect(filteredLines.size) {
        logScroll.scrollTo(logScroll.maxValue)
    }

    fun shareText(subject: String, body: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, redactLogText(body))
        }
        context.startActivity(Intent.createChooser(intent, subject))
    }

    fun shareReport() {
        val report = buildString {
            appendLine("MT Dev Kit ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}, ${BuildConfig.APP_VARIANT})")
            appendLine("Android ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT}) · ${android.os.Build.MODEL}")
            checks?.let { snapshot ->
                appendLine("Core runtime: ${if (snapshot.coreInstalled) "installed" else "MISSING"}")
                snapshot.agentVersions.forEach { (kind, version) ->
                    appendLine("${kind.title}: ${version ?: "not installed"}")
                }
                appendLine("GitHub CLI: ${if (snapshot.gitHubCliInstalled) "installed" else "not installed"}")
                appendLine("Free storage: ${Formatter.formatShortFileSize(context, snapshot.freeStorageBytes)}")
            }
            val diagnostics = state.diagnostics
            appendLine("App PSS: ${Formatter.formatShortFileSize(context, diagnostics.appPssBytes)}")
            appendLine("Java heap: ${Formatter.formatShortFileSize(context, diagnostics.javaHeapBytes)} / ${Formatter.formatShortFileSize(context, diagnostics.javaHeapMaxBytes)}")
            appendLine("Active processes: ${diagnostics.activeProcesses.joinToString(", ").ifBlank { "none" }}")
            appendLine("Runtime cache: ${Formatter.formatShortFileSize(context, diagnostics.runtimeCacheBytes)}")
            diagnostics.recentExit?.let { appendLine("Recent exit: $it") }
        }
        shareText(context.getString(R.string.ts_title), report)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.ts_title), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(android.R.string.cancel))
                    }
                },
                actions = {
                    IconButton(onClick = { shareReport() }) {
                        Icon(Icons.Default.Share, contentDescription = stringResource(R.string.ts_share_report))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                stringResource(R.string.ts_subtitle),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
            )
            Spacer(Modifier.height(12.dp))

            TroubleshootCard {
                val snapshot = checks
                CheckRow(
                    label = stringResource(R.string.ts_core_runtime),
                    value = if (snapshot?.coreInstalled == true) stringResource(R.string.ts_installed) else stringResource(R.string.ts_not_installed),
                    ok = snapshot?.coreInstalled == true,
                )
                AgentKind.entries.forEach { kind ->
                    val version = snapshot?.agentVersions?.get(kind)
                    CheckRow(
                        label = kind.localizedTitle(),
                        value = version?.let { "v$it" } ?: stringResource(R.string.ts_not_installed),
                        ok = version != null,
                    )
                }
                CheckRow(
                    label = "GitHub CLI",
                    value = if (snapshot?.gitHubCliInstalled == true) stringResource(R.string.ts_installed) else stringResource(R.string.ts_not_installed),
                    ok = snapshot?.gitHubCliInstalled == true,
                )
                CheckRow(
                    label = stringResource(R.string.ts_storage_free),
                    value = Formatter.formatShortFileSize(context, snapshot?.freeStorageBytes ?: 0L),
                    ok = (snapshot?.freeStorageBytes ?: 0L) > 512L * 1024 * 1024,
                )
            }

            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.ts_diagnostics),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onRefreshDiagnostics, enabled = !state.diagnostics.loading) {
                    Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.ts_refresh))
                }
            }
            val diagnostics = state.diagnostics
            TroubleshootCard {
                CheckRow(
                    label = "PSS",
                    value = Formatter.formatShortFileSize(context, diagnostics.appPssBytes),
                    ok = true,
                )
                CheckRow(
                    label = "Java heap",
                    value = "${Formatter.formatShortFileSize(context, diagnostics.javaHeapBytes)} / ${Formatter.formatShortFileSize(context, diagnostics.javaHeapMaxBytes)}",
                    ok = true,
                )
                CheckRow(
                    label = stringResource(R.string.ts_processes),
                    value = diagnostics.activeProcesses.joinToString(", ").ifBlank { "—" },
                    ok = true,
                )
                CheckRow(
                    label = stringResource(R.string.ts_runtime_cache),
                    value = Formatter.formatShortFileSize(context, diagnostics.runtimeCacheBytes),
                    ok = true,
                )
                diagnostics.recentExit?.let { exit ->
                    CheckRow(label = stringResource(R.string.ts_recent_exit), value = exit, ok = false)
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(
                stringResource(R.string.ts_logs),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(8.dp))
            if (logFiles.isEmpty()) {
                Text(
                    stringResource(R.string.ts_no_logs),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                )
            } else {
                TroubleshootCard {
                    logFiles.forEach { file ->
                        val stamp = remember(file.absolutePath, file.lastModified()) {
                            DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(file.lastModified()))
                        }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { selectedLog = file }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    file.name,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (selectedLog == file) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    "$stamp · ${Formatter.formatShortFileSize(context, file.length())}",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontFamily = FontFamily.Monospace,
                                )
                            }
                        }
                    }
                }
            }

            if (selectedLog != null) {
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = logFilter,
                    onValueChange = { logFilter = it },
                    label = { Text(stringResource(R.string.ts_log_filter)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        Modifier
                            .heightIn(max = 320.dp)
                            .verticalScroll(logScroll)
                            .padding(10.dp),
                    ) {
                        Text(
                            text = redactLogText(filteredLines.joinToString("\n")),
                            fontSize = 10.5.sp,
                            lineHeight = 15.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        shareText(
                            selectedLog?.name.orEmpty(),
                            filteredLines.joinToString("\n"),
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.ts_share_log))
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun TroubleshootCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) { content() }
    }
}

@Composable
private fun CheckRow(label: String, value: String, ok: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(
            value,
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(8.dp))
        androidx.compose.foundation.layout.Box(
            Modifier
                .size(8.dp)
                .background(
                    if (ok) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                    CircleShape,
                ),
        )
    }
}
