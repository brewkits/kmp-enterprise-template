package com.kmp.base.core.ui.resources

import java.io.File

/**
 * Compares every `values-*` strings file of a Compose resources folder with the default one:
 * each translation must have exactly the default keys, and each string the same format
 * placeholders (`%1$s`, `%d`...), since a missing argument crashes at format time.
 * Returns one line per problem; empty when the translations are complete.
 */
fun translationProblems(resources: File): List<String> {
    val default = parse(File(resources, "values/strings.xml"))
    require(default.isNotEmpty()) { "no strings in ${resources.path}/values" }
    val locales = resources.listFiles { dir -> dir.isDirectory && dir.name.startsWith("values-") }.orEmpty()
    require(locales.isNotEmpty()) { "no translations in ${resources.path}" }
    return locales.sortedBy { it.name }.flatMap { dir ->
        val translated = parse(File(dir, "strings.xml"))
        val missing = (default.keys - translated.keys).map { "${dir.name}: missing '$it'" }
        val extra = (translated.keys - default.keys).map { "${dir.name}: '$it' is not in values/" }
        val mismatched = default.keys
            .intersect(translated.keys)
            .filter { placeholders(default.getValue(it)) != placeholders(translated.getValue(it)) }
            .map { "${dir.name}: '$it' has different placeholders" }
        missing + extra + mismatched
    }
}

private val STRING = Regex("""<string name="([^"]+)"[^>]*>(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
private val PLACEHOLDER = Regex("""%(\d+\$)?[sdf]""")

private fun parse(file: File): Map<String, String> = if (!file.exists()) emptyMap() else STRING.findAll(file.readText()).associate { it.groupValues[1] to it.groupValues[2] }

private fun placeholders(text: String): List<String> =
    PLACEHOLDER
        .findAll(text)
        .map { it.value }
        .sorted()
        .toList()
