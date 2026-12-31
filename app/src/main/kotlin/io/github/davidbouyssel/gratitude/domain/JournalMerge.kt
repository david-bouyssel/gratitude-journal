package io.github.davidbouyssel.gratitude.domain

import java.time.LocalDate

data class MergeResult(
    val newLabels: List<Label>,
    val newGratitudes: List<Gratitude>,
    val alreadyPresent: Int,
    /** Left out because their day already has three gratitudes. */
    val dayFull: Int,
)

object JournalMerge {
    /** What to add to [existing] so that it includes [incoming]. The existing journal always wins. */
    fun merge(existing: JournalSnapshot, incoming: JournalSnapshot, newId: () -> String): MergeResult {
        val labels = LabelMapping(existing.labels, newId)
        incoming.labels.forEach(labels::add)

        val days: MutableMap<LocalDate, MutableList<Gratitude>> =
            existing.gratitudes.groupBy { it.date }.mapValuesTo(mutableMapOf()) { it.value.toMutableList() }
        val knownIds = existing.gratitudes.mapTo(mutableSetOf()) { it.id }
        val added = mutableListOf<Gratitude>()
        var alreadyPresent = 0
        var dayFull = 0

        for (candidate in incoming.gratitudes.sortedWith(compareBy(Gratitude::date, Gratitude::position))) {
            val mapped = candidate.copy(
                recipientId = labels.idFor(candidate.recipientId) ?: FALLBACK_RECIPIENT,
                categoryId = candidate.categoryId?.let(labels::idFor),
            )
            val day = days.getOrPut(mapped.date) { mutableListOf() }
            when {
                // Same id: imported earlier, maybe edited since. The version in the app is the right one.
                mapped.id in knownIds || day.any { it.sameContent(mapped) } -> alreadyPresent++
                day.size >= JournalRules.MAX_PER_DAY -> dayFull++
                else -> {
                    val positioned = mapped.copy(position = (day.maxOfOrNull { it.position } ?: -1) + 1)
                    day += positioned
                    knownIds += positioned.id
                    added += positioned
                }
            }
        }
        return MergeResult(labels.added, added, alreadyPresent, dayFull)
    }

    private fun Gratitude.sameContent(other: Gratitude) =
        recipientId == other.recipientId && categoryId == other.categoryId && text == other.text

    /** Finds the label of the journal matching each label of the file, or adds it. */
    private class LabelMapping(existing: List<Label>, private val newId: () -> String) {
        private val known = existing.associateByTo(mutableMapOf()) { it.id }
        private val ids = known.keys.associateWithTo(mutableMapOf()) { it }
        val added = mutableListOf<Label>()

        fun add(label: Label) {
            val sameId = known[label.id]
            val name = label.customName
            val match = when {
                sameId != null && sameId.kind == label.kind && sameId.isBuiltIn == label.isBuiltIn -> sameId
                name == null -> return // A built-in label unknown to this version.
                else -> known.values.find { it.kind == label.kind && it.customName?.let { n -> LabelRules.sameName(n, name) } == true }
            }
            if (match != null) {
                ids[label.id] = match.id
                return
            }
            val copy = if (sameId == null) label else label.copy(id = newId())
            ids[label.id] = copy.id
            known[copy.id] = copy
            added += copy
        }

        fun idFor(id: String): String? = ids[id]
    }

    private const val FALLBACK_RECIPIENT = "recipient.other"
}
