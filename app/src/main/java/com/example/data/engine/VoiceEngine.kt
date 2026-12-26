package com.example.data.engine

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import java.io.File

class VoiceEngine(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var isPausedRecording = false

    val isRecording: Boolean get() = recorder != null
    val isPlaying: Boolean get() = runCatching { player?.isPlaying == true }.getOrDefault(false)

    fun startRecording(outputFile: File): Boolean {
        stopRecording()
        return runCatching {
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioSamplingRate(44100)
            mr.setAudioEncodingBitRate(128000)
            mr.setOutputFile(outputFile.absolutePath)
            mr.prepare()
            mr.start()
            recorder = mr
            isPausedRecording = false
            true
        }.getOrElse {
            stopRecording()
            false
        }
    }

    fun pauseRecording(): Boolean {
        return runCatching {
            recorder?.pause()
            isPausedRecording = true
            true
        }.getOrDefault(false)
    }

    fun resumeRecording(): Boolean {
        return runCatching {
            recorder?.resume()
            isPausedRecording = false
            true
        }.getOrDefault(false)
    }

    fun sampleAmplitudeNormalized(): Float {
        val mr = recorder ?: return 0f
        if (isPausedRecording) return 0.04f
        val amp = runCatching { mr.maxAmplitude }.getOrDefault(0)
        return (amp / 22000f).coerceIn(0.05f, 1f)
    }

    fun stopRecording() {
        val mr = recorder ?: return
        recorder = null
        isPausedRecording = false
        runCatching { mr.stop() }
        runCatching { mr.reset() }
        runCatching { mr.release() }
    }

    fun startPlayback(filePath: String, startPositionMs: Int = 0, onComplete: () -> Unit): Int {
        stopPlayback()
        return runCatching {
            val mp = MediaPlayer().apply {
                setDataSource(filePath)
                prepare()
                if (startPositionMs in 1 until duration) seekTo(startPositionMs)
                setOnCompletionListener { onComplete() }
                start()
            }
            player = mp
            mp.duration
        }.getOrDefault(0)
    }

    fun pausePlayback() {
        runCatching { player?.pause() }
    }

    fun resumePlayback() {
        runCatching { player?.start() }
    }

    fun seekTo(positionMs: Int) {
        runCatching { player?.seekTo(positionMs) }
    }

    fun currentPositionMs(): Int = runCatching { player?.currentPosition ?: 0 }.getOrDefault(0)
    fun durationMs(): Int = runCatching { player?.duration ?: 0 }.getOrDefault(0)

    fun stopPlayback() {
        val mp = player ?: return
        player = null
        runCatching { if (mp.isPlaying) mp.stop() }
        runCatching { mp.release() }
    }

    fun release() {
        stopRecording()
        stopPlayback()
    }
}
