package com.example.minecraftclone

import android.content.Context

// In-app language: every Russian text in the code goes through T.t().
// If the chosen language has no line for it, the Russian text stays.
object T {
    data class Language(val code: String, val nativeName: String)

    val languages: List<Language> = listOf(
        Language("ru", "Русский"),
        Language("en", "English"),
        Language("es", "Español"),
        Language("de", "Deutsch"),
        Language("fr", "Français"),
        Language("pt", "Português"),
        Language("uk", "Українська"),
        Language("zh", "中文")
    )

    private var map: Map<String, String> = emptyMap()

    fun load(context: Context) {
        load(context, Settings.language(context))
    }

    fun load(context: Context, code: String) {
        if (code == "ru" || languages.none { it.code == code }) {
            map = emptyMap()
            return
        }
        map = try {
            val result = HashMap<String, String>()
            context.assets.open("lang/$code.txt").bufferedReader(Charsets.UTF_8).use { reader ->
                reader.forEachLine { line ->
                    if (line.isEmpty() || line.startsWith("#")) return@forEachLine
                    val tab = line.indexOf('\t')
                    if (tab > 0) {
                        val key = line.substring(0, tab).replace("\\n", "\n")
                        val value = line.substring(tab + 1).replace("\\n", "\n")
                        result[key] = value
                    }
                }
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun languageName(code: String): String =
        languages.firstOrNull { it.code == code }?.nativeName ?: languages[0].nativeName

    fun t(ru: String): String = map[ru] ?: ru

    // Template with {} slots: T.f("Есть: {}", count).
    fun f(template: String, vararg args: Any): String {
        var text = map[template] ?: template
        for (arg in args) {
            val index = text.indexOf("{}")
            if (index < 0) break
            text = text.substring(0, index) + arg.toString() + text.substring(index + 2)
        }
        return text
    }
}
