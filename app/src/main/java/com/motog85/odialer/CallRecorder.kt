package com.motog85.odialer

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import android.telecom.Call
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.util.UUID

// Main-thread controller. Never falls back to the microphone or starts automatically.
object CallRecorder {
    const val CAPTURE_PERMISSION = "android.permission.CAPTURE_AUDIO_OUTPUT"
    var recording by mutableStateOf(false)
        private set
    var startedAt by mutableStateOf(0L)
        private set
    var message by mutableStateOf("")
        private set
    private var recorder: MediaRecorder? = null
    private var pending: File? = null
    private var owner: Call? = null

    fun directory(context: Context) = File(context.filesDir, "call_recordings").apply { mkdirs() }
    fun report(text: String) { message = text }

    @Suppress("DEPRECATION")
    fun start(context: Context, call: Call?) {
        if (recording) return
        if (call == null || call.state != Call.STATE_ACTIVE) {
            message = "Connect the call before recording."; return
        }
        if (context.checkSelfPermission(CAPTURE_PERMISSION) != PackageManager.PERMISSION_GRANTED) {
            message = "Two-way audio permission is missing. This build needs an authorized privileged installation."; return
        }
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            message = "Microphone permission is required."; return
        }
        val ctx = context.applicationContext
        var candidate: MediaRecorder? = null
        var file: File? = null
        try {
            file = File(directory(ctx), "Call_${System.currentTimeMillis()}_${UUID.randomUUID()}.partial")
            val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(ctx) else MediaRecorder()
            candidate = r
            r.setAudioSource(MediaRecorder.AudioSource.VOICE_CALL)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioChannels(1)
            r.setAudioSamplingRate(8000)
            r.setAudioEncodingBitRate(32000)
            r.setOutputFile(file.absolutePath)
            r.setOnErrorListener { _, what, extra ->
                if (recorder === r) { stop(); message = "Recorder error ($what/$extra)." }
            }
            r.prepare()
            r.start()
            recorder = r
            pending = file
            owner = call
            startedAt = SystemClock.elapsedRealtime()
            recording = true
            message = "Recording started"
        } catch (e: Exception) {
            try { candidate?.release() } catch (_: Exception) {}
            file?.delete()
            message = "Recording could not start: ${e.javaClass.simpleName}"
        }
    }

    fun stopFor(call: Call) { if (owner === call) stop() }

    fun stop() {
        val r = recorder ?: return
        val file = pending
        recorder = null; pending = null; owner = null
        recording = false
        var success = false
        try { r.stop(); success = true } catch (_: Exception) {}
        try { r.release() } catch (_: Exception) {}
        if (success && file != null && file.length() > 0 &&
            file.renameTo(File(file.parentFile, file.nameWithoutExtension + ".m4a"))) {
            message = "Recording saved in Settings > Call recordings"
        } else {
            file?.delete()
            message = "Recording could not be saved. Try a longer connected call."
        }
    }
}
