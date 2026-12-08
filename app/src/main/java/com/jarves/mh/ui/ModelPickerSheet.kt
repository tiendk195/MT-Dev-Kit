package com.jarves.mh.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarves.mh.R
import com.jarves.mh.model.ProviderKind
import com.jarves.mh.ui.design.MTChip
import kotlinx.coroutines.launch

/** One provider row offered by the in-chat model switcher. */
data class ModelPickerProvider(
    val kind: ProviderKind?,
    val label: String,
    val hasKey: Boolean,
    val defaultModel: String,
)

/**
 * Bottom sheet to switch model (and provider) inside a chat, for every agent.
 * Models are discovered lazily per provider; a manual entry field covers
 * providers whose model names are not discoverable.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelPickerSheet(
    currentKind: ProviderKind?,
    currentModel: String,
    providers: List<ModelPickerProvider>,
    agentLabel: String,
    onDiscover: suspend (ProviderKind?) -> List<String>,
    onSelect: (ProviderKind?, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var selectedProvider by remember { mutableStateOf(currentKind) }
    var manualModel by remember { mutableStateOf("") }
    val modelsByProvider = remember { mutableStateMapOf<ProviderKind?, List<String>>() }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun load(kind: ProviderKind?) {
        if (loading) return
        loading = true
        scope.launch {
            modelsByProvider[kind] = runCatching { onDiscover(kind) }.getOrDefault(emptyList())
            loading = false
        }
    }

    // Discover the active provider first; other providers load when selected.
    LaunchedEffect(currentKind) { load(currentKind) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.mp_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        stringResource(R.string.mp_subtitle, agentLabel),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                    )
                }
                IconButton(onClick = { load(selectedProvider) }) {
                    Icon(Icons.Default.Refresh, stringResource(R.string.mp_refresh), tint = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.mp_search), fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Default.Search, null, Modifier.size(18.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(8.dp),
            )
            Spacer(Modifier.height(10.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                providers.forEach { provider ->
                    MTChip(
                        label = provider.label,
                        selected = provider.kind == selectedProvider,
                        onClick = {
                            selectedProvider = provider.kind
                            if (!modelsByProvider.containsKey(provider.kind)) load(provider.kind)
                        },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            val provider = providers.firstOrNull { it.kind == selectedProvider }
            if (provider != null && !provider.hasKey) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        stringResource(R.string.mp_no_key),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(10.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
            val models = (modelsByProvider[selectedProvider].orEmpty() + providers.firstOrNull { it.kind == selectedProvider }?.defaultModel)
                .distinct()
                .filter { query.isBlank() || it.contains(query, ignoreCase = true) || providers.firstOrNull { it.kind == selectedProvider }?.label?.contains(query, ignoreCase = true) == true }
            if (loading) {
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(R.string.mp_loading), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            LazyColumn(Modifier.heightIn(max = 300.dp)) {
                items(models, key = { it }) { model ->
                    val active = selectedProvider == currentKind && model == currentModel
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelect(selectedProvider, model)
                                onDismiss()
                            }
                            .padding(vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                model.substringAfterLast('/'),
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                providers.firstOrNull { it.kind == selectedProvider }?.label ?: "",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (active) Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = manualModel,
                onValueChange = { manualModel = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.mp_manual), fontSize = 12.sp) },
                singleLine = true,
                shape = RoundedCornerShape(8.dp),
                trailingIcon = {
                    TextButton(
                        onClick = {
                            onSelect(selectedProvider, manualModel.trim())
                            onDismiss()
                        },
                        enabled = manualModel.isNotBlank(),
                    ) { Text(stringResource(R.string.mp_use)) }
                },
            )
        }
    }
}
