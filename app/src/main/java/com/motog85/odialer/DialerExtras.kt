package com.motog85.odialer

import android.content.Context
import android.telephony.PhoneNumberUtils
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.platform.LocalContext

internal object DialerExtras {
    private fun prefs(context: Context) = context.getSharedPreferences("odialer_extras_v7", Context.MODE_PRIVATE)
    fun key(number: String): String = PhoneNumberUtils.normalizeNumber(number).ifBlank { number.trim() }
    fun favorites(context: Context): Set<String> = prefs(context).getStringSet("favorites", emptySet()).orEmpty().toSet()
    fun toggleFavorite(context: Context, number: String): Set<String> {
        val id = key(number)
        val current = favorites(context).toMutableSet()
        if (id.isBlank()) return current
        if (!current.add(id)) current.remove(id)
        prefs(context).edit().putStringSet("favorites", current.toSet()).apply()
        return current.toSet()
    }
    fun note(context: Context, number: String): String = prefs(context).getString("note:" + key(number), "").orEmpty()
    fun saveNote(context: Context, number: String, text: String) {
        val id = key(number)
        if (id.isBlank()) return
        val editor = prefs(context).edit()
        if (text.isBlank()) editor.remove("note:$id") else editor.putString("note:$id", text)
        editor.apply()
    }
}

@Composable
internal fun CallNoteDialog(number: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var note by rememberSaveable(number) { mutableStateOf(DialerExtras.note(context, number)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Private call note") },
        text = { OutlinedTextField(value = note, onValueChange = { note = it.take(2000) },
            label = { Text("Note for $number") }, modifier = Modifier.fillMaxWidth(), minLines = 3, maxLines = 6) },
        confirmButton = { TextButton(onClick = { DialerExtras.saveNote(context, number, note); onDismiss() }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
