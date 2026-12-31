package io.github.davidbouyssel.gratitude.domain

import java.time.LocalDate

data class Gratitude(
    val id: String,
    val date: LocalDate,
    val position: Int,
    val recipientId: String,
    val text: String,
    val categoryId: String? = null,
)

/** What the user is typing. [id] is set when editing an existing gratitude. */
data class GratitudeDraft(
    val id: String? = null,
    val recipientId: String? = null,
    val text: String = "",
    val categoryId: String? = null,
) {
    /** Nothing worth saving: the user left this slot empty. */
    val isEmpty: Boolean get() = text.isBlank() && recipientId == null && categoryId == null
}

object JournalRules {
    const val MAX_PER_DAY = 3
    const val MAX_TEXT_LENGTH = 1000

    enum class DraftError { MISSING_RECIPIENT, MISSING_TEXT, TEXT_TOO_LONG }

    sealed interface DayCheck {
        /** Empty slots removed, texts trimmed. An empty list is valid: it clears the day. */
        data class Valid(val drafts: List<GratitudeDraft>) : DayCheck
        data class InvalidDrafts(val errors: Map<Int, DraftError>) : DayCheck
        data object FutureDay : DayCheck
        data object TooMany : DayCheck
    }

    fun canEdit(date: LocalDate, today: LocalDate): Boolean = !date.isAfter(today)

    fun checkDay(date: LocalDate, today: LocalDate, drafts: List<GratitudeDraft>): DayCheck {
        if (!canEdit(date, today)) return DayCheck.FutureDay
        if (drafts.count { !it.isEmpty } > MAX_PER_DAY) return DayCheck.TooMany
        val errors = drafts.withIndex()
            .mapNotNull { (index, draft) -> checkDraft(draft)?.let { index to it } }
            .toMap()
        if (errors.isNotEmpty()) return DayCheck.InvalidDrafts(errors)
        return DayCheck.Valid(drafts.filterNot { it.isEmpty }.map { it.copy(text = it.text.trim()) })
    }

    fun checkDraft(draft: GratitudeDraft): DraftError? = when {
        draft.isEmpty -> null
        draft.text.isBlank() -> DraftError.MISSING_TEXT
        draft.text.trim().length > MAX_TEXT_LENGTH -> DraftError.TEXT_TOO_LONG
        draft.recipientId == null -> DraftError.MISSING_RECIPIENT
        else -> null
    }
}

/** The whole journal at one point in time. */
data class JournalSnapshot(val labels: List<Label>, val gratitudes: List<Gratitude>)
