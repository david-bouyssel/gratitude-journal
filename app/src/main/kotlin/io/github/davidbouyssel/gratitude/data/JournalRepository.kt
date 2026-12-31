package io.github.davidbouyssel.gratitude.data

import androidx.room.withTransaction
import io.github.davidbouyssel.gratitude.domain.BuiltInLabels
import io.github.davidbouyssel.gratitude.domain.Gratitude
import io.github.davidbouyssel.gratitude.domain.GratitudeDraft
import io.github.davidbouyssel.gratitude.domain.JournalMerge
import io.github.davidbouyssel.gratitude.domain.JournalRules
import io.github.davidbouyssel.gratitude.domain.JournalRules.DayCheck
import io.github.davidbouyssel.gratitude.domain.JournalSnapshot
import io.github.davidbouyssel.gratitude.domain.Label
import io.github.davidbouyssel.gratitude.domain.LabelKind
import io.github.davidbouyssel.gratitude.domain.LabelRules
import io.github.davidbouyssel.gratitude.domain.MergeResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import java.time.LocalDate
import java.util.UUID

/** The only door to the journal data. Rules are enforced here, whatever the screen calling it. */
class JournalRepository(
    private val database: JournalDatabase,
    private val today: () -> LocalDate = LocalDate::now,
) {
    private val dao = database.dao()

    fun observeDay(date: LocalDate): Flow<List<Gratitude>> =
        dao.observeDay(date).map { rows -> rows.map { it.toDomain() } }

    /** Number of gratitudes per day; days without any are absent. */
    fun observeCounts(from: LocalDate, to: LocalDate): Flow<Map<LocalDate, Int>> =
        dao.observeCounts(from, to).map { rows -> rows.associate { it.date to it.count } }

    fun observeAll(): Flow<List<Gratitude>> = dao.observeAll().map { rows -> rows.map { it.toDomain() } }

    /** Hidden labels included: past gratitudes still need their name. */
    fun observeLabels(): Flow<List<Label>> =
        dao.observeLabels().onStart { ensureBuiltInLabels() }.map { rows -> rows.map { it.toDomain() } }

    fun observeUsedLabelIds(): Flow<Set<String>> = dao.observeUsedLabelIds().map { it.toSet() }

    suspend fun hasEntryOn(date: LocalDate): Boolean = dao.countOn(date) > 0

    /** Replaces the whole day by [drafts] if they respect the rules; otherwise nothing is written. */
    suspend fun saveDay(date: LocalDate, drafts: List<GratitudeDraft>): DayCheck {
        val check = JournalRules.checkDay(date, today(), drafts)
        if (check is DayCheck.Valid) {
            database.withTransaction {
                ensureBuiltInLabels()
                dao.deleteDay(date)
                dao.insertGratitudes(
                    check.drafts.mapIndexed { index, draft ->
                        GratitudeEntity(
                            id = draft.id ?: newId(),
                            date = date,
                            position = index,
                            recipientId = checkNotNull(draft.recipientId),
                            text = draft.text,
                            categoryId = draft.categoryId,
                        )
                    },
                )
            }
        }
        return check
    }

    /** The caller has already checked [name] with [LabelRules] against the names on screen. */
    suspend fun addLabel(kind: LabelKind, name: String): Label {
        val label = Label(id = newId(), kind = kind, customName = LabelRules.clean(name))
        dao.insertLabels(listOf(label.toEntity()))
        return label
    }

    suspend fun renameLabel(id: String, name: String) = dao.rename(id, LabelRules.clean(name))

    suspend fun setLabelHidden(id: String, hidden: Boolean) = dao.setHidden(id, hidden)

    /** @return false when the label is built-in or already used: it can only be hidden. */
    suspend fun deleteLabel(id: String): Boolean = dao.deleteUnusedCustom(id) > 0

    suspend fun snapshot(): JournalSnapshot = database.withTransaction {
        ensureBuiltInLabels()
        JournalSnapshot(dao.allLabels().map { it.toDomain() }, dao.allGratitudes().map { it.toDomain() })
    }

    /** Adds [incoming] to the journal without changing anything already there. All or nothing. */
    suspend fun merge(incoming: JournalSnapshot): MergeResult = database.withTransaction {
        val result = JournalMerge.merge(snapshot(), incoming, ::newId)
        dao.insertLabels(result.newLabels.map { it.toEntity() })
        dao.insertGratitudes(result.newGratitudes.map { it.toEntity() })
        result
    }

    /** Erases the journal and puts [incoming] in its place. All or nothing. */
    suspend fun replaceAll(incoming: JournalSnapshot) = database.withTransaction {
        // Merging into an empty journal applies the same rules and id checks as a real merge.
        val result = JournalMerge.merge(JournalSnapshot(BuiltInLabels.all, emptyList()), incoming, ::newId)
        dao.deleteAllGratitudes()
        dao.deleteAllLabels()
        ensureBuiltInLabels()
        incoming.labels.filter { it.isBuiltIn }.forEach { dao.setHidden(it.id, it.hidden) }
        dao.insertLabels(result.newLabels.map { it.toEntity() })
        dao.insertGratitudes(result.newGratitudes.map { it.toEntity() })
    }

    /** Also adds the labels introduced by a newer version of the app. */
    private suspend fun ensureBuiltInLabels() = dao.insertLabels(BuiltInLabels.all.map { it.toEntity() })

    private fun newId() = UUID.randomUUID().toString()
}

internal fun GratitudeEntity.toDomain() = Gratitude(id, date, position, recipientId, text, categoryId)
internal fun Gratitude.toEntity() = GratitudeEntity(id, date, position, recipientId, text, categoryId)
internal fun LabelEntity.toDomain() = Label(id, kind, customName, hidden, sortOrder)
internal fun Label.toEntity() = LabelEntity(id, kind, customName, hidden, sortOrder)
