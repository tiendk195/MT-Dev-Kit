package com.jarves.mh.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.TipsAndUpdates
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.jarves.mh.R

private data class WalkthroughStep(val titleRes: Int, val bodyRes: Int)

private data class ProviderKeyGuide(val nameRes: Int, val bodyRes: Int, val url: String?)

private val PROVIDER_GUIDES = listOf(
    ProviderKeyGuide(
        R.string.wt_provider_anthropic_name,
        R.string.wt_provider_anthropic_body,
        "https://console.anthropic.com/settings/keys",
    ),
    ProviderKeyGuide(
        R.string.wt_provider_openrouter_name,
        R.string.wt_provider_openrouter_body,
        "https://openrouter.ai/settings/keys",
    ),
    ProviderKeyGuide(
        R.string.wt_provider_deepseek_name,
        R.string.wt_provider_deepseek_body,
        "https://platform.deepseek.com/api_keys",
    ),
    ProviderKeyGuide(
        R.string.wt_provider_kimi_name,
        R.string.wt_provider_kimi_body,
        "https://platform.moonshot.ai/console/api-keys",
    ),
    ProviderKeyGuide(
        R.string.wt_provider_antigravity_name,
        R.string.wt_provider_antigravity_body,
        null,
    ),
    ProviderKeyGuide(
        R.string.wt_provider_custom_name,
        R.string.wt_provider_custom_body,
        null,
    ),
)

/** One-time, step-by-step onboarding: features first, then connecting an AI provider. */
@Composable
fun WalkthroughDialog(
    onFinish: () -> Unit,
    onOpenProviderSettings: () -> Unit,
) {
    val steps = remember {
        listOf(
            WalkthroughStep(R.string.wt_s1_title, R.string.wt_s1_body),
            WalkthroughStep(R.string.wt_s2_title, R.string.wt_s2_body),
            WalkthroughStep(R.string.wt_s3_title, R.string.wt_s3_body),
            WalkthroughStep(R.string.wt_s4_title, R.string.wt_s4_body),
            WalkthroughStep(R.string.wt_s5_title, R.string.wt_s5_body),
            WalkthroughStep(R.string.wt_s6_title, R.string.wt_s6_body),
            WalkthroughStep(R.string.wt_s7_title, R.string.wt_s7_body),
        )
    }
    var step by rememberSaveable { mutableIntStateOf(0) }
    val last = steps.lastIndex
    val current = steps[step]

    AlertDialog(
        onDismissRequest = onFinish,
        icon = { Icon(Icons.Outlined.TipsAndUpdates, null, tint = MaterialTheme.colorScheme.primary) },
        title = {
            Column {
                Text(stringResource(current.titleRes), fontWeight = FontWeight.Bold)
                Text(
                    stringResource(R.string.wt_step_of, step + 1, steps.size),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                WalkthroughDots(step = step, count = steps.size)
                Text(stringResource(current.bodyRes), fontSize = 14.sp, lineHeight = 20.sp)
                when (step) {
                    3 -> TextButton(onClick = onOpenProviderSettings) {
                        Text(stringResource(R.string.wt_open_provider))
                    }
                    4 -> ProviderGuideContent()
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (step == last) onFinish() else step += 1 }) {
                Text(
                    if (step == last) stringResource(R.string.wt_finish)
                    else stringResource(R.string.wt_next),
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        dismissButton = {
            Row {
                if (step > 0) {
                    TextButton(onClick = { step -= 1 }) { Text(stringResource(R.string.wt_back)) }
                }
                if (step < last) {
                    TextButton(onClick = onFinish) { Text(stringResource(R.string.wt_skip)) }
                }
            }
        },
    )
}

@Composable
private fun WalkthroughDots(step: Int, count: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(count) { index ->
            Box(
                Modifier
                    .size(8.dp)
                    .background(
                        if (index <= step) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant,
                        CircleShape,
                    ),
            )
        }
    }
}

@Composable
private fun ProviderGuideContent() {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val context = LocalContext.current
    val guide = PROVIDER_GUIDES[selected]

    Column {
        Text(stringResource(R.string.wt_provider_hint), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.size(8.dp))
        Column(
            modifier = Modifier
                .heightIn(max = 150.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PROVIDER_GUIDES.forEachIndexed { index, item ->
                val selectedHere = index == selected
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selectedHere) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selected = index },
                ) {
                    Text(
                        stringResource(item.nameRes),
                        fontSize = 13.sp,
                        fontWeight = if (selectedHere) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selectedHere) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    )
                }
            }
        }
        Spacer(Modifier.size(10.dp))
        Column(
            modifier = Modifier
                .heightIn(max = 160.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Text(stringResource(guide.bodyRes), fontSize = 13.sp, lineHeight = 19.sp)
            guide.url?.let { url ->
                Spacer(Modifier.size(6.dp))
                TextButton(onClick = { openUrl(context, url) }) {
                    Icon(Icons.Outlined.OpenInNew, null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(stringResource(R.string.wt_provider_open_url), fontSize = 13.sp)
                }
            }
        }
    }
}

private fun openUrl(context: android.content.Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    }
}
