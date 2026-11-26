package com.motog85.odialer

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.ui.draw.blur
import android.content.Intent
import android.graphics.ImageDecoder
import androidx.compose.foundation.Image
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.TelecomManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Locale

class CallActivity : ComponentActivity() {
    private val microphonePermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) CallRecorder.start(this, CallStore.currentCall)
        else CallRecorder.report("Microphone permission denied")
    }

    private fun startConsentedRecording() {
        if (checkSelfPermission(CallRecorder.CAPTURE_PERMISSION) != PackageManager.PERMISSION_GRANTED) {
            CallRecorder.report("Two-way audio permission missing. Authorized privileged installation required.")
        } else if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
        } else CallRecorder.start(this, CallStore.currentCall)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
            WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        )
        showCallScreen()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    private fun showCallScreen() {
        setContent {
            val call = CallStore.currentCall
            val revision = CallStore.revision
            val route = CallStore.audioRoute
            val routes = CallStore.supportedRoutes
            val muted = CallStore.muted
            var keypadVisible by remember { mutableStateOf(false) }
            var recordMessage by remember { mutableStateOf(false) }
            val isRecording = CallRecorder.recording
            var recordSeconds by remember { mutableLongStateOf(0L) }
            var animateIn by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { animateIn = true }
            LaunchedEffect(isRecording) {
                while (isRecording) {
                    recordSeconds = ((SystemClock.elapsedRealtime() - CallRecorder.startedAt) / 1000).coerceAtLeast(0)
                    delay(500)
                }
            }
            var elapsed by remember { mutableLongStateOf(0L) }
            val number = call?.details?.handle?.schemeSpecificPart.orEmpty()
            val contactName = remember(number) { lookupContactName(number) }
            val incoming = call?.state == Call.STATE_RINGING
            val active = call?.state == Call.STATE_ACTIVE
            val holding = call?.state == Call.STATE_HOLDING
            val connectTime = call?.details?.connectTimeMillis ?: 0L

            LaunchedEffect(call, revision) {
                if (call == null || call.state == Call.STATE_DISCONNECTED) { delay(350); if (CallStore.currentCall == null || CallStore.currentCall?.state == Call.STATE_DISCONNECTED) finish() }
            }
            LaunchedEffect(call, active, connectTime, revision) {
                while (call != null && active) {
                    elapsed = if (connectTime > 0L)
                        ((System.currentTimeMillis() - connectTime) / 1000L).coerceAtLeast(0L)
                    else 0L
                    delay(1000)
                }
            }

            val palette = ODialerThemes.palettes.firstOrNull { it.name == ODialerThemes.getSelectedTheme(this@CallActivity) } ?: ODialerThemes.palettes.first()
            val accent = Color(palette.primary)
            val wallpaperUri = ODialerThemes.getWallpaper(this@CallActivity)
            val wallpaper by produceState<android.graphics.Bitmap?>(null, wallpaperUri) {
                value = withContext(Dispatchers.IO) {
                    try {
                        wallpaperUri?.let { uri ->
                            ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, Uri.parse(uri))) { decoder, info, _ ->
                                val factor = (1600f / maxOf(info.size.width, info.size.height)).coerceAtMost(1f)
                                decoder.setTargetSize((info.size.width * factor).toInt().coerceAtLeast(1), (info.size.height * factor).toInt().coerceAtLeast(1))
                                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                            }
                        }
                    } catch (_: Exception) { null }
                }
            }
            MaterialTheme(colorScheme = darkColorScheme(primary = accent)) {
                Surface(
                    modifier = Modifier.fillMaxSize().safeDrawingPadding(),
                    color = Color(0xFF101D31)
                ) {
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF101D31), accent.copy(alpha = 0.30f), Color(0xFF101D31))))) {
                        wallpaper?.let { Image(bitmap = it.asImageBitmap(), contentDescription = null, modifier = Modifier.matchParentSize().blur(22.dp), contentScale = ContentScale.Crop) }
                        if (wallpaper != null) Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.65f)))
                    Column(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 30.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            AnimatedVisibility(visible = animateIn, enter = fadeIn(tween(450)) + slideInVertically(tween(450)) { -it / 2 }) {
                                Text("ODialer", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(30.dp))
                            Box(
                                modifier = Modifier.size(104.dp).background(
                                    accent.copy(alpha = 0.45f), CircleShape
                                ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    (contactName.ifBlank { number.ifBlank { "?" } })
                                        .take(1).uppercase(Locale.getDefault()),
                                    color = Color.White, fontSize = 42.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(18.dp))
                            Text(contactName.ifBlank { "Unknown caller" },
                                color = Color.White, fontSize = 25.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center)
                            Text(number, color = Color(0xFFB9C7D9), fontSize = 17.sp)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                when {
                                    incoming -> "Incoming call"
                                    call?.state == Call.STATE_DIALING -> "Calling…"
                                    call?.state == Call.STATE_CONNECTING -> "Connecting…"
                                    active -> "Connected  •  ${formatDuration(elapsed)}"
                                    holding -> "On hold"
                                    call == null -> "Call ended"
                                    else -> "Call"
                                },
                                color = Color(0xFFB9C7D9), fontSize = 15.sp
                            )
                            val account = remember(call?.details?.accountHandle) {
                                try { call?.details?.accountHandle?.let { getSystemService(TelecomManager::class.java).getPhoneAccount(it)?.label?.toString() }.orEmpty() } catch (_: Exception) { "" }
                            }
                            if (account.isNotBlank()) Text(account, color = Color(0xFF91A4BD), fontSize = 12.sp)
                            if (isRecording) Text("● REC  ${formatDuration(recordSeconds)}", color = Color(0xFFFF7777), fontWeight = FontWeight.Bold)
                            if (CallRecorder.message.isNotBlank()) Text(CallRecorder.message, color = Color.White, fontSize = 12.sp, textAlign = TextAlign.Center)
                        }

                        if (incoming) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BigCallButton("Decline", Color(0xFFE53935)) {
                                    call?.reject(false, null)
                                }
                                BigCallButton("Answer", Color(0xFF00C878)) {
                                    call?.answer(android.telecom.VideoProfile.STATE_AUDIO_ONLY)
                                }
                            }
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                if (keypadVisible) {
                                    val digits = listOf(
                                        listOf("1", "2", "3"),
                                        listOf("4", "5", "6"),
                                        listOf("7", "8", "9"),
                                        listOf("*", "0", "#")
                                    )
                                    digits.forEach { row ->
                                        Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                                            row.forEach { digit ->
                                                Button(
                                                    onClick = {
                                                        val c = digit.first()
                                                        call?.playDtmfTone(c)
                                                        android.os.Handler(mainLooper).postDelayed(
                                                            { call?.stopDtmfTone() }, 150
                                                        )
                                                    },
                                                    modifier = Modifier.size(66.dp),
                                                    shape = CircleShape,
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = Color(0xFF263B59)
                                                    )
                                                ) { Text(digit, fontSize = 22.sp, color = Color.White) }
                                            }
                                        }
                                        Spacer(Modifier.height(8.dp))
                                    }
                                } else {
                                    val speakerOn = route == CallAudioState.ROUTE_SPEAKER
                                    val bluetoothOn = route == CallAudioState.ROUTE_BLUETOOTH
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        ControlButton("Mute", muted, routes != 0) {
                                            CallStore.toggleMute()
                                        }
                                        ControlButton("Keypad", false, true) {
                                            keypadVisible = true
                                        }
                                        ControlButton("Speaker", speakerOn, true) {
                                            CallStore.setRoute(
                                                if (speakerOn) CallAudioState.ROUTE_EARPIECE
                                                else CallAudioState.ROUTE_SPEAKER
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(20.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        ControlButton("Bluetooth", bluetoothOn,
                                            (routes and CallAudioState.ROUTE_BLUETOOTH) != 0) {
                                            CallStore.setRoute(
                                                if (bluetoothOn) CallAudioState.ROUTE_EARPIECE
                                                else CallAudioState.ROUTE_BLUETOOTH
                                            )
                                        }
                                        val canHold = call?.details?.let {
                                            (it.callCapabilities and Call.Details.CAPABILITY_SUPPORT_HOLD) != 0
                                        } == true
                                        ControlButton(
                                            if (holding) "Resume" else "Hold",
                                            holding, canHold
                                        ) {
                                            if (holding) call?.unhold() else call?.hold()
                                        }
                                        ControlButton("Add call", false, true) {
                                            try {
                                                startActivity(Intent(Intent.ACTION_DIAL))
                                            } catch (_: Exception) {
                                                startActivity(Intent(Intent.ACTION_DIAL))
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(18.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        ControlButton(if (isRecording) "Stop rec" else "Record", isRecording, active || isRecording) {
                                            if (isRecording) CallRecorder.stop() else recordMessage = true
                                        }
                                        val canMerge = call?.details?.let {
                                            (it.callCapabilities and Call.Details.CAPABILITY_MERGE_CONFERENCE) != 0
                                        } == true
                                        ControlButton("Merge", false, canMerge) {
                                            try { call?.conferenceableCalls?.firstOrNull()?.let { other -> call?.conference(other) } }
                                            catch (_: Exception) { }
                                        }
                                    }
                                }

                                if (keypadVisible) {
                                    Spacer(Modifier.height(12.dp))
                                    TextButton(onClick = { keypadVisible = false }) {
                                        Text("Hide keypad", color = Color.White)
                                    }
                                }

                                Spacer(Modifier.height(22.dp))
                                Button(
                                    onClick = { call?.disconnect() },
                                    modifier = Modifier.width(170.dp).height(58.dp),
                                    shape = RoundedCornerShape(30.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFE60000)
                                    )
                                ) {
                                    Text("End call", color = Color.White,
                                        fontSize = 19.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
                }
            }

            if (recordMessage) {
                AlertDialog(
                    onDismissRequest = { recordMessage = false },
                    title = { Text("Call recording") },
                    text = {
                        Text("Start recording only after telling the other participant and obtaining their consent. Recording is saved privately on this phone.")
                    },
                    confirmButton = {
                        TextButton(onClick = { recordMessage = false; startConsentedRecording() }) { Text("Consent obtained — Start") }
                    },
                    dismissButton = {
                        TextButton(onClick = { recordMessage = false }) { Text("Cancel") }
                    }
                )
            }
        }
    }

    private fun lookupContactName(phone: String): String {
        if (phone.isBlank()) return ""
        return try {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(phone)
            )
            contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null, null, null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0).orEmpty() else ""
            }.orEmpty()
        } catch (_: Exception) { "" }
    }
}

@Composable
private fun BigCallButton(label: String, color: Color, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.width(145.dp).height(62.dp),
        shape = RoundedCornerShape(32.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color)
    ) {
        Text(label, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ControlButton(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val iconTint = when (label) {
        "Mute" -> Color(0xFFFFB74D)
        "Keypad" -> Color(0xFF90CAF9)
        "Speaker" -> Color(0xFF81C784)
        "Bluetooth" -> Color(0xFF80CBC4)
        "Hold", "Resume" -> Color(0xFFCE93D8)
        "Record", "Stop rec" -> Color(0xFFFF8A80)
        else -> MaterialTheme.colorScheme.primary
    }
    val controlColor by animateColorAsState(if (selected) MaterialTheme.colorScheme.primary else Color(0xFF263B59), tween(200), label = "call control")
    Column(
        modifier = Modifier.width(92.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        FilledTonalButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.size(66.dp),
            contentPadding = PaddingValues(0.dp),
            shape = CircleShape,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = controlColor,
                contentColor = Color.White,
                disabledContainerColor = Color(0xFF1D2B40),
                disabledContentColor = Color(0xFF718096)
            )
        ) {
            val symbol = when (label) {
                "Mute" -> if (selected) Icons.Default.MicOff else Icons.Default.Mic
                "Keypad" -> Icons.Default.Dialpad
                "Speaker" -> Icons.Default.VolumeUp
                "Bluetooth" -> Icons.Default.Bluetooth
                "Hold" -> Icons.Default.Pause
                "Resume" -> Icons.Default.PlayArrow
                "Add call" -> Icons.Default.Add
                "Record", "Stop rec" -> Icons.Default.FiberManualRecord
                "Merge" -> Icons.Default.CallMerge
                else -> Icons.Default.Call
            }
            Icon(symbol, contentDescription = label, tint = if (!enabled) Color(0xFF718096) else if (selected) Color.White else iconTint, modifier = Modifier.size(25.dp))
        }
        Spacer(Modifier.height(5.dp))
        Text(label, color = if (enabled) Color.White else Color(0xFF718096),
            fontSize = 12.sp, textAlign = TextAlign.Center)
    }
}

private fun formatDuration(seconds: Long): String {
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val secs = seconds % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, secs)
    else "%02d:%02d".format(minutes, secs)
}
