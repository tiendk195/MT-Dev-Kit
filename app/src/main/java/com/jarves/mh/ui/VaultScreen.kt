package com.jarves.mh.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarves.mh.R
import com.jarves.mh.vault.VaultEntry
import com.jarves.mh.vault.VaultSession
import com.jarves.mh.vault.VaultStore
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val VAULT_KINDS = listOf("password", "api_key", "totp", "note")

private fun vaultKindLabelRes(kind: String): Int = when (kind) {
    "api_key" -> R.string.vault_kind_api_key
    "totp" -> R.string.vault_kind_totp
    "note" -> R.string.vault_kind_note
    else -> R.string.vault_kind_password
}

/**
 * Private Space: an encrypted vault (passwords, API keys, 2FA codes, notes) stored
 * in app-private files the guest runtime and its agents can never reach. Unlocked
 * with a master password; the key lives in memory only while this screen is open.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember { VaultStore(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var session by remember { mutableStateOf<VaultSession?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<VaultEntry?>(null) }
    var creating by remember { mutableStateOf(false) }
    var revealedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val clipboard = LocalClipboardManager.current

    DisposableEffect(Unit) {
        onDispose { session?.lock() }
    }

    fun runVault(block: () -> VaultSession, onSuccess: (VaultSession) -> Unit, failText: String) {
        busy = true
        error = null
        scope.launch {
            val result = runCatching { withContext(Dispatchers.IO) { block() } }
            withContext(Dispatchers.Main) {
                busy = false
                result.onSuccess(onSuccess).onFailure { error = failText }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.vault_title), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(android.R.string.cancel))
                    }
                },
                actions = {
                    if (session != null) {
                        IconButton(
                            onClick = {
                                session?.lock()
                                session = null
                                password = ""
                                revealedIds = emptySet()
                            },
                            enabled = !busy,
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = stringResource(R.string.vault_lock_now))
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        floatingActionButton = {
            if (session != null) {
                FloatingActionButton(onClick = { editing = null; creating = true }) {
                    Icon(Icons.Default.Add, contentDescription = stringResource(R.string.vault_add))
                }
            }
        },
    ) { padding ->
        val active = session
        if (active == null) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 20.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Spacer(Modifier.height(24.dp))
                Icon(
                    Icons.Default.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(12.dp))
                if (store.exists) {
                    Text(stringResource(R.string.vault_unlock_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(R.string.vault_unlock_body),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                    Spacer(Modifier.height(20.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text(stringResource(R.string.vault_password)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    error?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = {
                            runVault(
                                block = { store.unlock(password) },
                                onSuccess = { unlocked ->
                                    session = unlocked
                                    password = ""
                                },
                                failText = context.getString(R.string.vault_wrong_password),
                            )
                        },
                        enabled = !busy && password.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.vault_unlock))
                    }
                } else {
                    Text(stringResource(R.string.vault_setup_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(R.string.vault_setup_body),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                    Spacer(Modifier.height(20.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text(stringResource(R.string.vault_password)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = confirm,
                        onValueChange = { confirm = it },
                        label = { Text(stringResource(R.string.vault_confirm_password)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    error?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = {
                            when {
                                password.length < 6 -> error = context.getString(R.string.vault_password_short)
                                password != confirm -> error = context.getString(R.string.vault_password_mismatch)
                                else -> runVault(
                                    block = { store.create(password) },
                                    onSuccess = { created ->
                                        session = created
                                        password = ""
                                        confirm = ""
                                    },
                                    failText = context.getString(R.string.vault_wrong_password),
                                )
                            }
                        },
                        enabled = !busy && password.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.vault_create))
                    }
                }
            }
        } else {
            VaultEntriesContent(
                session = active,
                revealedIds = revealedIds,
                onToggleReveal = { id ->
                    revealedIds = if (id in revealedIds) revealedIds - id else revealedIds + id
                },
                onCopy = { secret ->
                    clipboard.setText(AnnotatedString(secret))
                    scope.launch {
                        delay(30_000)
                        if (clipboard.getText()?.text == secret) clipboard.setText(AnnotatedString(""))
                    }
                },
                onEdit = { editing = it },
                onDelete = { entry -> scope.launch(Dispatchers.IO) { active.delete(entry.id) } },
                onChangePassword = { newPassword ->
                    scope.launch(Dispatchers.IO) { active.changePassword(newPassword) }
                },
                onAdd = {
                    editing = null
                    creating = true
                },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            )
        }

        if (creating || editing != null) {
            VaultEntryDialog(
                initial = editing,
                onDismiss = {
                    creating = false
                    editing = null
                },
                onSave = { entry ->
                    scope.launch(Dispatchers.IO) { active?.upsert(entry) }
                    creating = false
                    editing = null
                },
                onDelete = editing?.let { entry ->
                    {
                        scope.launch(Dispatchers.IO) { active?.delete(entry.id) }
                        editing = null
                    }
                },
            )
        }
    }
}

@Composable
private fun VaultEntriesContent(
    session: VaultSession,
    revealedIds: Set<String>,
    onToggleReveal: (String) -> Unit,
    onCopy: (String) -> Unit,
    onEdit: (VaultEntry) -> Unit,
    onDelete: (VaultEntry) -> Unit,
    onChangePassword: (String) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showChangePassword by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<VaultEntry?>(null) }
    val entries = session.entries
    LazyColumn(modifier, contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
        item {
            Text(
                stringResource(R.string.vault_subtitle),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
            )
            Spacer(Modifier.height(8.dp))
            Row {
                OutlinedButton(onClick = onAdd) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.vault_add))
                }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { showChangePassword = true }) {
                    Text(stringResource(R.string.vault_change_password))
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        if (entries.isEmpty()) {
            item {
                Text(
                    stringResource(R.string.vault_empty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            }
        }
        items(entries, key = { it.id }) { entry ->
            val revealed = entry.id in revealedIds
            androidx.compose.material3.Surface(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(entry.title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                stringResource(vaultKindLabelRes(entry.kind)),
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                        IconButton(onClick = { onToggleReveal(entry.id) }, modifier = Modifier.size(36.dp)) {
                            Icon(
                                if (revealed) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { onCopy(entry.secret) }, modifier = Modifier.size(36.dp)) {
                            Icon(
                                Icons.Default.ContentCopy,
                                contentDescription = stringResource(R.string.vault_copy),
                                modifier = Modifier.size(17.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { onEdit(entry) }, modifier = Modifier.size(36.dp)) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = stringResource(R.string.vault_edit),
                                modifier = Modifier.size(17.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { deleteTarget = entry }, modifier = Modifier.size(36.dp)) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = stringResource(R.string.vault_delete),
                                modifier = Modifier.size(17.dp),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (revealed) entry.secret else "••••••••",
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = if (revealed) Int.MAX_VALUE else 1,
                    )
                    if (entry.note.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(entry.note, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
    if (showChangePassword) {
        VaultChangePasswordDialog(
            onDismiss = { showChangePassword = false },
            onConfirm = { newPassword ->
                onChangePassword(newPassword)
                showChangePassword = false
            },
        )
    }
    deleteTarget?.let { entry ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.vault_delete_title, entry.title)) },
            text = { Text(stringResource(R.string.vault_delete_body)) },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(entry)
                    deleteTarget = null
                }) {
                    Text(stringResource(R.string.vault_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun VaultChangePasswordDialog(onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    val context = LocalContext.current
    var newPassword by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.vault_change_password)) },
        text = {
            Column {
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it },
                    label = { Text(stringResource(R.string.vault_new_password)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { confirm = it },
                    label = { Text(stringResource(R.string.vault_confirm_password)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    newPassword.length < 6 -> error = context.getString(R.string.vault_password_short)
                    newPassword != confirm -> error = context.getString(R.string.vault_password_mismatch)
                    else -> onConfirm(newPassword)
                }
            }) {
                Text(stringResource(android.R.string.ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
        },
    )
}

@Composable
private fun VaultEntryDialog(
    initial: VaultEntry?,
    onDismiss: () -> Unit,
    onSave: (VaultEntry) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var title by remember(initial?.id) { mutableStateOf(initial?.title.orEmpty()) }
    var kind by remember(initial?.id) { mutableStateOf(initial?.kind ?: "password") }
    var secret by remember(initial?.id) { mutableStateOf(initial?.secret.orEmpty()) }
    var note by remember(initial?.id) { mutableStateOf(initial?.note.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(if (initial == null) R.string.vault_add else R.string.vault_edit))
        },
        text = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.vault_entry_title)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VAULT_KINDS.forEach { candidate ->
                        FilterChip(
                            selected = kind == candidate,
                            onClick = { kind = candidate },
                            label = { Text(stringResource(vaultKindLabelRes(candidate))) },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = secret,
                    onValueChange = { secret = it },
                    label = { Text(stringResource(R.string.vault_entry_secret)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.vault_entry_note)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val now = System.currentTimeMillis()
                    onSave(
                        VaultEntry(
                            id = initial?.id ?: UUID.randomUUID().toString(),
                            title = title.trim(),
                            kind = kind,
                            secret = secret,
                            note = note.trim(),
                            createdAt = initial?.createdAt ?: now,
                            updatedAt = now,
                        ),
                    )
                },
                enabled = title.isNotBlank() && secret.isNotBlank(),
            ) {
                Text(stringResource(android.R.string.ok))
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text(stringResource(R.string.vault_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
            }
        },
    )
}
