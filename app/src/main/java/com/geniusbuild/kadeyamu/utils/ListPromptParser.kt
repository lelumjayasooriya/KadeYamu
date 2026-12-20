package com.geniusbuild.kadeyamu.utils

import com.geniusbuild.kadeyamu.data.model.GroceryItem
import java.util.UUID

/** What [ListPromptParser.parse] understood from a typed prompt. Either part may be empty. */
data class ParsedListPrompt(
    val listName: String = "",
    val items: List<GroceryItem> = emptyList()
)

/**
 * Turns a typed line like "today list, sugar 1kg and milk 1l" into a list name plus items.
 *
 * Deliberately a parser rather than a model: the input is structured (number + unit + name), so a
 * couple of regexes cover it instantly, offline, on every supported device. If an on-device model
 * is added later it should return a [ParsedListPrompt] too and keep this as its validator —
 * generated output still has to be checked against the unit vocabulary and quantity bounds here.
 */
object ListPromptParser {

    /** Maps what people actually type onto the units the app's dropdowns offer. */
    private val unitAliases: Map<String, String> = mapOf(
        "kg" to "kg", "kgs" to "kg", "kilo" to "kg", "kilos" to "kg",
        "kilogram" to "kg", "kilograms" to "kg", "කිලෝ" to "kg",
        "g" to "g", "gm" to "g", "gms" to "g", "gram" to "g", "grams" to "g", "ග්‍රෑම්" to "g",
        "l" to "l", "ltr" to "l", "ltrs" to "l", "litre" to "l", "litres" to "l",
        "liter" to "l", "liters" to "l", "ලීටර්" to "l",
        "ml" to "ml", "mls" to "ml", "මිලි" to "ml",
        "pcs" to "pcs", "pc" to "pcs", "piece" to "pcs", "pieces" to "pcs", "x" to "pcs"
    )

    // A quantity is a number optionally followed by a word, e.g. "1kg", "500 g", "10", "2 bottles".
    // The trailing group stays permissive and is checked against unitAliases only after matching,
    // so a name that merely starts with digits ("7up") can't have part of itself read as a unit.
    private val quantityPattern = Regex("""(\d+(?:\.\d+)?)\s*(\p{L}+\.?)?""")

    // Comma / newline / "&", plus the English and Sinhala words for "and". Spelled with explicit
    // surrounding whitespace rather than \b, which is ASCII-only in Java regex and so would not
    // anchor correctly around Sinhala script.
    private val itemSeparator = Regex("""\s*[,\n&]\s*|\s+(?:and|සහ|හා)\s+""", RegexOption.IGNORE_CASE)

    // Words that survive next to a quantity but aren't part of the item's name ("1kg of sugar").
    private val fillerWords = setOf("of", "a", "an", "the", "x")

    fun parse(text: String): ParsedListPrompt {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return ParsedListPrompt()

        val (name, itemsPart) = splitName(trimmed)
        return ParsedListPrompt(
            listName = name,
            items = itemsPart.split(itemSeparator).mapNotNull { toItem(it) }
        )
    }

    /**
     * Separates an optional leading list name from the items. A colon is taken as an explicit
     * name ("Keells: rice 2kg"). Otherwise the first comma-separated segment is only a name when
     * it carries no quantity of its own, so "sugar 1kg, milk 1l" still yields two items and no name.
     */
    private fun splitName(text: String): Pair<String, String> {
        val colon = text.indexOf(':')
        if (colon > 0) return text.take(colon).trim() to text.substring(colon + 1)

        val comma = text.indexOf(',')
        if (comma > 0) {
            val first = text.take(comma).trim()
            if (!quantityPattern.containsMatchIn(first)) {
                return first to text.substring(comma + 1)
            }
        }
        return "" to text
    }

    private fun toItem(chunk: String): GroceryItem? {
        val cleaned = chunk.trim()
        if (cleaned.isEmpty()) return null

        // Prefer a match carrying a real unit ("1kg"); otherwise fall back to the last bare number,
        // so a name beginning with digits ("7up 2") contributes its name instead of its brand digit.
        val matches = quantityPattern.findAll(cleaned).toList()
        val match = matches.firstOrNull { unitOf(it) != null } ?: matches.lastOrNull()

        val name = cleanName(if (match == null) cleaned else cleaned.removeRange(match.range))
        if (name.isEmpty()) return null

        return GroceryItem(
            itemId = UUID.randomUUID().toString(),
            itemName = name,
            // The same bounds every other entry point in the app applies (see ListViewModel.editItem).
            quantity = (match?.groupValues?.get(1)?.toDoubleOrNull() ?: 1.0).coerceIn(1.0, 9999.0),
            scaleUnit = unitOf(match) ?: "pcs",
            emoji = EmojiSuggester.suggest(name)
        )
    }

    /** The app's unit for this match's trailing word, or null if it isn't a unit at all. */
    private fun unitOf(match: MatchResult?): String? {
        val word = match?.groupValues?.get(2)?.trim()?.trimEnd('.')?.lowercase() ?: return null
        return unitAliases[word]
    }

    private fun cleanName(raw: String): String =
        raw.split(Regex("""\s+"""))
            .filter { it.isNotBlank() && it.lowercase().trim('.', '-') !in fillerWords }
            .joinToString(" ")
            .trim(' ', '-', '.', ':', '·')
}
