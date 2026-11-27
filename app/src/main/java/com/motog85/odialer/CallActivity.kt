package com.motog85.odialer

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
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.TelecomManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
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

class CallActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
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
            var noteNumber by remember { mutableStateOf<String?>(null) }
            var animateIn by remember(call) { mutableStateOf(false) }
            LaunchedEffect(call) { animateIn = true }
            LaunchedEffect(call) { keypadVisible = false; noteNumber = null }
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
                Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF090C1B)) {
                    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(
                        Color(0xFF0A0D1C), Color(0xFF25365D), Color(0xFF101320), Color(0xFF090A11)
                    )))) {
                        wallpaper?.let { Image(bitmap = it.asImageBitmap(), contentDescription = null,
                            modifier = Modifier.matchParentSize().blur(22.dp), contentScale = ContentScale.Crop) }
                        if (wallpaper != null) Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.52f)))
                        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 22.dp, vertical = 14.dp)) {
                            val screenHeight = maxHeight
                            val compact = screenHeight < 650.dp
                            val buttonSize = if (compact) 54.dp else 68.dp
                            val rowGap = if (compact) 10.dp else 20.dp
                            val scroll = rememberScrollState()
                            Column(Modifier.fillMaxSize().verticalScroll(scroll),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                // Minimum total height keeps the controls near the bottom on tall screens.
                                Column(Modifier.fillMaxWidth().heightIn(min = screenHeight),
                                    verticalArrangement = Arrangement.SpaceBetween,
                                    horizontalAlignment = Alignment.CenterHorizontally) {
                                    AnimatedVisibility(visible = animateIn,
                                        enter = fadeIn(tween(260)) + slideInVertically(tween(260)) { -it / 3 }) {
                                        Column(Modifier.fillMaxWidth().padding(top = if (compact) 8.dp else 44.dp, bottom = 20.dp),
                                            horizontalAlignment = Alignment.Start) {
                                            Text(if (incoming) "Incoming call" else "ODialer",
                                                color = Color(0xFFB9C6DB), fontSize = 14.sp)
                                            Spacer(Modifier.height(12.dp))
                                            Text(contactName.ifBlank { number.ifBlank { "Unknown caller" } },
                                                color = Color.White, fontSize = if (compact) 30.sp else 39.sp,
                                                fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            if (number.isNotBlank() && contactName.isNotBlank()) {
                                                Text(number, color = Color(0xFFDCE3F2), fontSize = 20.sp, maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis)
                                            }
                                            val account = remember(call?.details?.accountHandle) {
                                                try { call?.details?.accountHandle?.let { getSystemService(TelecomManager::class.java).getPhoneAccount(it)?.label?.toString() }.orEmpty() }
                                                catch (_: Exception) { "" }
                                            }
                                            if (account.isNotBlank()) Text(account, color = Color(0xFF9DACC4), fontSize = 14.sp)
                                            Spacer(Modifier.height(if (compact) 14.dp else 28.dp))
                                            Text(when {
                                                incoming -> "Slide to answer or decline"
                                                call?.state == Call.STATE_DIALING -> "Calling…"
                                                call?.state == Call.STATE_CONNECTING -> "Connecting…"
                                                holding -> "On hold"
                                                active -> formatDuration(elapsed)
                                                call == null || call.state == Call.STATE_DISCONNECTED -> "Call ended"
                                                else -> "Call"
                                            }, color = Color(0xFFE3E9F4), fontSize = 20.sp)
                                        }
                                    }
                                    if (incoming) {
                                        key(call) {
                                            IncomingCallSlider(
                                                onDecline = { if (call?.state == Call.STATE_RINGING) call?.reject(false, null) },
                                                onAnswer = { if (call?.state == Call.STATE_RINGING) call?.answer(android.telecom.VideoProfile.STATE_AUDIO_ONLY) }
                                            )
                                        }
                                    } else {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                                            val speakerOn = route == CallAudioState.ROUTE_SPEAKER
                                            val bluetoothOn = route == CallAudioState.ROUTE_BLUETOOTH
                                            val canHold = call?.details?.let {
                                                (it.callCapabilities and Call.Details.CAPABILITY_HOLD) != 0
                                            } == true
                                            val canMerge = call?.conferenceableCalls?.isNotEmpty() == true ||
                                                call?.details?.let { (it.callCapabilities and Call.Details.CAPABILITY_MERGE_CONFERENCE) != 0 } == true
                                            val canEnd = call != null && call.state != Call.STATE_DISCONNECTED && call.state != Call.STATE_DISCONNECTING
                                            val speakerAvailable = (routes and CallAudioState.ROUTE_SPEAKER) != 0
                                            val speakerAction: () -> Unit = {
                                                CallStore.setRoute(if (speakerOn) {
                                                    if ((routes and CallAudioState.ROUTE_WIRED_HEADSET) != 0) CallAudioState.ROUTE_WIRED_HEADSET
                                                    else CallAudioState.ROUTE_EARPIECE
                                                } else CallAudioState.ROUTE_SPEAKER)
                                            }
                                            if (keypadVisible) {
                                                listOf(listOf("1", "2", "3"), listOf("4", "5", "6"),
                                                    listOf("7", "8", "9"), listOf("*", "0", "#")).forEach { row ->
                                                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                                                        row.forEach { digit ->
                                                            FilledTonalButton(onClick = {
                                                                call?.playDtmfTone(digit.first())
                                                                android.os.Handler(mainLooper).postDelayed({ call?.stopDtmfTone() }, 150)
                                                            }, enabled = active, modifier = Modifier.size(buttonSize), shape = CircleShape,
                                                                contentPadding = PaddingValues(0.dp),
                                                                colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color.White.copy(alpha = 0.19f))) {
                                                                Text(digit, fontSize = 24.sp, color = Color.White)
                                                            }
                                                        }
                                                    }
                                                    Spacer(Modifier.height(8.dp))
                                                }
                                            } else {
                                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                                    ControlButton("Bluetooth", bluetoothOn, (routes and CallAudioState.ROUTE_BLUETOOTH) != 0, buttonSize) {
                                                        CallStore.setRoute(if (bluetoothOn) CallAudioState.ROUTE_EARPIECE else CallAudioState.ROUTE_BLUETOOTH)
                                                    }
                                                    ControlButton(if (holding) "Resume" else "Hold", holding, canHold, buttonSize) {
                                                        if (holding) call?.unhold() else call?.hold()
                                                    }
                                                    ControlButton("Add call", false, canEnd, buttonSize) {
                                                        startActivity(Intent(Intent.ACTION_DIAL))
                                                    }
                                                }
                                                Spacer(Modifier.height(rowGap))
                                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                                    ControlButton("Mute", muted, canEnd, buttonSize) { CallStore.toggleMute() }
                                                    ControlButton("Merge", false, canMerge, buttonSize) {
                                                        try {
                                                            val other = call?.conferenceableCalls?.firstOrNull()
                                                            if (other != null) call?.conference(other) else call?.mergeConference()
                                                        } catch (_: Exception) { }
                                                    }
                                                    ControlButton("Notes", false, active && number.isNotBlank(), buttonSize) { noteNumber = number }
                                                }
                                                Spacer(Modifier.height(rowGap))
                                            }
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly,
                                                verticalAlignment = Alignment.Top) {
                                                ControlButton("Speaker", speakerOn, speakerAvailable, buttonSize, speakerAction)
                                                EndCallButton(buttonSize, canEnd) { call?.disconnect() }
                                                ControlButton(if (keypadVisible) "Hide keypad" else "Keypad", keypadVisible, canEnd, buttonSize) {
                                                    keypadVisible = !keypadVisible
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            noteNumber?.let { selectedNumber ->
                CallNoteDialog(selectedNumber, onDismiss = { noteNumber = null })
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
private fun IncomingCallSlider(onDecline: () -> Unit, onAnswer: () -> Unit) {
    val decline by rememberUpdatedState(onDecline)
    val answer by rememberUpdatedState(onAnswer)
    var drag by remember { mutableFloatStateOf(0f) }
    var submitted by remember { mutableStateOf(false) }
    // A partial swipe returns to the center without answering or rejecting.
    val animatedDrag by androidx.compose.animation.core.animateFloatAsState(
        targetValue = drag, animationSpec = tween(100), label = "incoming slider")
    Column(Modifier.fillMaxWidth().padding(bottom = 26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Decline", color = Color(0xFFFF8686), fontSize = 15.sp)
            Text("Answer", color = Color(0xFF77E7AD), fontSize = 15.sp)
        }
        BoxWithConstraints(Modifier.fillMaxWidth().height(86.dp)
            .background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(48.dp))
            .semantics {
                contentDescription = "Incoming call. Slide left to decline or right to answer"
                customActions = listOf(
                    CustomAccessibilityAction("Answer call") { if (!submitted) { submitted = true; answer(); true } else false },
                    CustomAccessibilityAction("Decline call") { if (!submitted) { submitted = true; decline(); true } else false }
                )
            }, contentAlignment = Alignment.Center) {
            val density = LocalDensity.current
            val knobSize = 70.dp
            val maxTravel = with(density) { ((maxWidth - knobSize) / 2 - 8.dp).toPx().coerceAtLeast(1f) }
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(62.dp).background(Color(0xFFED444C), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.CallEnd, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
                }
                Box(Modifier.size(62.dp).background(Color(0xFF14A86A), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Call, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
                }
            }
            val knobColor = when { drag < -maxTravel * 0.15f -> Color(0xFFED444C); drag > maxTravel * 0.15f -> Color(0xFF14A86A); else -> Color(0xFFF0F3F9) }
            Box(Modifier.offset { IntOffset(animatedDrag.roundToInt(), 0) }.size(knobSize)
                .background(knobColor, CircleShape)
                .pointerInput(maxTravel, submitted) {
                    if (!submitted) detectHorizontalDragGestures(
                        onDragStart = { drag = 0f },
                        onHorizontalDrag = { change, amount -> change.consume(); drag = (drag + amount).coerceIn(-maxTravel, maxTravel) },
                        onDragCancel = { drag = 0f },
                        onDragEnd = {
                            val completed = drag
                            if (!submitted && completed >= maxTravel * 0.75f) { submitted = true; answer() }
                            else if (!submitted && completed <= -maxTravel * 0.75f) { submitted = true; decline() }
                            drag = 0f
                        })
                }, contentAlignment = Alignment.Center) {
                Icon(when { drag < -maxTravel * 0.15f -> Icons.Default.CallEnd; drag > maxTravel * 0.15f -> Icons.Default.Call; else -> Icons.Default.SwapHoriz },
                    contentDescription = null, tint = if (kotlin.math.abs(drag) > maxTravel * 0.15f) Color.White else Color(0xFF26334A), modifier = Modifier.size(34.dp))
            }
        }
        Spacer(Modifier.height(14.dp))
        Text("Swipe left to decline  •  Swipe right to answer", color = Color(0xFFC1CCDE), fontSize = 12.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun EndCallButton(size: androidx.compose.ui.unit.Dp, enabled: Boolean, onClick: () -> Unit) {
    Column(Modifier.width(88.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Button(onClick = onClick, enabled = enabled, modifier = Modifier.size(size), shape = CircleShape,
            contentPadding = PaddingValues(0.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF43D43),
                contentColor = Color.White, disabledContainerColor = Color(0xFF693B41))) {
            Icon(Icons.Default.CallEnd, contentDescription = "End call", modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text("End call", color = Color.White, fontSize = 12.sp)
    }
}

@Composable
private fun ControlButton(label: String, selected: Boolean, enabled: Boolean, size: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    val controlColor by animateColorAsState(if (selected) Color(0xFFF0F4FC) else Color.White.copy(alpha = 0.20f), tween(180), label = "call control")
    Column(Modifier.width(88.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        FilledTonalButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(size),
            contentPadding = PaddingValues(0.dp), shape = CircleShape,
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = controlColor,
                contentColor = if (selected) Color(0xFF1F2E49) else Color.White,
                disabledContainerColor = Color.White.copy(alpha = 0.08f), disabledContentColor = Color(0xFF8793A7))) {
            val symbol = when (label) {
                "Mute" -> if (selected) Icons.Default.MicOff else Icons.Default.Mic
                "Keypad", "Hide keypad" -> Icons.Default.Dialpad
                "Speaker" -> Icons.Default.VolumeUp
                "Bluetooth" -> Icons.Default.Bluetooth
                "Hold" -> Icons.Default.Pause
                "Resume" -> Icons.Default.PlayArrow
                "Add call" -> Icons.Default.Add
                "Merge" -> Icons.Default.CallMerge
                "Notes" -> Icons.Default.Edit
                else -> Icons.Default.Call
            }
            Icon(symbol, contentDescription = label, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(label, color = if (enabled) Color.White else Color(0xFF8793A7), fontSize = 12.sp, textAlign = TextAlign.Center)
    }
}

private fun formatDuration(seconds: Long): String {
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val secs = seconds % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, secs)
    else "%02d:%02d".format(minutes, secs)
}
