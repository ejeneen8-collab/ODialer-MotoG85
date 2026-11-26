package com.motog85.odialer

import android.media.MediaPlayer
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.io.File
import java.text.DateFormat
import java.util.Date

class RecordingsActivity : ComponentActivity() {
    private var player: MediaPlayer? = null
    private var playing by mutableStateOf<File?>(null)
    private var message by mutableStateOf("")
    private fun stopPlayback() {
        try { player?.release() } catch (_: Exception) {}
        player = null; playing = null
    }
    private fun play(file: File) {
        stopPlayback()
        try {
            val p = MediaPlayer(); player = p
            p.setDataSource(file.absolutePath)
            p.setOnCompletionListener { stopPlayback() }
            p.setOnErrorListener { _, _, _ -> stopPlayback(); message = "Playback failed"; true }
            p.prepare(); p.start(); playing = file; message = ""
        } catch (_: Exception) { stopPlayback(); message = "Playback failed" }
    }
    override fun onStop() { stopPlayback(); super.onStop() }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var files by remember { mutableStateOf(listFiles()) }
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
                        TextButton(onClick = { finish() }) { Text("Back") }
                        Text("Call recordings", style = MaterialTheme.typography.headlineMedium)
                        Text("Private local recordings • uninstalling clears them")
                        if (message.isNotBlank()) Text(message)
                        if (files.isEmpty()) Text("No saved recordings")
                        LazyColumn(Modifier.weight(1f)) {
                            items(files, key = { it.name }) { file ->
                                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                                    Text(DateFormat.getDateTimeInstance().format(Date(file.lastModified())))
                                    Text("${file.length() / 1024} KB • M4A")
                                    TextButton(onClick = { if (playing == file) stopPlayback() else play(file) }) { Text(if (playing == file) "Stop" else "Play") }
                                    HorizontalDivider()
                                }
                            }
                        }
                        TextButton(onClick = { files = listFiles() }) { Text("Refresh") }
                    }
                }
            }
        }
    }
    private fun listFiles() = CallRecorder.directory(this).listFiles()?.filter { it.extension == "m4a" }?.sortedByDescending { it.lastModified() }.orEmpty()
}
