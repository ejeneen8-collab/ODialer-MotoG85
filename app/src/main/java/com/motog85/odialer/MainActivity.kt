package com.motog85.odialer

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.telecom.TelecomManager
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.runtime.saveable.rememberSaveable
import android.provider.CallLog
import android.provider.ContactsContract
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class RecentCall(
    val name: String,
    val number: String,
    val type: String,
    val date: String
)

@OptIn(ExperimentalFoundationApi::class)
class MainActivity : ComponentActivity() {

    private data class ContactEntry(val first: String, val second: String, val lookupUri: Uri?)
    private val contacts = mutableStateListOf<ContactEntry>()
    private val recentCalls = mutableStateListOf<RecentCall>()
    private val setupDone = mutableStateOf(false)
    private val selectedThemeName = mutableStateOf("Emerald")
    private var pendingNumber = ""
    private val favorites = mutableStateOf<Set<String>>(emptySet())
    private val incomingNumber = mutableStateOf<String?>(null)

    private val contactsPermission =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) loadContacts()
            requestCallLogPermission()
        }

    private val callLogPermission =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) loadRecent()
        }

    private val callPhonePermission =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted && pendingNumber.isNotBlank()) {
                placePhoneCall(pendingNumber)
            }
        }

    private val rolePermission =
        registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) {
            setupDone.value = isDefaultDialer()
            if (setupDone.value) {
                requestContactsPermission()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setupDone.value = isDefaultDialer()
        selectedThemeName.value = ODialerThemes.getSelectedTheme(this)
        favorites.value = DialerExtras.favorites(this)

        if (checkSelfPermission(Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED) {
            loadContacts()
        }

        readDialIntent(intent)
        if (setupDone.value) requestContactsPermission()

        setContent {
            var number by rememberSaveable { mutableStateOf("") }
            var page by rememberSaveable { mutableStateOf("Dialer") }
            var noteNumber by rememberSaveable { mutableStateOf<String?>(null) }
            var recentFilter by rememberSaveable { mutableStateOf("All") }
            var recentQuery by rememberSaveable { mutableStateOf("") }
            var favoritesOnly by rememberSaveable { mutableStateOf(false) }
            var saveNumber by rememberSaveable { mutableStateOf<String?>(null) }
            LaunchedEffect(incomingNumber.value) {
                incomingNumber.value?.let { number = it; page = "Dialer"; incomingNumber.value = null }
            }
            val palette = ODialerThemes.palettes.firstOrNull { it.name == selectedThemeName.value }
                ?: ODialerThemes.palettes.first()

            val green by animateColorAsState(Color(palette.primary), tween(240), label = "accent")
            val dark by animateColorAsState(Color(palette.text), tween(240), label = "text")
            val background by animateColorAsState(Color(palette.background), tween(240), label = "background")

            val scheme = if (palette.name == "Dark" || palette.name == "AMOLED Black")
                darkColorScheme(primary = green, background = Color(palette.background), surface = Color(palette.background), onSurface = dark, onBackground = dark)
            else lightColorScheme(primary = green, background = Color(palette.background), surface = Color(palette.background), onSurface = dark, onBackground = dark)
            MaterialTheme(colorScheme = scheme) {
                saveNumber?.let { selected ->
                    AlertDialog(
                        onDismissRequest = { saveNumber = null },
                        title = { Text("Save contact") },
                        text = { Column {
                            Text(selected)
                            TextButton(onClick = { saveNumber = null; openContactEditor(selected) }) {
                                Text("Create new contact")
                            }
                            TextButton(onClick = { saveNumber = null; addNumberToContact(selected) }) {
                                Text("Add to existing contact")
                            }
                        } },
                        confirmButton = {},
                        dismissButton = { TextButton(onClick = { saveNumber = null }) { Text("Cancel") } }
                    )
                }
                noteNumber?.let { selectedNumber ->
                    CallNoteDialog(selectedNumber, onDismiss = { noteNumber = null })
                }
                Surface(
                    modifier = Modifier.fillMaxSize().safeDrawingPadding(),
                    color = background
                ) {
                    if (!setupDone.value) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(25.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Spacer(Modifier.height(35.dp))
                                Text(
                                    "Welcome to ODialer",
                                    fontSize = 29.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = dark
                                )
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    "Set ODialer as your default phone app to use the dialer and call history.",
                                    color = Color.Gray,
                                    fontSize = 16.sp
                                )
                                Spacer(Modifier.height(35.dp))
                                Text(
                                    "✓  Default phone app",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "Make and manage calls using ODialer.",
                                    color = Color.Gray,
                                    modifier = Modifier.padding(
                                        start = 28.dp,
                                        top = 5.dp
                                    )
                                )
                                Spacer(Modifier.height(25.dp))
                                Text(
                                    "✓  Contacts",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "Show your saved contacts.",
                                    color = Color.Gray,
                                    modifier = Modifier.padding(
                                        start = 28.dp,
                                        top = 5.dp
                                    )
                                )
                                Spacer(Modifier.height(25.dp))
                                Text(
                                    "✓  Call history",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "Show incoming, outgoing and missed calls.",
                                    color = Color.Gray,
                                    modifier = Modifier.padding(
                                        start = 28.dp,
                                        top = 5.dp
                                    )
                                )
                            }

                            Column {
                                Button(
                                    onClick = {
                                        requestDefaultDialer()
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(55.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = green
                                    ),
                                    shape = RoundedCornerShape(15.dp)
                                ) {
                                    Text(
                                        "Set Default Phone",
                                        fontSize = 17.sp
                                    )
                                }

                                Spacer(Modifier.height(12.dp))

                                Button(
                                    onClick = {
                                        if (isDefaultDialer()) {
                                            setupDone.value = true
                                            requestContactsPermission()
                                        } else {
                                            requestDefaultDialer()
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(55.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = dark
                                    ),
                                    shape = RoundedCornerShape(15.dp)
                                ) {
                                    Text("Continue", fontSize = 17.sp)
                                }
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 18.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "ODialer",
                                    fontSize = 25.sp,
                                    fontWeight = FontWeight.Bold
                                )

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { startActivity(Intent(this@MainActivity, CustomizationActivity::class.java)) }) {
                                        Icon(Icons.Default.Settings, contentDescription = "Settings", tint = green)
                                    }
                                    if (CallStore.currentCall != null) TextButton(onClick = { startActivity(Intent(this@MainActivity, CallActivity::class.java)) }) { Text("Return to call") }
                                }
                            }

                            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("Dialer" to Icons.Default.Dialpad, "Recent" to Icons.Default.History, "Contacts" to Icons.Default.Person).forEach { (name, icon) ->
                                    val selected = page == name
                                    val tint by animateColorAsState(if (selected) green else dark.copy(alpha = 0.60f), tween(220), label = "tab tint")
                                    val fill by animateColorAsState(if (selected) green.copy(alpha = 0.14f) else Color.Transparent, tween(220), label = "tab fill")
                                    Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(fill).clickable {
                                        page = name
                                        if (name == "Recent") { requestCallLogPermission(); loadRecent() }
                                        if (name == "Contacts") requestContactsPermission()
                                    }.padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(23.dp))
                                        Text(name, color = tint, fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                                    }
                                }
                            }

                            if (page == "Recent") {
                                Text(
                                    "Recent Calls",
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(vertical = 12.dp)
                                )

                                OutlinedTextField(value = recentQuery, onValueChange = { recentQuery = it },
                                    label = { Text("Search call history") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    listOf("All", "Missed", "Incoming", "Outgoing").forEach { type ->
                                        FilterChip(selected = recentFilter == type, onClick = { recentFilter = type },
                                            label = { Text(type, fontSize = 11.sp) })
                                    }
                                }
                                val filteredCalls = recentCalls.filter { call ->
                                    (recentFilter == "All" || call.type == recentFilter) &&
                                        (call.name.contains(recentQuery, true) || call.number.contains(recentQuery))
                                }
                                if (filteredCalls.isEmpty()) {
                                    Text(
                                        "No recent calls available",
                                        color = Color.Gray
                                    )
                                } else {
                                    LazyColumn(modifier = Modifier.weight(1f)) {
                                        items(filteredCalls) { call ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        number = call.number
                                                        page = "Dialer"
                                                    }
                                                    .padding(vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    when (call.type) {
                                                        "Missed" -> "↙"
                                                        "Incoming" -> "↙"
                                                        else -> "↗"
                                                    },
                                                    color = if (call.type == "Missed")
                                                        Color.Red else green,
                                                    fontSize = 25.sp
                                                )

                                                Column(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .padding(start = 14.dp)
                                                ) {
                                                    Text(
                                                        call.name.ifBlank {
                                                            call.number
                                                        },
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 17.sp
                                                    )
                                                    Text(
                                                        "${call.type} • ${call.date}",
                                                        color = Color.Gray,
                                                        fontSize = 13.sp
                                                    )
                                                }

                                                IconButton(enabled = call.number.isNotBlank(), onClick = { noteNumber = call.number }) {
                                                    Icon(Icons.Default.Edit, "Call note", tint = green)
                                                }
                                                TextButton(onClick = { startPhoneCall(call.number) }) {
                                                    Text("Call", color = green)
                                                }
                                            }
                                            HorizontalDivider()
                                        }
                                    }
                                }
                            } else if (page == "Contacts") {
                                var query by rememberSaveable { mutableStateOf("") }
                                FilledTonalButton(onClick = { openContactEditor() }, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Default.PersonAdd, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Create contact")
                                }
                                OutlinedTextField(value = query, onValueChange = { query = it }, singleLine = true, label = { Text("Search contacts") }, modifier = Modifier.fillMaxWidth())
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(selected = !favoritesOnly, onClick = { favoritesOnly = false }, label = { Text("All contacts") })
                                    FilterChip(selected = favoritesOnly, onClick = { favoritesOnly = true }, label = { Text("Favorites") })
                                }
                                val filteredContacts = contacts.filter {
                                    (!favoritesOnly || DialerExtras.key(it.second) in favorites.value) &&
                                        (it.first.contains(query, true) || it.second.contains(query))
                                }.sortedByDescending { DialerExtras.key(it.second) in favorites.value }
                                if (filteredContacts.isEmpty()) Text("No matching contacts", color = Color.Gray)
                                LazyColumn(modifier = Modifier.weight(1f)) {
                                    items(filteredContacts) { contact ->
                                        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f).combinedClickable(
                                                onClick = { number = contact.second; page = "Dialer" },
                                                onLongClick = { contact.lookupUri?.let { openContactDetails(it) } }
                                            )) { Text(contact.first, fontWeight = FontWeight.SemiBold); Text(contact.second, color = Color.Gray) }
                                            IconButton(enabled = contact.lookupUri != null, onClick = { contact.lookupUri?.let { editContact(it) } }) {
                                                Icon(Icons.Default.Edit, "Edit contact", tint = green)
                                            }
                                            val starred = DialerExtras.key(contact.second) in favorites.value
                                            IconButton(onClick = { favorites.value = DialerExtras.toggleFavorite(this@MainActivity, contact.second) }) {
                                                Icon(if (starred) Icons.Default.Star else Icons.Default.StarBorder, if (starred) "Remove favorite" else "Add favorite", tint = green)
                                            }
                                            IconButton(onClick = { startPhoneCall(contact.second) }) { Icon(Icons.Default.Call, "Call", tint = green) }
                                        }
                                        HorizontalDivider()
                                    }
                                }
                            } else {
                                Text(
                                    "CONTACTS",
                                    color = Color.Gray,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(
                                        top = 8.dp,
                                        bottom = 5.dp
                                    )
                                )

                                val suggestions =
                                    if (number.isBlank()) {
                                        contacts.sortedByDescending { DialerExtras.key(it.second) in favorites.value }.take(15)
                                    } else {
                                        contacts.filter { matchesDialQuery(it.first, it.second, number) }.sortedByDescending { DialerExtras.key(it.second) in favorites.value }.take(15)
                                    }

                                LazyColumn(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                ) {
                                    items(suggestions) { contact ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    number = contact.second
                                                }
                                                .padding(vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(42.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        green.copy(alpha = 0.15f)
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    contact.first.take(1).uppercase(),
                                                    color = green,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }

                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(start = 12.dp)
                                            ) {
                                                Text(
                                                    contact.first,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    contact.second,
                                                    color = Color.Gray,
                                                    fontSize = 13.sp
                                                )
                                            }
                                        }
                                    }
                                }

                                Text(
                                    number,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    fontSize = 32.sp,
                                    textAlign = TextAlign.Center,
                                    fontWeight = FontWeight.Bold
                                )

                                val keys = listOf(
                                    listOf("1" to "", "2" to "ABC", "3" to "DEF"),
                                    listOf("4" to "GHI", "5" to "JKL", "6" to "MNO"),
                                    listOf("7" to "PQRS", "8" to "TUV", "9" to "WXYZ"),
                                    listOf("*" to "", "0" to "+", "#" to "")
                                )

                                keys.forEach { row ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 3.dp),
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        row.forEach { key ->
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(3.dp)
                                                    .clip(RoundedCornerShape(18.dp))
                                                    .background(green.copy(alpha = 0.065f))
                                                    .combinedClickable(
                                                        onClick = { number += key.first },
                                                        onLongClick = { if (key.first == "0") number += "+" }
                                                    )
                                                    .padding(vertical = 8.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Text(
                                                    key.first,
                                                    fontSize = 30.sp,
                                                    color = dark,
                                                    fontWeight = FontWeight.Normal
                                                )
                                                Text(
                                                    key.second,
                                                    fontSize = 10.sp,
                                                    color = dark.copy(alpha = 0.65f)
                                                )
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                        IconButton(onClick = {
                                            if (number.isBlank()) openContactEditor() else saveNumber = number
                                        }) {
                                            Icon(Icons.Default.PersonAdd, contentDescription = "Save contact", tint = green)
                                        }
                                    }
                                    Button(
                                        enabled = number.isNotBlank(),
                                        contentPadding = PaddingValues(0.dp),
                                        onClick = {
                                            if (number.isNotBlank()) {
                                                startPhoneCall(number)
                                            }
                                        },
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = green
                                        ),
                                        modifier = Modifier.size(70.dp)
                                    ) {
                                        Icon(Icons.Default.Call, contentDescription = "Place call", modifier = Modifier.size(28.dp), tint = Color.White)
                                    }

                                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                    IconButton(onClick = {
                                        if (number.isNotEmpty()) {
                                            number = number.dropLast(1)
                                        }
                                    }) {
                                        Icon(Icons.Default.Backspace, contentDescription = "Delete digit", tint = dark)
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readDialIntent(intent)
    }

    private fun readDialIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_DIAL && intent.data?.scheme == "tel") incomingNumber.value = intent.data?.schemeSpecificPart
    }

    override fun onResume() {
        super.onResume()
        setupDone.value = isDefaultDialer()
        selectedThemeName.value = ODialerThemes.getSelectedTheme(this)

        if (setupDone.value) {
            if (checkSelfPermission(Manifest.permission.READ_CONTACTS) ==
                PackageManager.PERMISSION_GRANTED) {
                loadContacts()
            }

            if (checkSelfPermission(Manifest.permission.READ_CALL_LOG) ==
                PackageManager.PERMISSION_GRANTED) {
                loadRecent()
            }
        }
    }

    private fun isDefaultDialer(): Boolean {
        val manager = getSystemService(RoleManager::class.java)
        return manager?.isRoleHeld(RoleManager.ROLE_DIALER) == true
    }

    private fun requestDefaultDialer() {
        val manager = getSystemService(RoleManager::class.java)

        if (manager != null &&
            manager.isRoleAvailable(RoleManager.ROLE_DIALER)) {
            rolePermission.launch(
                manager.createRequestRoleIntent(RoleManager.ROLE_DIALER)
            )
        }
    }

    private fun requestContactsPermission() {
        if (checkSelfPermission(Manifest.permission.READ_CONTACTS) !=
            PackageManager.PERMISSION_GRANTED) {
            contactsPermission.launch(Manifest.permission.READ_CONTACTS)
        } else {
            loadContacts()
            requestCallLogPermission()
        }
    }

    private fun requestCallLogPermission() {
        if (!isDefaultDialer()) return

        if (checkSelfPermission(Manifest.permission.READ_CALL_LOG) !=
            PackageManager.PERMISSION_GRANTED) {
            callLogPermission.launch(Manifest.permission.READ_CALL_LOG)
        } else {
            loadRecent()
        }
    }

    private fun startPhoneCall(number: String) {
        pendingNumber = number

        if (checkSelfPermission(Manifest.permission.CALL_PHONE) ==
            PackageManager.PERMISSION_GRANTED) {
            placePhoneCall(number)
        } else {
            callPhonePermission.launch(Manifest.permission.CALL_PHONE)
        }
    }

    private fun placePhoneCall(number: String) {
        if (number.isBlank()) return

        try {
            getSystemService(TelecomManager::class.java).placeCall(Uri.fromParts("tel", number, null), Bundle())
        } catch (_: Exception) {
            Toast.makeText(this, "Unable to place call. Check phone permissions and SIM.", Toast.LENGTH_LONG).show()
        }
    }

    // Use the installed Android Contacts editor so account selection, fields,
    // sync and user confirmation are handled by the device's Contacts app.
    private fun openContactEditor(number: String = "") {
        launchContactsIntent(Intent(Intent.ACTION_INSERT).apply {
            type = ContactsContract.RawContacts.CONTENT_TYPE
            if (number.isNotBlank()) putExtra(ContactsContract.Intents.Insert.PHONE, number)
            putExtra("finishActivityOnSaveCompleted", true)
        })
    }

    private fun addNumberToContact(number: String) {
        launchContactsIntent(Intent(Intent.ACTION_INSERT_OR_EDIT).apply {
            type = ContactsContract.Contacts.CONTENT_ITEM_TYPE
            putExtra(ContactsContract.Intents.Insert.PHONE, number)
            putExtra("finishActivityOnSaveCompleted", true)
        })
    }

    private fun editContact(uri: Uri) {
        launchContactsIntent(Intent(Intent.ACTION_EDIT, uri).apply {
            putExtra("finishActivityOnSaveCompleted", true)
        })
    }

    private fun openContactDetails(uri: Uri) {
        launchContactsIntent(Intent(Intent.ACTION_VIEW, uri))
    }

    private fun launchContactsIntent(intent: Intent) {
        try {
            startActivity(intent)
        } catch (_: android.content.ActivityNotFoundException) {
            Toast.makeText(this, "No compatible Contacts app installed", Toast.LENGTH_LONG).show()
        } catch (_: SecurityException) {
            Toast.makeText(this, "Contacts editor unavailable. Check Contacts permissions.", Toast.LENGTH_LONG).show()
        }
    }

    private fun loadContacts() {
        if (checkSelfPermission(Manifest.permission.READ_CONTACTS) !=
            PackageManager.PERMISSION_GRANTED) return

        contacts.clear()

        val cursor = contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
                ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY
            ),
            null,
            null,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
        )

        cursor?.use {
            val nameIndex = it.getColumnIndex(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME
            )
            val numberIndex = it.getColumnIndex(
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )

            val idIndex = it.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
            val lookupIndex = it.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY)
            while (it.moveToNext()) {
                val name = it.getString(nameIndex) ?: ""
                val phone = it.getString(numberIndex) ?: ""
                val lookup = it.getString(lookupIndex)
                val uri = lookup?.takeIf { key -> key.isNotBlank() }?.let { key ->
                    ContactsContract.Contacts.getLookupUri(it.getLong(idIndex), key)
                }
                contacts.add(ContactEntry(name, phone, uri))
            }
        }
    }

    private fun loadRecent() {
        if (checkSelfPermission(Manifest.permission.READ_CALL_LOG) !=
            PackageManager.PERMISSION_GRANTED) return

        recentCalls.clear()

        val cursor = contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            arrayOf(
                CallLog.Calls.CACHED_NAME,
                CallLog.Calls.NUMBER,
                CallLog.Calls.TYPE,
                CallLog.Calls.DATE
            ),
            null,
            null,
            CallLog.Calls.DATE + " DESC"
        )

        cursor?.use {
            val nameIndex = it.getColumnIndex(CallLog.Calls.CACHED_NAME)
            val numberIndex = it.getColumnIndex(CallLog.Calls.NUMBER)
            val typeIndex = it.getColumnIndex(CallLog.Calls.TYPE)
            val dateIndex = it.getColumnIndex(CallLog.Calls.DATE)

            while (it.moveToNext()) {
                val typeValue = it.getInt(typeIndex)

                val type = when (typeValue) {
                    CallLog.Calls.INCOMING_TYPE -> "Incoming"
                    CallLog.Calls.MISSED_TYPE -> "Missed"
                    CallLog.Calls.OUTGOING_TYPE -> "Outgoing"
                    CallLog.Calls.REJECTED_TYPE -> "Missed"
                    else -> "Call"
                }

                val date = SimpleDateFormat(
                    "dd MMM, hh:mm a",
                    Locale.getDefault()
                ).format(Date(it.getLong(dateIndex)))

                recentCalls.add(
                    RecentCall(
                        it.getString(nameIndex) ?: "",
                        it.getString(numberIndex) ?: "",
                        type,
                        date
                    )
                )
            }
        }
    }
}
