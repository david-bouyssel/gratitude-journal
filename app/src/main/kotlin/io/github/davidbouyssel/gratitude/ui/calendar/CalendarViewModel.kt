package io.github.davidbouyssel.gratitude.ui.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.davidbouyssel.gratitude.data.JournalRepository
import io.github.davidbouyssel.gratitude.domain.Gratitude
import io.github.davidbouyssel.gratitude.domain.Label
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.time.YearMonth

data class CalendarUiState(
    val month: YearMonth,
    val selected: LocalDate,
    val counts: Map<LocalDate, Int> = emptyMap(),
    val gratitudes: List<Gratitude> = emptyList(),
    val labels: Map<String, Label> = emptyMap(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModel(repository: JournalRepository, today: LocalDate) : ViewModel() {
    private data class Position(val month: YearMonth, val selected: LocalDate)

    private val position = MutableStateFlow(Position(YearMonth.from(today), today))

    private val counts = position.map { it.month }.distinctUntilChanged()
        .flatMapLatest { repository.observeCounts(it.atDay(1), it.atEndOfMonth()) }
    private val gratitudes = position.map { it.selected }.distinctUntilChanged()
        .flatMapLatest { repository.observeDay(it) }

    val state: StateFlow<CalendarUiState> =
        combine(position, counts, gratitudes, repository.observeLabels()) { position, counts, gratitudes, labels ->
            CalendarUiState(
                month = position.month,
                selected = position.selected,
                counts = counts,
                // While another day loads, never show the previous day's texts under the new date.
                gratitudes = gratitudes.filter { it.date == position.selected },
                labels = labels.associateBy { it.id },
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CalendarUiState(YearMonth.from(today), today))

    fun select(date: LocalDate) = position.update { it.copy(selected = date) }

    fun showMonth(month: YearMonth) = position.update { it.copy(month = month) }
}
