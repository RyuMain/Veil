package com.example.veil.ui.settings

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import com.example.veil.ui.common.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import com.example.veil.ui.common.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.veil.domain.model.ExtraType
import com.example.veil.domain.model.IntentExtra
import com.example.veil.domain.model.LaunchTemplate
import com.example.veil.ui.common.SectionHeader
import com.example.veil.ui.common.SubScreen
import com.example.veil.ui.common.focusHighlight
import com.example.veil.ui.common.veilViewModel

@Composable
internal fun Field(label: String, value: String, secret: Boolean = false, onChange: (String) -> Unit) {
    OutlinedTextField(
        value, onChange, label = { Text(label) }, singleLine = true,
        visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = if (secret) KeyboardOptions(keyboardType = KeyboardType.Password) else KeyboardOptions.Default,
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
    )
}


/**
 * Editor for an emulator profile. Built-in profiles can be tweaked (saved as an override with the same id)
 * and reverted. Extras use one `key=value` per line, optionally suffixed with `:TYPE` (BOOL, INT, LONG,
 * FLOAT, URI, STRING_ARRAY).
 */
@Composable
fun PlayerEditScreen(playerId: String?, onBack: () -> Unit) {
    val vm = veilViewModel(key = "player-$playerId") { PlayerEditViewModel(it, playerId) }
    val player by vm.player.collectAsStateWithLifecycle()
    val builtIn by vm.isBuiltIn.collectAsStateWithLifecycle()
    val p = player ?: return

    var name by remember(p.id) { mutableStateOf(p.name) }
    var packages by remember(p.id) { mutableStateOf(p.packages.joinToString(", ")) }
    var platforms by remember(p.id) { mutableStateOf(p.platforms.joinToString(", ")) }
    var activity by remember(p.id) { mutableStateOf(p.launch.activity.orEmpty()) }
    var action by remember(p.id) { mutableStateOf(p.launch.action.orEmpty()) }
    var data by remember(p.id) { mutableStateOf(p.launch.data.orEmpty()) }
    var mime by remember(p.id) { mutableStateOf(p.launch.mimeType.orEmpty()) }
    var extras by remember(p.id) {
        mutableStateOf(p.launch.extras.joinToString("\n") { e -> "${e.key}=${e.value}" + if (e.type != ExtraType.STRING) ":${e.type}" else "" })
    }
    var flags by remember(p.id) { mutableStateOf(p.launch.flags.joinToString(", ")) }
    var am by remember(p.id) { mutableStateOf(p.launch.amCommand.orEmpty()) }
    var confirmDelete by remember { mutableStateOf(false) }

    fun build() = p.copy(
        name = name.ifBlank { "Custom emulator" },
        packages = packages.split(',').map { it.trim() }.filter { it.isNotEmpty() },
        platforms = platforms.split(',').map { it.trim() }.filter { it.isNotEmpty() },
        launch = LaunchTemplate(
            activity = activity.trim().ifBlank { null },
            action = action.trim().ifBlank { null },
            data = data.trim().ifBlank { null },
            mimeType = mime.trim().ifBlank { null },
            extras = extras.lines().mapNotNull { line ->
                val l = line.trim()
                if (l.isEmpty() || '=' !in l) return@mapNotNull null
                val key = l.substringBefore('=')
                var value = l.substringAfter('=')
                val type = ExtraType.entries.firstOrNull { value.endsWith(":${it.name}") }
                if (type != null) value = value.removeSuffix(":${type.name}")
                IntentExtra(key.trim(), value.trim(), type ?: ExtraType.STRING)
            },
            flags = flags.split(',').map { it.trim().uppercase() }.filter { it.isNotEmpty() },
            chooser = p.launch.chooser,
            amCommand = am.trim().ifBlank { null },
        ),
    )

    SubScreen(if (playerId == null) "New emulator" else p.name, onBack) {
        item {
            Text(
                "Placeholders: {rom_uri} (content URI, preferred), {rom_path} (file path), {rom_name}, {rom_stem}, {rom_dir}, {package}, {core}, {title}",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            p.notes?.let { Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp)) }
            Field("Name", name) { name = it }
            Field("Package names (comma separated, in preference order)", packages) { packages = it }
            Field("Platform ids (e.g. snes, psx — or * for all)", platforms) { platforms = it }
            SectionHeader("Intent")
            Field("Activity class (full name, or .Relative)", activity) { activity = it }
            Field("Action", action) { action = it }
            Field("Data", data) { data = it }
            Field("MIME type", mime) { mime = it }
            OutlinedTextField(
                extras, { extras = it }, label = { Text("Extras (key=value[:TYPE] per line)") },
                minLines = 3, modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            )
            Field("Flags (NEW_TASK, CLEAR_TASK, CLEAR_TOP, NO_HISTORY…)", flags) { flags = it }
            SectionHeader("Advanced: am start command")
            Text("If set, this replaces the fields above. Example: -n me.magnum.melonds/.ui.emulator.EmulatorActivity --es uri {rom_uri}",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(am, { am = it }, label = { Text("am start arguments") }, minLines = 2,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
            Row(Modifier.padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { vm.save(build(), onBack) }, modifier = Modifier.focusHighlight(CircleShape)) { Text("Save") }
                if (playerId != null && p.custom) {
                    OutlinedButton(onClick = { confirmDelete = true }, modifier = Modifier.focusHighlight(CircleShape)) {
                        Text(if (builtIn) "Revert to default" else "Delete")
                    }
                }
            }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(if (builtIn) "Revert ${p.name}?" else "Delete ${p.name}?") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; vm.delete(onBack) }) { Text("Confirm") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

