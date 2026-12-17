package com.example.audio

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import java.io.File
import java.time.LocalDate

class VoiceNoteManager(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var currentRecordingFile: File? = null

    private fun voiceNotesDir(): File = File(context.filesDir, "voice_notes").apply { mkdirs() }

    private fun resolveSafeVoiceFile(filePath: String?): File? {
        if (filePath.isNullOrBlank()) return null
        return runCatching {
            val baseCanonical = voiceNotesDir().canonicalPath + File.separator
            val target = File(filePath)
            if (target.canonicalPath.startsWith(baseCanonical)) target else null
        }.getOrNull()
    }

    fun startRecording(companyId: Long, date: LocalDate): File {
        stopPlayback()
        stopRecording()

        val dir = voiceNotesDir()
        val file = File(dir, "vn_${companyId}_${date}_${System.currentTimeMillis()}.m4a")
        currentRecordingFile = file

        val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        mediaRecorder.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioSamplingRate(16000)
            setAudioEncodingBitRate(32000)
            setMaxDuration(65_000) // buffer above 60s UI auto-stop so stop() won't race
            setOutputFile(file.absolutePath)
            prepare()
            start()
        }
        recorder = mediaRecorder
        return file
    }

    fun stopRecording(): File? {
        val rec = recorder ?: return null
        recorder = null
        return try {
            rec.stop()
            rec.reset()
            rec.release()
            currentRecordingFile?.takeIf { it.exists() && it.length() > 0L }
        } catch (_: Exception) {
            runCatching { rec.reset(); rec.release() }
            currentRecordingFile?.delete()
            null
        } finally {
            currentRecordingFile = null
        }
    }

    fun startPlayback(
        filePath: String,
        onCompletion: () -> Unit,
        onError: () -> Unit
    ) {
        stopPlayback()
        val file = resolveSafeVoiceFile(filePath)
        if (file == null || !file.exists()) {
            onError()
            return
        }
        try {
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    stopPlayback()
                    onCompletion()
                }
                setOnErrorListener { _, _, _ ->
                    stopPlayback()
                    onError()
                    true
                }
                prepare()
                start()
            }
            player = mp
        } catch (_: Exception) {
            stopPlayback()
            onError()
        }
    }

    fun stopPlayback() {
        val mp = player ?: return
        player = null
        runCatching {
            if (mp.isPlaying) mp.stop()
            mp.reset()
            mp.release()
        }
    }

    fun deleteFile(path: String?) {
        val safe = resolveSafeVoiceFile(path) ?: return
        runCatching {
            if (safe.exists()) safe.delete()
        }
    }

    fun release() {
        stopRecording()
        stopPlayback()
    }
}
