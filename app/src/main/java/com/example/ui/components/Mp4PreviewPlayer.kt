package com.example.ui.components

import android.media.MediaPlayer
import android.widget.VideoView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.formatTimecode
import com.example.ui.theme.CinemaCyan
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioRose
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceHigh
import kotlinx.coroutines.delay
import java.io.File

/**
 * Reusable in-app MP4 preview player with custom accessible Material 3 playback controls.
 * Plays actual rendered MP4 files directly inside the app with Play/Pause, Restart,
 * Seek bar, Mute/Unmute, and live timecode display.
 */
@Composable
fun Mp4PreviewPlayer(
    filePath: String,
    title: String = "Rendered Video Preview",
    aspectRatio: Float = 16f / 9f,
    modifier: Modifier = Modifier
) {
    val file = remember(filePath) { File(filePath) }
    val exists = file.exists() && file.length() > 0L

    var videoViewRef by remember(filePath) { mutableStateOf<VideoView?>(null) }
    var mediaPlayerRef by remember(filePath) { mutableStateOf<MediaPlayer?>(null) }
    var isPlaying by remember(filePath) { mutableStateOf(false) }
    var isPrepared by remember(filePath) { mutableStateOf(false) }
    var isMuted by remember(filePath) { mutableStateOf(false) }
    var durationMs by remember(filePath) { mutableIntStateOf(0) }
    var positionMs by remember(filePath) { mutableIntStateOf(0) }
    var playbackError by remember(filePath) { mutableStateOf<String?>(null) }

    // Poll playback position while active
    LaunchedEffect(isPlaying, isPrepared, filePath) {
        while (isPlaying && isPrepared) {
            val vv = videoViewRef
            if (vv != null) {
                runCatching {
                    positionMs = vv.currentPosition.coerceIn(0, durationMs.coerceAtLeast(1))
                    if (!vv.isPlaying && positionMs >= durationMs - 200) {
                        isPlaying = false
                    }
                }
            }
            delay(180L)
        }
    }

    DisposableEffect(filePath) {
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
            videoViewRef = null
            mediaPlayerRef = null
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = StudioSurface,
        border = BorderStroke(1.dp, CinemaCyan.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                maxLines = 1
            )

            if (!exists || playbackError != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(StudioSurfaceHigh),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = StudioRose, modifier = Modifier.size(28.dp))
                        Text(
                            text = playbackError ?: "Rendered MP4 file was not found on disk.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(aspectRatio.coerceIn(0.56f, 2.0f))
                        .clip(RoundedCornerShape(12.dp))
                        .background(StudioObsidian),
                    contentAlignment = Alignment.Center
                ) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                setOnPreparedListener { mp ->
                                    mediaPlayerRef = mp
                                    durationMs = mp.duration.coerceAtLeast(0)
                                    isPrepared = true
                                    val vol = if (isMuted) 0f else 1f
                                    mp.setVolume(vol, vol)
                                    // Show first frame cleanly
                                    runCatching { seekTo(1) }
                                }
                                setOnCompletionListener {
                                    isPlaying = false
                                    positionMs = durationMs
                                }
                                setOnErrorListener { _, what, extra ->
                                    isPlaying = false
                                    playbackError = "Video playback error (code $what/$extra)."
                                    true
                                }
                                tag = filePath
                                setVideoPath(filePath)
                                videoViewRef = this
                            }
                        },
                        update = { vv ->
                            videoViewRef = vv
                            if (vv.tag != filePath) {
                                vv.tag = filePath
                                isPrepared = false
                                isPlaying = false
                                positionMs = 0
                                durationMs = 0
                                playbackError = null
                                vv.setVideoPath(filePath)
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Seek bar & timecodes
                Slider(
                    value = if (durationMs > 0) positionMs.toFloat() / durationMs else 0f,
                    onValueChange = { frac ->
                        if (isPrepared && durationMs > 0) {
                            val target = (frac * durationMs).toInt().coerceIn(0, durationMs)
                            positionMs = target
                            runCatching { videoViewRef?.seekTo(target) }
                        }
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = CinemaCyan,
                        activeTrackColor = CinemaCyan,
                        inactiveTrackColor = StudioOutline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mp4_player_seek_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                val vv = videoViewRef ?: return@IconButton
                                if (!isPrepared) return@IconButton
                                if (isPlaying) {
                                    vv.pause()
                                    isPlaying = false
                                } else {
                                    if (positionMs >= durationMs - 200) {
                                        vv.seekTo(0)
                                        positionMs = 0
                                    }
                                    vv.start()
                                    isPlaying = true
                                }
                            },
                            modifier = Modifier.testTag("mp4_player_play_pause")
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "Pause video" else "Play video",
                                tint = CinemaCyan
                            )
                        }
                        IconButton(
                            onClick = {
                                val vv = videoViewRef ?: return@IconButton
                                if (!isPrepared) return@IconButton
                                vv.seekTo(0)
                                positionMs = 0
                                vv.start()
                                isPlaying = true
                            },
                            modifier = Modifier.testTag("mp4_player_replay")
                        ) {
                            Icon(Icons.Default.Replay, contentDescription = "Replay from start", tint = Color.White)
                        }
                        IconButton(
                            onClick = {
                                isMuted = !isMuted
                                val vol = if (isMuted) 0f else 1f
                                runCatching { mediaPlayerRef?.setVolume(vol, vol) }
                            },
                            modifier = Modifier.testTag("mp4_player_mute")
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                contentDescription = if (isMuted) "Unmute video" else "Mute video",
                                tint = if (isMuted) StudioRose else Color.White
                            )
                        }
                    }
                    Text(
                        text = "${formatTimecode(positionMs / 1000f)} / ${formatTimecode(durationMs / 1000f)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
