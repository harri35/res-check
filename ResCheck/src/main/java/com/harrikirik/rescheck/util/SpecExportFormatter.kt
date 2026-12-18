package com.harrikirik.rescheck.util

import com.harrikirik.rescheck.model.SpecEntry
import java.util.Locale

object SpecExportFormatter {

    fun toPlainText(entries: List<SpecEntry>): String {
        if (entries.isEmpty()) {
            return ""
        }
        val builder = StringBuilder()
        var currentSection: String? = null
        for (entry in entries) {
            if (entry.sectionTitle != currentSection) {
                if (builder.isNotEmpty()) {
                    builder.append("\n\n")
                }
                builder.append(entry.sectionTitle)
                currentSection = entry.sectionTitle
            }
            if (builder.isNotEmpty()) {
                builder.append('\n')
            }
            builder.append(entry.toPrintablePair())
        }
        return builder.toString()
    }

    fun toMarkdown(entries: List<SpecEntry>, appTitle: String = "ResCheck Device Specifications"): String {
        if (entries.isEmpty()) {
            return ""
        }
        val builder = StringBuilder()
        builder.append("# ").append(appTitle).append('\n')
        var currentSection: String? = null
        for (entry in entries) {
            if (entry.sectionTitle != currentSection) {
                builder.append("\n## ").append(entry.sectionTitle).append('\n')
                currentSection = entry.sectionTitle
            }
            builder.append("- **").append(entry.key).append("**: `").append(entry.value).append("`\n")
        }
        return builder.toString().trimEnd()
    }

    fun toJson(entries: List<SpecEntry>): String {
        val builder = StringBuilder()
        builder.append("{\n  \"specs\": [\n")
        entries.forEachIndexed { index, entry ->
            builder.append("    {\n")
            builder.append("      \"id\": \"").append(escapeJson(entry.id)).append("\",\n")
            builder.append("      \"category\": \"").append(escapeJson(entry.categoryType.name)).append("\",\n")
            builder.append("      \"section\": \"").append(escapeJson(entry.sectionTitle)).append("\",\n")
            builder.append("      \"key\": \"").append(escapeJson(entry.key)).append("\",\n")
            builder.append("      \"value\": \"").append(escapeJson(entry.value)).append("\",\n")
            builder.append("      \"description\": \"").append(escapeJson(entry.description)).append("\"")
            if (entry.apiReference != null) {
                builder.append(",\n      \"apiReference\": \"").append(escapeJson(entry.apiReference)).append('"')
            }
            builder.append('\n')
            builder.append("    }")
            if (index < entries.lastIndex) {
                builder.append(',')
            }
            builder.append('\n')
        }
        builder.append("  ]\n}")
        return builder.toString()
    }

    private fun escapeJson(value: String): String {
        val out = StringBuilder(value.length)
        for (ch in value) {
            when {
                ch == '\\' -> out.append("\\\\")
                ch == '"' -> out.append("\\\"")
                ch == '\b' -> out.append("\\b")
                ch == '\u000C' -> out.append("\\f")
                ch == '\n' -> out.append("\\n")
                ch == '\r' -> out.append("\\r")
                ch == '\t' -> out.append("\\t")
                ch < ' ' -> out.append(String.format(Locale.ROOT, "\\u%04x", ch.code))
                else -> out.append(ch)
            }
        }
        return out.toString()
    }
}
