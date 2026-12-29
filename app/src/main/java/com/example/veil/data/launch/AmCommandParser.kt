package com.example.veil.data.launch

import com.example.veil.domain.model.ExtraType
import com.example.veil.domain.model.IntentExtra
import com.example.veil.domain.model.LaunchTemplate

/**
 * Parses the subset of `adb shell am start` syntax that frontends commonly use, so users can paste
 * launch commands from emulator docs or other frontends (Daijisho, ES-DE, Pegasus…) as-is:
 *
 * ```
 * am start -n me.magnum.melonds/.ui.emulator.EmulatorActivity -a android.intent.action.MAIN \
 *   --es uri {rom_uri} --activity-clear-task
 * ```
 *
 * Placeholders are substituted *before* parsing, so values containing spaces must be quoted in
 * the template (`--es PATH "{rom_path}"`).
 */
object AmCommandParser {

    data class Parsed(val template: LaunchTemplate, val packageName: String?)

    fun parse(command: String): Parsed {
        val tokens = tokenize(command).toMutableList()
        // Strip leading noise like "adb shell am start -W --user 0".
        while (tokens.isNotEmpty() && tokens.first() in setOf("adb", "shell", "am", "start", "start-activity")) tokens.removeAt(0)

        var component: String? = null
        var action: String? = null
        var data: String? = null
        var type: String? = null
        var category: String? = null
        val extras = mutableListOf<IntentExtra>()
        val flags = mutableListOf<String>()

        var i = 0
        fun next(): String = tokens.getOrNull(++i) ?: ""
        while (i < tokens.size) {
            when (val t = tokens[i]) {
                "-n" -> component = next()
                "-a" -> action = next()
                "-d" -> data = next()
                "-t" -> type = next()
                "-c" -> category = next()
                "-e", "--es" -> { val k = next(); extras += IntentExtra(k, next(), ExtraType.STRING) }
                "--ez" -> { val k = next(); extras += IntentExtra(k, next(), ExtraType.BOOL) }
                "--ei" -> { val k = next(); extras += IntentExtra(k, next(), ExtraType.INT) }
                "--el" -> { val k = next(); extras += IntentExtra(k, next(), ExtraType.LONG) }
                "--ef" -> { val k = next(); extras += IntentExtra(k, next(), ExtraType.FLOAT) }
                "--eu" -> { val k = next(); extras += IntentExtra(k, next(), ExtraType.URI) }
                "--esa" -> { val k = next(); extras += IntentExtra(k, next(), ExtraType.STRING_ARRAY) }
                "--activity-clear-task" -> flags += "CLEAR_TASK"
                "--activity-new-task" -> flags += "NEW_TASK"
                "--activity-clear-top" -> flags += "CLEAR_TOP"
                "--activity-no-history" -> flags += "NO_HISTORY"
                "--activity-single-top" -> flags += "SINGLE_TOP"
                "--user" -> next() // ignored
                "-W", "-S", "-R", "--grant-read-uri-permission", "--grant-write-uri-permission" -> Unit
                else -> if (!t.startsWith("-") && component == null && t.contains('/')) component = t
            }
            i++
        }

        val pkg = component?.substringBefore('/')
        val cls = component?.substringAfter('/', "")?.ifEmpty { null }?.let { c ->
            if (c.startsWith(".")) pkg + c else c
        }
        if ("NEW_TASK" !in flags) flags += "NEW_TASK"
        return Parsed(
            LaunchTemplate(
                activity = cls, action = action, category = category, data = data, mimeType = type,
                extras = extras, flags = flags,
            ),
            pkg,
        )
    }

    /** Shell-like tokenizer supporting single and double quotes. */
    fun tokenize(s: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var quote: Char? = null
        var hasToken = false
        for (ch in s) {
            when {
                quote != null && ch == quote -> quote = null
                quote != null -> cur.append(ch)
                ch == '"' || ch == '\'' -> { quote = ch; hasToken = true }
                ch.isWhitespace() -> {
                    if (hasToken || cur.isNotEmpty()) { out += cur.toString(); cur.clear(); hasToken = false }
                }
                ch == '\\' -> Unit // line continuations
                else -> { cur.append(ch); hasToken = true }
            }
        }
        if (hasToken || cur.isNotEmpty()) out += cur.toString()
        return out
    }
}
