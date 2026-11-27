package com.motog85.odialer

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class CustomizationActivity : ComponentActivity() {
    private val wallpaperUri = mutableStateOf<String?>(null)
    private val wallpaperPicker = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) { }
            ODialerThemes.saveWallpaper(this, uri.toString())
            wallpaperUri.value = uri.toString()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        wallpaperUri.value = ODialerThemes.getWallpaper(this)
        setContent {
            var selected by remember {
                mutableStateOf(ODialerThemes.getSelectedTheme(this))
            }
            val palette = ODialerThemes.palettes.firstOrNull { it.name == selected }
                ?: ODialerThemes.palettes.first()

            MaterialTheme {
                Column(
                    modifier = Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())
                        .background(Color(palette.background)).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TextButton(onClick = { finish() }) { Text("← Back") }
                    Text("ODialer Settings", fontSize = 27.sp,
                        fontWeight = FontWeight.Bold, color = Color(palette.text))
                    Button(onClick = { startActivity(Intent(this@CustomizationActivity, RecordingsActivity::class.java)) }, modifier = Modifier.fillMaxWidth()) { Text("ODialer recordings (legacy)") }
                    Button(onClick = {
                        val launch = packageManager.getLaunchIntentForPackage("com.chiller3.bcr")
                        if (launch != null) {
                            try { startActivity(launch) } catch (_: Exception) { Toast.makeText(this@CustomizationActivity, "Unable to open BCR", Toast.LENGTH_SHORT).show() }
                        } else Toast.makeText(this@CustomizationActivity, "BCR is not installed or available", Toast.LENGTH_SHORT).show()
                    }, modifier = Modifier.fillMaxWidth()) { Text("Automatic recording • Open BCR") }
                    Text("BCR manages automatic recording separately. Its settings are not changed by ODialer.", color = Color(palette.text), fontSize = 12.sp)
                    Text("Choose app colour theme", color = Color(palette.text))

                    ODialerThemes.palettes.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .background(Color(item.background), RoundedCornerShape(14.dp))
                                .clickable {
                                    selected = item.name
                                    ODialerThemes.saveTheme(this@CustomizationActivity, item.name)
                                }.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(22.dp).background(
                                Color(item.primary), RoundedCornerShape(50)))
                            Text(item.name, modifier = Modifier.weight(1f)
                                .padding(start = 12.dp), color = Color(item.text))
                            RadioButton(selected == item.name, onClick = {
                                selected = item.name
                                ODialerThemes.saveTheme(this@CustomizationActivity, item.name)
                            })
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { wallpaperPicker.launch(arrayOf("image/*")) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(palette.primary)
                        )
                    ) { Text("Choose wallpaper from Gallery") }
                    Text(
                        if (wallpaperUri.value != null)
                            "Gallery wallpaper saved"
                        else "No gallery wallpaper selected",
                        color = Color(palette.text), fontSize = 13.sp
                    )
                    if (wallpaperUri.value != null) {
                        TextButton(onClick = { ODialerThemes.clearWallpaper(this@CustomizationActivity); wallpaperUri.value = null }) { Text("Remove call wallpaper") }
                    }
                    Text(
                        "Theme colours apply to dialer and call controls. Gallery wallpaper appears on the call screen.",
                        color = Color(palette.text), fontSize = 12.sp
                    )
                }
            }
        }
    }
}
