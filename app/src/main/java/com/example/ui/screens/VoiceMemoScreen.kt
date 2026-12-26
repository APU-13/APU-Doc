package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.engine.VoiceEngine
import com.example.data.local.LocalFileStore
import com.example.data.model.DeskItem
import com.example.ui.components.GlassCard
import com.example.ui.theme.AccentVoice
import kotlinx.coroutines.delay
import java.io.File

@Composable
fun VoiceMemoScreen(
    item: DeskItem,
    fileStore: LocalFileStore,
    onBack: (DeskItem) -> Unit,
    onSave: (DeskItem) -> Unit,
    onShare: (String, String, String) -> Unit
) {
    val context = LocalContext.current
    val voiceEngine = remember { VoiceEngine(context) }

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionDenied by remember { mutableStateOf(false) }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        permissionDenied = !granted
    }

    var title by remember(item.id) { mutableStateOf(item.title) }
    var notes by remember(item.id) { mutableStateOf(item.bodyContent) }
    var filePath by remember(item.id) { mutableStateOf(item.filePath) }
    var durationMs by remember(item.id) { mutableLongStateOf(item.durationMs) }

    var isRecording by remember { mutableStateOf(false) }
    var isRecPaused by remember { mutableStateOf(false) }
    var recElapsedMs by remember { mutableLongStateOf(0L) }

    var isPlaying by remember { mutableStateOf(false) }
    var playPosMs by remember { mutableIntStateOf(0) }
    var playDurMs by remember { mutableIntStateOf(item.durationMs.toInt()) }
    var sliderDrag by remember { mutableFloatStateOf(-1f) }

    val waveform = remember(item.id) {
        mutableStateListOf<Float>().apply {
            val saved = item.waveformCsv.split(",").mapNotNull { it.toFloatOrNull() }
            if (saved.isNotEmpty()) addAll(saved)
        }
    }

    fun buildUpdatedItem(): DeskItem {
        val compact = if (waveform.size > 48) {
            val step = waveform.size.toFloat() / 48f
            (0 until 48).map { waveform[(it * step).toInt().coerceIn(0, waveform.lastIndex)] }
        } else waveform.toList()
        val csv = compact.joinToString(",") { "%.2f".format(java.util.Locale.US, it) }
        val fileSize = filePath?.let { File(it).takeIf { f -> f.exists() }?.length() } ?: item.fileSizeBytes
        return item.copy(
            title = title.ifBlank { "Voice Memo" },
            bodyContent = notes,
            filePath = filePath,
            durationMs = durationMs,
            fileSizeBytes = fileSize,
            waveformCsv = csv,
            snippet = if (durationMs > 0L) "Audio memo • ${formatDuration(durationMs)}" else "Tap record to capture audio"
        )
    }

    fun stopAndFinalizeRecording() {
        voiceEngine.stopRecording()
        isRecording = false
        isRecPaused = false
        durationMs = recElapsedMs.coerceAtLeast(durationMs)
        playDurMs = durationMs.toInt()
        onSave(buildUpdatedItem())
    }

    DisposableEffect(Unit) {
        onDispose {
            voiceEngine.release()
        }
    }

    // Live amplitude sampler while recording
    LaunchedEffect(isRecording, isRecPaused) {
        while (isRecording) {
            delay(100L)
            if (!isRecPaused) {
                recElapsedMs += 100L
                val amp = voiceEngine.sampleAmplitudeNormalized()
                waveform.add(amp)
                if (waveform.size > 120) waveform.removeAt(0)
            }
        }
    }

    // Live playback tracker
    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            delay(120L)
            if (sliderDrag < 0f) {
                playPosMs = voiceEngine.currentPositionMs()
            }
        }
    }

    BackHandler {
        if (isRecording) stopAndFinalizeRecording()
        voiceEngine.stopPlayback()
        onBack(buildUpdatedItem())
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        GlassCard(shape = RoundedCornerShape(24.dp), elevated = true, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    if (isRecording) stopAndFinalizeRecording()
                    voiceEngine.stopPlayback()
                    onBack(buildUpdatedItem())
                }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                }
                Text(
                    text = "Voice Memo",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                filePath?.takeIf { File(it).exists() }?.let { path ->
                    IconButton(onClick = { onShare(path, "audio/mp4", title) }) {
                        Icon(Icons.Outlined.Share, contentDescription = "Share memo")
                    }
                }
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Memo title") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )

        // Waveform & Recorder Glass Stage
        GlassCard(
            tintColor = AccentVoice,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = formatDuration(if (isRecording) recElapsedMs else if (isPlaying) playPosMs.toLong() else durationMs),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                // Live Waveform Canvas
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                ) {
                    val bars = if (waveform.isEmpty()) List(36) { 0.14f } else waveform.takeLast(54)
                    val count = bars.size
                    val step = size.width / count
                    val barW = (step * 0.56f).coerceAtLeast(4f)
                    bars.forEachIndexed { idx, amp ->
                        val h = (amp.coerceIn(0.08f, 1f) * size.height)
                        val x = idx * step + (step - barW) / 2f
                        val y = (size.height - h) / 2f
                        val barColor = if (isRecording && !isRecPaused) {
                            AccentVoice
                        } else if (isPlaying && playDurMs > 0 && idx.toFloat() / count <= playPosMs.toFloat() / playDurMs) {
                            AccentVoice
                        } else {
                            AccentVoice.copy(alpha = 0.42f)
                        }
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(x, y),
                            size = Size(barW, h),
                            cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                        )
                    }
                }

                // Permission Prompt if denied
                if (!hasMicPermission && permissionDenied) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.mic_permission_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) }) {
                            Text(stringResource(R.string.mic_permission_grant))
                        }
                    }
                }

                // Playback Scrubber (when file exists and not recording)
                val existingPath = filePath?.takeIf { File(it).exists() }
                if (!isRecording && existingPath != null && playDurMs > 0) {
                    Slider(
                        value = if (sliderDrag >= 0f) sliderDrag else playPosMs.toFloat(),
                        onValueChange = { sliderDrag = it },
                        onValueChangeFinished = {
                            if (sliderDrag >= 0f) {
                                voiceEngine.seekTo(sliderDrag.toInt())
                                playPosMs = sliderDrag.toInt()
                                sliderDrag = -1f
                            }
                        },
                        valueRange = 0f..playDurMs.coerceAtLeast(1).toFloat(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Primary Transport Controls
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isRecording) {
                        Surface(
                            onClick = {
                                if (isRecPaused) {
                                    voiceEngine.resumeRecording()
                                    isRecPaused = false
                                } else {
                                    voiceEngine.pauseRecording()
                                    isRecPaused = true
                                }
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.size(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isRecPaused) Icons.Rounded.Mic else Icons.Rounded.Pause,
                                    contentDescription = if (isRecPaused) "Resume recording" else "Pause recording"
                                )
                            }
                        }
                        Surface(
                            onClick = { stopAndFinalizeRecording() },
                            shape = CircleShape,
                            color = Color(0xFFE11D48),
                            shadowElevation = 8.dp,
                            modifier = Modifier
                                .size(68.dp)
                                .testTag("voice_stop_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = stringResource(R.string.cd_stop),
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                    } else {
                        if (existingPath != null) {
                            Surface(
                                onClick = {
                                    if (isPlaying) {
                                        voiceEngine.pausePlayback()
                                        isPlaying = false
                                    } else {
                                        val dur = voiceEngine.startPlayback(existingPath, playPosMs) {
                                            isPlaying = false
                                            playPosMs = 0
                                        }
                                        if (dur > 0) playDurMs = dur
                                        isPlaying = true
                                    }
                                },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                shadowElevation = 8.dp,
                                modifier = Modifier
                                    .size(64.dp)
                                    .testTag("voice_play_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = stringResource(if (isPlaying) R.string.cd_pause else R.string.cd_play),
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                        }
                        Surface(
                            onClick = {
                                if (!hasMicPermission) {
                                    micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else {
                                    voiceEngine.stopPlayback()
                                    isPlaying = false
                                    waveform.clear()
                                    recElapsedMs = 0L
                                    val newFile = fileStore.createNewFile(fileStore.memosDir, "memo", "m4a")
                                    if (voiceEngine.startRecording(newFile)) {
                                        filePath = newFile.absolutePath
                                        isRecording = true
                                        isRecPaused = false
                                    }
                                }
                            },
                            shape = CircleShape,
                            color = AccentVoice,
                            shadowElevation = 8.dp,
                            modifier = Modifier
                                .size(68.dp)
                                .testTag("voice_record_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Mic,
                                    contentDescription = stringResource(R.string.cd_record),
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Memo Notes
        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Memo notes / transcript") },
            placeholder = { Text("Jot key takeaways or timestamps…") },
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )

        Button(
            onClick = { onSave(buildUpdatedItem()) },
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("voice_save_button")
        ) {
            Text("Save Voice Memo")
        }
        Spacer(modifier = Modifier.height(2.dp))
    }
}
