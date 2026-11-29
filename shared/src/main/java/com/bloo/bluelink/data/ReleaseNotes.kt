package com.bloo.bluelink.data

/** One heading of an update's notes and its lines, e.g. "Map" with what changed in the map. */
data class NoteSection(val title: String, val items: List<String>)

/**
 * An update's notes as sections, from the changelog a release carries (one "- subject" line per commit, see android.yml's "Generate
 * changelog"). A subject that starts with an area and a colon ("Map: rebuild the engine") goes under that area; the rest go under
 * "Other". Sections keep the order their first line came in, so the busiest work of the build tends to lead.
 *
 * What is not a change is left out: the CI tags in brackets ("[screens]"), merge prefixes, blank lines, and the old "App not installed"
 * note older releases carried (it was for copies signed with a key no one has had for a long time).
 */
object ReleaseNotes {
    private const val OTHER = "Other"
    private val ciTag = Regex("""\s*\[[a-z0-9-]+]""")
    private val mergePrefix = Regex("""^Merge pull request #\d+ from \S+:?\s*""")
    private val area = Regex("""^([A-Z][\w &/.+-]{0,23}):\s+(.+)$""")

    fun sections(changelog: String?): List<NoteSection> {
        if (changelog.isNullOrBlank()) return emptyList()
        val grouped = LinkedHashMap<String, MutableList<String>>()
        for (raw in changelog.lines()) {
            val line = clean(raw) ?: continue
            val m = area.find(line)
            val (title, item) = if (m != null) m.groupValues[1].trim() to m.groupValues[2].trim() else OTHER to line
            val list = grouped.getOrPut(title) { mutableListOf() }
            val text = item.replaceFirstChar { it.uppercaseChar() }
            if (text !in list) list += text
        }
        // "Other" goes last, whatever order it came in.
        val other = grouped.remove(OTHER)
        val out = grouped.map { (t, items) -> NoteSection(t, items) }.toMutableList()
        if (other != null) out += NoteSection(if (out.isEmpty()) "Changes" else OTHER, other)
        return out
    }

    /** One changelog line as plain text, or null when it is not a change. */
    private fun clean(raw: String): String? {
        var s = raw.trim()
        if (s.isEmpty()) return null
        if (s.contains("signed with Bloo's old key", ignoreCase = true)) return null
        if (s.startsWith("**Full Changelog**")) return null
        s = s.removePrefix("- ").removePrefix("* ").trim()
        s = s.replace(mergePrefix, "").replace(ciTag, "").trim().trimEnd('.')
        return s.takeIf { it.isNotBlank() }
    }
}
