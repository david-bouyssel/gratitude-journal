package io.github.davidbouyssel.gratitude.ui.stats

import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.davidbouyssel.gratitude.R
import io.github.davidbouyssel.gratitude.data.JournalRepository
import io.github.davidbouyssel.gratitude.domain.Count
import io.github.davidbouyssel.gratitude.domain.Label
import io.github.davidbouyssel.gratitude.domain.PeriodStats
import io.github.davidbouyssel.gratitude.domain.Regularity
import io.github.davidbouyssel.gratitude.domain.Statistics
import io.github.davidbouyssel.gratitude.domain.StatsPeriod
import io.github.davidbouyssel.gratitude.ui.common.currentLocale
import io.github.davidbouyssel.gratitude.ui.common.displayName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class StatsUiState(
    val period: StatsPeriod,
    val regularity: Regularity,
    val stats: PeriodStats,
    val labels: Map<String, Label>,
    val journalEmpty: Boolean,
)

class StatsViewModel(repository: JournalRepository, today: LocalDate) : ViewModel() {
    val period = MutableStateFlow(StatsPeriod.MONTH)

    val state = combine(repository.observeAll(), repository.observeLabels(), period) { all, labels, period ->
        StatsUiState(
            period = period,
            regularity = Statistics.regularity(all, today),
            stats = Statistics.period(all, today, period),
            labels = labels.associateBy { it.id },
            journalEmpty = all.isEmpty(),
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun StatsRoute(repository: JournalRepository, today: LocalDate) {
    val viewModel = viewModel(key = "stats-$today") { StatsViewModel(repository, today) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    state?.let { StatsScreen(it, onPeriod = { period -> viewModel.period.value = period }) }
}

@get:StringRes
private val StatsPeriod.label: Int
    get() = when (this) {
        StatsPeriod.MONTH -> R.string.stats_period_month
        StatsPeriod.YEAR -> R.string.stats_period_year
        StatsPeriod.ALL -> R.string.stats_period_all
    }

@Composable
fun StatsScreen(state: StatsUiState, onPeriod: (StatsPeriod) -> Unit = {}) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                stringResource(R.string.tab_stats),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )
            if (state.journalEmpty) {
                Text(stringResource(R.string.stats_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
                return@Column
            }
            RegularitySection(state.regularity)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatsPeriod.entries.forEach { period ->
                    FilterChip(period == state.period, { onPeriod(period) }, { Text(stringResource(period.label)) })
                }
            }
            PeriodSection(state.stats, state.labels)
        }
    }
}

@Composable
private fun RegularitySection(regularity: Regularity) {
    Tiles(
        stringResource(R.string.stats_streak) to days(regularity.currentStreak),
        stringResource(R.string.stats_best_streak) to days(regularity.bestStreak),
    )
    val locale = currentLocale()
    val format = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "yMMM"), locale)
    BarCard(
        stringResource(R.string.stats_months),
        regularity.months.map { it.key.atDay(1).format(format) to it.count },
    )
}

@Composable
private fun PeriodSection(stats: PeriodStats, labels: Map<String, Label>) {
    if (stats.gratitudes == 0) {
        Text(stringResource(R.string.stats_period_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    Tiles(
        stringResource(R.string.stats_days) to "${stats.days}",
        stringResource(R.string.stats_gratitudes) to "${stats.gratitudes}",
    )
    BarCard(stringResource(R.string.stats_who), topRows(stats.recipients) { labels[it]?.displayName().orEmpty() })
    // Without a single category chosen, this card would only say "No category".
    if (stats.categories.any { it.key != null }) {
        val none = stringResource(R.string.day_category_none)
        BarCard(
            stringResource(R.string.stats_categories),
            topRows(stats.categories) { id -> if (id == null) none else labels[id]?.displayName().orEmpty() },
        )
    }
    if (stats.words.isNotEmpty()) {
        BarCard(stringResource(R.string.stats_words), stats.words.map { it.key to it.count })
    }
}

@Composable
private fun days(count: Int) = pluralStringResource(R.plurals.day_count, count, count)

/** The first rows by name, the rest added up under "Others". */
@Composable
private fun <T> topRows(counts: List<Count<T>>, name: @Composable (T) -> String): List<Pair<String, Int>> {
    val shown = if (counts.size <= MAX_ROWS) counts else counts.take(MAX_ROWS - 1)
    val rest = counts.drop(shown.size).sumOf { it.count }
    val rows = shown.map { name(it.key) to it.count }
    return if (rest == 0) rows else rows + (stringResource(R.string.stats_others) to rest)
}

private const val MAX_ROWS = 7

@Composable
private fun Tiles(vararg tiles: Pair<String, String>) {
    Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        tiles.forEach { (label, value) ->
            Card(
                Modifier.weight(1f).fillMaxHeight().semantics(mergeDescendants = true) {},
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(value, style = MaterialTheme.typography.headlineSmall)
                }
            }
        }
    }
}

/**
 * Horizontal bars, one color: length alone carries the quantity. Name and value are always
 * written next to the bar, so nothing depends on seeing it.
 */
@Composable
private fun BarCard(title: String, rows: List<Pair<String, Int>>) {
    val max = rows.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: return
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            rows.forEach { (name, count) ->
                Column(
                    Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row {
                        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Text("$count", style = MaterialTheme.typography.bodyMedium)
                    }
                    Box(
                        Modifier
                            .fillMaxWidth(count.toFloat() / max)
                            .height(8.dp)
                            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp)),
                    )
                }
            }
        }
    }
}
