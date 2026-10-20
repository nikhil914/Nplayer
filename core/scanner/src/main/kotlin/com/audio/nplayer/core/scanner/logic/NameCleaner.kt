package com.audio.nplayer.core.scanner.logic

object NameCleaner {

    private val LEADING_TRACK = Regex("""^\s*(track|chapter|ch|kapitel|part)?\s*\d{1,4}\s*([-._)]|\s-\s)\s*""", RegexOption.IGNORE_CASE)
    private val UNKNOWN_VALUES = setOf("unknown", "<unknown>", "unknown artist", "unknown album", "various artists", "untitled")

    /** "01 - The Harbour_Lights.mp3" → "The Harbour Lights". Falls back to the bare name. */
    fun cleanFileName(fileName: String): String {
        val base = fileName.substringBeforeLast('.').ifEmpty { fileName }
        val spaced = base.replace('_', ' ').replace(Regex("\\s+"), " ").trim()
        val stripped = spaced.replace(LEADING_TRACK, "").trim()
        return stripped.ifEmpty { spaced }
    }

    /** "Author - Title" → (author, title); otherwise (null, cleaned name). */
    fun parseFolderName(name: String): Pair<String?, String> {
        val clean = name.substringBeforeLast('.').takeIf { name.contains('.') && ScanNode.AUDIO_EXTENSIONS.contains(name.substringAfterLast('.').lowercase()) }
            ?: name
        val normalized = clean.replace('_', ' ').replace(Regex("\\s+"), " ").trim()
        val idx = normalized.indexOf(" - ")
        if (idx <= 0) return null to normalized
        val author = normalized.substring(0, idx).trim()
        val title = normalized.substring(idx + 3).trim()
        return if (author.isEmpty() || title.isEmpty()) null to normalized else author to title
    }

    /** Null for blank or placeholder tag values ("Unknown Artist", "<unknown>"). */
    fun meaningful(value: String?): String? {
        val v = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return v.takeUnless { it.lowercase() in UNKNOWN_VALUES }
    }
}
