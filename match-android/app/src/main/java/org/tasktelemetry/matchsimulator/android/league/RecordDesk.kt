package org.tasktelemetry.matchsimulator.android.league

import java.util.logging.Level
import java.util.logging.Logger
import kotlin.random.Random
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.presentation.RecordBookStatus
import org.tasktelemetry.matchsimulator.league.records.BrokenRecord
import org.tasktelemetry.matchsimulator.league.records.RecordBook
import org.tasktelemetry.matchsimulator.league.records.RecordBookUpdate
import org.tasktelemetry.matchsimulator.league.records.RecordKeeper
import org.tasktelemetry.matchsimulator.league.simulation.UserMatch
import org.tasktelemetry.matchsimulator.summary.MatchSummary

class RecordDesk(
    private val repository: RecordBookRepository,
    private val keeper: RecordKeeper = RecordKeeper.standard(),
    private val generateCareerId: () -> Long = Random.Default::nextLong,
) {

    private var heldBook: RecordBook = RecordBook.empty()
    private var loadedStatus: RecordBookStatus? = null
    private var hasUnsavedChanges = false
    private var seedingAwaitsSave = false

    val status: RecordBookStatus
        get() = loadedStatus ?: loadBook()

    val book: RecordBook
        get() {
            if (loadedStatus == null) {
                loadBook()
            }
            return heldBook
        }

    fun openCareer(season: Season) {
        val careerId = newCareerId()
        val identified = season.careerProgress().withCareerIdIfUnassigned(careerId)
        season.recordCareerProgress(identified)
    }

    fun afterUserMatch(season: Season, match: UserMatch, summary: MatchSummary): List<BrokenRecord> =
        evaluate { current -> keeper.afterUserMatch(season, match, summary, current) }

    fun afterClubChange(season: Season): List<BrokenRecord> =
        evaluate { current -> keeper.afterClubChange(season, current) }

    fun initialize(season: Season) {
        seedingAwaitsSave = false
        val unreadable = status == RecordBookStatus.UNREADABLE
        val current = book
        val seeding = runCatching { keeper.initialize(season, current) }
        val seeded = seeding.getOrElse { failure -> return report("the records were not initialized", failure) }
        if (unreadable) {
            return
        }
        hold(seeded)
        seedingAwaitsSave = true
    }

    fun save(season: Season) {
        if (hasUnsavedChanges) {
            writeBook()
        }
        if (seedingAwaitsSave && !hasUnsavedChanges) {
            val seededProgress = season.careerProgress().withBookSeeded()
            season.recordCareerProgress(seededProgress)
            seedingAwaitsSave = false
        }
    }

    fun reset(): Boolean {
        if (status != RecordBookStatus.UNREADABLE) {
            return false
        }
        val settingAside = runCatching { repository.setAsideUnreadableBook() }
        val failure = settingAside.exceptionOrNull()
        if (failure != null) {
            report("the unreadable record book was not set aside", failure)
            return false
        }
        heldBook = RecordBook.empty()
        loadedStatus = RecordBookStatus.READABLE
        hasUnsavedChanges = true
        return true
    }

    private fun newCareerId(): Long =
        generateSequence(generateCareerId).first { careerId -> careerId != UNASSIGNED_CAREER }

    private fun evaluate(moment: (RecordBook) -> RecordBookUpdate): List<BrokenRecord> {
        val unreadable = status == RecordBookStatus.UNREADABLE
        val current = book
        val evaluation = runCatching { moment(current) }
        val update = evaluation.getOrElse { failure ->
            report("the records were not evaluated", failure)
            return emptyList()
        }
        if (unreadable) {
            return emptyList()
        }
        hold(update.book())
        return update.broken()
    }

    private fun hold(updated: RecordBook) {
        if (updated == heldBook) {
            return
        }
        heldBook = updated
        hasUnsavedChanges = true
    }

    private fun loadBook(): RecordBookStatus {
        val loading = runCatching { repository.load() }
        val failure = loading.exceptionOrNull()
        val status = if (failure == null) RecordBookStatus.READABLE else RecordBookStatus.UNREADABLE
        if (failure != null) {
            report("the record book cannot be read", failure)
        }
        heldBook = loading.getOrElse { RecordBook.empty() }
        loadedStatus = status
        return status
    }

    private fun writeBook() {
        val writing = runCatching { repository.save(heldBook) }
        val failure = writing.exceptionOrNull()
        if (failure != null) {
            report("the record book was not saved", failure)
            loadedStatus = RecordBookStatus.NOT_SAVED
            return
        }
        hasUnsavedChanges = false
        loadedStatus = RecordBookStatus.READABLE
    }

    private fun report(problem: String, failure: Throwable) {
        logger.log(Level.WARNING, problem, failure)
    }

    private companion object {
        const val UNASSIGNED_CAREER = 0L
        val logger: Logger = Logger.getLogger(RecordDesk::class.java.name)
    }
}
