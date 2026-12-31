package io.github.davidbouyssel.gratitude.ui.calendar

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.davidbouyssel.gratitude.R
import io.github.davidbouyssel.gratitude.data.JournalRepository
import io.github.davidbouyssel.gratitude.domain.JournalRules
import io.github.davidbouyssel.gratitude.domain.MonthGrid
import io.github.davidbouyssel.gratitude.ui.common.GratitudeSummary
import io.github.davidbouyssel.gratitude.ui.common.currentLocale
import io.github.davidbouyssel.gratitude.ui.common.firstDayOfWeek
import io.github.davidbouyssel.gratitude.ui.common.longFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

@Composable
fun CalendarRoute(repository: JournalRepository, today: LocalDate, onOpenDay: (LocalDate) -> Unit) {
    val viewModel = viewModel { CalendarViewModel(repository, today) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    CalendarScreen(state, today, viewModel::select, viewModel::showMonth, onOpenDay)
}

@Composable
fun CalendarScreen(
    state: CalendarUiState,
    today: LocalDate,
    onSelect: (LocalDate) -> Unit = {},
    onShowMonth: (YearMonth) -> Unit = {},
    onOpenDay: (LocalDate) -> Unit = {},
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MonthHeader(state.month, canGoForward = state.month < YearMonth.from(today), onShowMonth)
            Month(state, today, onSelect)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    state.selected.longFormat(),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                FilledTonalButton({ onOpenDay(state.selected) }) {
                    val action = if (state.gratitudes.isEmpty()) R.string.calendar_write else R.string.calendar_edit
                    Text(stringResource(action))
                }
            }
            if (state.gratitudes.isEmpty()) {
                Text(stringResource(R.string.calendar_empty_day), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            state.gratitudes.forEach { GratitudeSummary(it, state.labels) }
        }
    }
}

@Composable
private fun MonthHeader(month: YearMonth, canGoForward: Boolean, onShowMonth: (YearMonth) -> Unit) {
    val locale = currentLocale()
    val title = month.atDay(1)
        .format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "yMMMM"), locale))
        .replaceFirstChar { it.titlecase(locale) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton({ onShowMonth(month.minusMonths(1)) }) {
            Icon(Icons.AutoMirrored.Default.KeyboardArrowLeft, stringResource(R.string.calendar_previous))
        }
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        IconButton({ onShowMonth(month.plusMonths(1)) }, enabled = canGoForward) {
            Icon(Icons.AutoMirrored.Default.KeyboardArrowRight, stringResource(R.string.calendar_next))
        }
    }
}

@Composable
private fun Month(state: CalendarUiState, today: LocalDate, onSelect: (LocalDate) -> Unit) {
    val locale = currentLocale()
    val firstDay = firstDayOfWeek()
    Column {
        // Each day already reads its full date aloud: the column headers would only be noise.
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
            MonthGrid.weekDays(firstDay).forEach { day ->
                Text(
                    day.getDisplayName(TextStyle.NARROW_STANDALONE, locale),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).padding(vertical = 8.dp),
                )
            }
        }
        MonthGrid.weeks(state.month, firstDay).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { date ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (date != null) {
                            DayCell(
                                date = date,
                                count = state.counts[date] ?: 0,
                                selected = date == state.selected,
                                isToday = date == today,
                                enabled = JournalRules.canEdit(date, today),
                                onClick = { onSelect(date) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    count: Int,
    selected: Boolean,
    isToday: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val description = stringResource(
        R.string.calendar_day_description,
        date.longFormat(),
        pluralStringResource(R.plurals.gratitude_count, count, count),
    )
    val content = if (selected) colors.onPrimary else colors.onSurface
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(2.dp)
            .clip(MaterialTheme.shapes.small)
            .background(if (selected) colors.primary else Color.Transparent)
            .then(if (isToday && !selected) Modifier.border(1.dp, colors.primary, MaterialTheme.shapes.small) else Modifier)
            .selectable(selected, enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .alpha(if (enabled) 1f else 0.4f)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            "${date.dayOfMonth}",
            style = MaterialTheme.typography.bodyLarge,
            color = content,
            modifier = Modifier.clearAndSetSemantics {},
        )
        Row(Modifier.height(6.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(count) {
                Box(Modifier.size(5.dp).background(if (selected) colors.onPrimary else colors.primary, CircleShape))
            }
        }
    }
}
