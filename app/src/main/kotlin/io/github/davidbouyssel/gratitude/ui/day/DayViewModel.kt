package io.github.davidbouyssel.gratitude.ui.day

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.davidbouyssel.gratitude.data.JournalRepository
import io.github.davidbouyssel.gratitude.domain.Gratitude
import io.github.davidbouyssel.gratitude.domain.GratitudeDraft
import io.github.davidbouyssel.gratitude.domain.JournalRules
import io.github.davidbouyssel.gratitude.domain.JournalRules.DayCheck
import io.github.davidbouyssel.gratitude.domain.JournalRules.DraftError
import io.github.davidbouyssel.gratitude.domain.Label
import io.github.davidbouyssel.gratitude.domain.LabelKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class DayUiState(
    val loaded: Boolean = false,
    /** Slots on screen: at least one, even when the day is empty. */
    val drafts: List<GratitudeDraft> = listOf(GratitudeDraft()),
    val errors: Map<Int, DraftError> = emptyMap(),
    val dirty: Boolean = false,
    val justSaved: Boolean = false,
    val recipients: List<Label> = emptyList(),
    val categories: List<Label> = emptyList(),
) {
    val canAdd: Boolean get() = drafts.size < JournalRules.MAX_PER_DAY
}

class DayViewModel(private val repository: JournalRepository, private val date: LocalDate) : ViewModel() {
    private val _state = MutableStateFlow(DayUiState())
    val state: StateFlow<DayUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            repository.observeLabels().collect { labels ->
                _state.update { state ->
                    state.copy(
                        recipients = labels.filter { it.kind == LabelKind.RECIPIENT },
                        categories = labels.filter { it.kind == LabelKind.CATEGORY },
                    )
                }
            }
        }
        viewModelScope.launch {
            // Follows imports and resets, but never overwrites what the user is typing.
            repository.observeDay(date).collect { day ->
                _state.update { if (it.dirty) it else it.copy(loaded = true, drafts = day.toDrafts()) }
            }
        }
    }

    fun update(index: Int, draft: GratitudeDraft) = edit { drafts ->
        drafts.mapIndexed { i, old ->
            if (i == index) draft.copy(text = draft.text.take(JournalRules.MAX_TEXT_LENGTH)) else old
        }
    }

    fun add() = edit { drafts -> if (drafts.size < JournalRules.MAX_PER_DAY) drafts + GratitudeDraft() else drafts }

    fun remove(index: Int) = edit { drafts ->
        drafts.filterIndexed { i, _ -> i != index }.ifEmpty { listOf(GratitudeDraft()) }
    }

    fun save() {
        viewModelScope.launch {
            when (val check = repository.saveDay(date, _state.value.drafts)) {
                is DayCheck.Valid -> {
                    val stored = repository.observeDay(date).first().toDrafts()
                    _state.update { it.copy(drafts = stored, errors = emptyMap(), dirty = false, justSaved = true) }
                }
                is DayCheck.InvalidDrafts -> _state.update { it.copy(errors = check.errors) }
                // The screen never offers these: a slot is missing or the day is not reachable.
                DayCheck.FutureDay, DayCheck.TooMany -> Unit
            }
        }
    }

    fun savedMessageShown() = _state.update { it.copy(justSaved = false) }

    private fun edit(change: (List<GratitudeDraft>) -> List<GratitudeDraft>) = _state.update {
        val drafts = change(it.drafts)
        // Errors already shown disappear as soon as they are fixed; new ones wait for "Save".
        val remaining = if (drafts.size != it.drafts.size) {
            emptyMap()
        } else {
            it.errors.filter { (index, error) -> JournalRules.checkDraft(drafts[index]) == error }
        }
        it.copy(drafts = drafts, errors = remaining, dirty = true, justSaved = false)
    }

    private fun List<Gratitude>.toDrafts() =
        map { GratitudeDraft(it.id, it.recipientId, it.text, it.categoryId) }.ifEmpty { listOf(GratitudeDraft()) }
}
