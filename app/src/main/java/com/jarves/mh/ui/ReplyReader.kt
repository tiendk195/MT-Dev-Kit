package com.jarves.mh.ui

import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarves.mh.R
import java.util.Locale
import kotlinx.coroutines.launch

/** Splits a chat reply into readable sentences for the read-aloud reader. */
internal fun splitForReading(raw: String): List<String> {
    val cleaned = raw.lines().joinToString("\n") { line ->
        line.trim().removePrefix("```").replace(Regex("[#`*_>~]"), "")
    }
    val sentences = cleaned.split(Regex("(?<=[.!?。！？])\\s+"))
        .map { it.trim() }
        .filter { it.isNotBlank() }
    return sentences.ifEmpty { listOf(raw.trim()).filter { it.isNotBlank() } }
}

private class TtsHolder(var tts: TextToSpeech? = null)

/**
 * Full reply reader: speaks sentence by sentence with the system TTS voice,
 * highlights the sentence being read (tap any sentence to jump there), and
 * offers play/pause/stop, previous/next and 0.5x–2x speed.
 */
@Composable
fun ReplyReaderDialog(text: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val sentences = remember(text) { splitForReading(text) }
    val scope = rememberCoroutineScope()
    var ready by remember { mutableStateOf(false) }
    var index by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(false) }
    var speedPercent by remember { mutableIntStateOf(100) }
    val holder = remember { TtsHolder() }

    fun speakFrom(from: Int) {
        val engine = holder.tts ?: return
        if (from < 0 || from >= sentences.size) {
            playing = false
            return
        }
        index = from
        engine.setSpeechRate(speedPercent / 100f)
        val result = engine.speak(sentences[from], TextToSpeech.QUEUE_FLUSH, null, "sent-$from")
        playing = result == TextToSpeech.SUCCESS
    }

    val tts = remember {
        TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = holder.tts
                if (engine != null) {
                    val locale = context.resources.configuration.locales[0] ?: Locale.US
                    engine.setLanguage(locale)
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) = Unit

                        override fun onDone(utteranceId: String?) {
                            scope.launch {
                                if (playing && utteranceId == "sent-$index") {
                                    speakFrom(index + 1)
                                }
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            scope.launch { playing = false }
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            scope.launch { playing = false }
                        }
                    })
                    ready = true
                }
            }
        }.also { holder.tts = it }
    }
    DisposableEffect(tts) {
        onDispose {
            holder.tts?.stop()
            holder.tts?.shutdown()
            holder.tts = null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.chat_read_aloud)) },
        text = {
            Column {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    sentences.forEachIndexed { sentenceIndex, sentence ->
                        val current = sentenceIndex == index
                        Text(
                            text = sentence,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (current) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else Color.Transparent,
                                    RoundedCornerShape(6.dp),
                                )
                                .clickable {
                                    index = sentenceIndex
                                    if (playing) speakFrom(sentenceIndex)
                                }
                                .padding(8.dp),
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                            fontWeight = if (current) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            if (playing) {
                                holder.tts?.stop()
                                playing = false
                            } else {
                                speakFrom(index)
                            }
                        },
                        enabled = ready,
                    ) {
                        Icon(
                            if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = stringResource(
                                if (playing) R.string.chat_reader_pause else R.string.chat_reader_play,
                            ),
                        )
                    }
                    IconButton(
                        onClick = {
                            holder.tts?.stop()
                            playing = false
                            index = 0
                        },
                        enabled = ready,
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = stringResource(R.string.chat_reader_stop))
                    }
                    IconButton(
                        onClick = {
                            val target = (index - 1).coerceAtLeast(0)
                            index = target
                            if (playing) speakFrom(target)
                        },
                        enabled = ready && sentences.size > 1,
                    ) {
                        Icon(
                            Icons.Default.SkipPrevious,
                            contentDescription = stringResource(R.string.chat_reader_previous),
                        )
                    }
                    IconButton(
                        onClick = {
                            val target = (index + 1).coerceAtMost(sentences.lastIndex)
                            index = target
                            if (playing) speakFrom(target)
                        },
                        enabled = ready && sentences.size > 1,
                    ) {
                        Icon(
                            Icons.Default.SkipNext,
                            contentDescription = stringResource(R.string.chat_reader_next),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        stringResource(R.string.chat_reader_speed),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(50, 75, 100, 125, 150, 200).forEach { percent ->
                        FilterChip(
                            selected = speedPercent == percent,
                            onClick = {
                                speedPercent = percent
                                holder.tts?.setSpeechRate(percent / 100f)
                            },
                            label = { Text("$percent%") },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.chat_reader_close)) }
        },
    )
}
