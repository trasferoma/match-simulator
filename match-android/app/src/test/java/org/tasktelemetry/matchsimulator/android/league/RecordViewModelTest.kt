package org.tasktelemetry.matchsimulator.android.league

import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.asCoroutineDispatcher
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.ChoosingTeam
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Coach
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Home
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.LeagueGenerated
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.MarketPlayerSheet
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Playing
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.RecordBoard
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.RecordNewsSheet
import org.tasktelemetry.matchsimulator.engine.state.Score
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory
import org.tasktelemetry.matchsimulator.league.management.morale.TrainingChoice
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.presentation.LeaguePresenter
import org.tasktelemetry.matchsimulator.league.records.BackfillStatus
import org.tasktelemetry.matchsimulator.league.records.CareerProgress
import org.tasktelemetry.matchsimulator.league.records.RecordBook
import org.tasktelemetry.matchsimulator.league.records.RecordHolder
import org.tasktelemetry.matchsimulator.league.records.RecordKey
import org.tasktelemetry.matchsimulator.league.records.RecordKind
import org.tasktelemetry.matchsimulator.league.records.RecordMark
import org.tasktelemetry.matchsimulator.league.save.RecordBookWriter
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator
import org.tasktelemetry.matchsimulator.league.simulation.UserMatchPlanner

private const val SETTLE_SECONDS = 30L
private const val SEED = 12345L
private const val BEATABLE_MORALE_TENTHS = -1000
private const val SHEETS_AFTER_A_MATCH = 5
private const val UNREADABLE_CONTENT = "questo non e' un libro dei record"

enum class EvaluationMoment {
    AFTER_THE_MATCH,
    AFTER_A_PURCHASE,
    AFTER_A_TRAINING_CHOICE,
}

@Timeout(180)
class RecordViewModelTest {

    @TempDir
    lateinit var directory: File

    private val executor = Executors.newSingleThreadExecutor()
    private val worker = executor.asCoroutineDispatcher()
    private val savedFiles = CopyOnWriteArrayList<String>()

    @Volatile
    private var bookWriteFailures = 0
    private lateinit var repository: InMemorySeasonRepository
    private lateinit var model: LeagueViewModel

    private val bookFile: File get() = File(directory, "record.json")

    @AfterEach
    fun stopTheWorker() {
        executor.shutdownNow()
    }

    @Test
    fun anUnreadableBookIsLeftUntouchedWhileTheRoundClosesAndThePageWarns() {
        bookFile.writeText(UNREADABLE_CONTENT)
        openSaved(seasonWithEconomyInProgress())

        playTheNextMatch()
        model.leaveResult()
        settle()
        val afterTheMatch = state()
        returnHome()
        openTheRecords()

        val saved = repository.savedSeason()
        assertThat(bookFile.readText()).isEqualTo(UNREADABLE_CONTENT)
        assertThat(saved.closedRoundCount()).isEqualTo(1)
        assertThat(saved.careerProgress().matchesPlayed()).isEqualTo(1)
        assertThat(afterTheMatch).isNotInstanceOf(RecordNewsSheet::class.java)
        assertThat(stateAs<RecordBoard>().view.notice()).isNotBlank()
        assertThat(stateAs<RecordBoard>().view.reset()).isPresent()
    }

    @Test
    fun theConfirmedResetKeepsACopyBesideTheOlderOneAndRestartsFromAnEmptyBook() {
        val olderCopy = File(directory, "record-illeggibile-1.json")
        olderCopy.writeText("copia precedente")
        bookFile.writeText(UNREADABLE_CONTENT)
        openSaved(seasonWithEconomyInProgress())
        openTheRecords()

        model.requestRecordReset()
        model.confirmRecordReset()
        settle()

        assertThat(olderCopy.readText()).isEqualTo("copia precedente")
        assertThat(File(directory, "record-illeggibile-2.json").readText()).isEqualTo(UNREADABLE_CONTENT)
        assertThat(FileRecordBookRepository(directory).load()).isEqualTo(RecordBook.empty())
        assertThat(stateAs<RecordBoard>().view.reset()).isEmpty()
        assertThat(stateAs<RecordBoard>().view.notice()).isEmpty()
    }

    @Test
    fun aBookThatCannotBeSavedDoesNotStopTheRoundAndIsWrittenAtTheFollowingSave() {
        bookWriteFailures = 1
        openSaved(seasonWithEconomyInProgress())

        playTheNextMatch()
        model.leaveResult()
        settle()
        val savedAfterTheMatch = repository.savedSeason()
        val bookExistedAfterTheMatch = bookFile.exists()
        returnHome()
        openTheRecords()
        val noticeAfterTheFailure = stateAs<RecordBoard>().view.notice()
        returnHome()
        saveWithoutAnyRecordMoment()
        returnHome()
        openTheRecords()

        assertThat(savedAfterTheMatch.closedRoundCount()).isEqualTo(1)
        assertThat(savedAfterTheMatch.careerProgress().matchesPlayed()).isEqualTo(1)
        assertThat(bookExistedAfterTheMatch).isFalse()
        assertThat(noticeAfterTheFailure).isNotBlank()
        assertThat(FileRecordBookRepository(directory).load().entries()).isNotEmpty()
        assertThat(stateAs<RecordBoard>().view.notice()).isEmpty()
    }

    @ParameterizedTest
    @EnumSource(EvaluationMoment::class)
    fun aBrokenRecordIsAnnouncedOnOnePageThatLeadsToThePreviousDestination(moment: EvaluationMoment) {
        writeABookWhoseMoraleIsEasilyBeaten()

        when (moment) {
            EvaluationMoment.AFTER_THE_MATCH -> finishAMatch()
            EvaluationMoment.AFTER_A_PURCHASE -> buyTheFirstMarketPlayer()
            EvaluationMoment.AFTER_A_TRAINING_CHOICE -> chooseToRest()
        }
        val announced = stateAs<RecordNewsSheet>()
        model.continueAfterRecordNews()
        settle()

        assertThat(announced.view.groups()).isNotEmpty()
        assertThat(announced.next).isNotInstanceOf(RecordNewsSheet::class.java)
        assertThat(state()).isEqualTo(announced.next)
        when (moment) {
            EvaluationMoment.AFTER_THE_MATCH -> Unit
            EvaluationMoment.AFTER_A_PURCHASE -> assertThat(state()).isInstanceOf(MarketPlayerSheet::class.java)
            EvaluationMoment.AFTER_A_TRAINING_CHOICE -> assertThat(state()).isInstanceOf(Coach::class.java)
        }
    }

    @Test
    fun anOlderSaveWritesTheBookBeforeTheSeasonWithoutAnyPageAndRedoingItChangesNothing() {
        val older = olderSave()

        openSaved(older)
        val firstScreen = state()
        val savingOrder = savedFiles.toList()
        val firstBook = FileRecordBookRepository(directory).load()
        val firstBackfill = repository.savedSeason().careerProgress().backfill()
        openSaved(older)

        assertThat(firstScreen).isInstanceOf(Home::class.java)
        assertThat(savingOrder).containsExactly("book", "season")
        assertThat(firstBackfill).isEqualTo(BackfillStatus.NONE)
        assertThat(firstBook.entries()).isNotEmpty()
        assertThat(FileRecordBookRepository(directory).load()).isEqualTo(firstBook)
    }

    @Test
    fun theBookPartOfAnOlderSaveWaitsWhileTheBookCannotBeSaved() {
        bookWriteFailures = 1
        openSaved(olderSave())
        val waiting = repository.savedSeason().careerProgress().backfill()

        saveWithoutAnyRecordMoment()

        assertThat(waiting).isEqualTo(BackfillStatus.BOOK_ONLY)
        assertThat(repository.savedSeason().careerProgress().backfill()).isEqualTo(BackfillStatus.NONE)
        assertThat(FileRecordBookRepository(directory).load().entries()).isNotEmpty()
    }

    @Test
    fun theBookPartOfAnOlderSaveWaitsForTheResetOfAnUnreadableBook() {
        bookFile.writeText(UNREADABLE_CONTENT)
        openSaved(olderSave())
        val waiting = repository.savedSeason().careerProgress().backfill()

        openTheRecords()
        model.requestRecordReset()
        model.confirmRecordReset()
        settle()

        assertThat(waiting).isEqualTo(BackfillStatus.BOOK_ONLY)
        assertThat(repository.savedSeason().careerProgress().backfill()).isEqualTo(BackfillStatus.NONE)
        assertThat(FileRecordBookRepository(directory).load().entries()).isNotEmpty()
    }

    @Test
    fun aNewGameOverAnOlderSaveKeepsItsRecordsBeforeOverwritingIt() {
        newModel(olderSave())

        generateOverTheSave()

        assertThat(FileRecordBookRepository(directory).load().entries()).isNotEmpty()
        assertThat(repository.saveAttemptCount).isZero()
    }

    @Test
    fun aNewGameOverAnUnreadableSaveIsGeneratedAndLeavesTheBookAsItWas() {
        newModel(olderSave())
        repository.failLoadingWith(InMemorySeasonRepository.corruptedFileFailure())

        generateOverTheSave()

        assertThat(state()).isInstanceOf(LeagueGenerated::class.java)
        assertThat((state() as LeagueGenerated).choosing).isInstanceOf(ChoosingTeam::class.java)
        assertThat(bookFile).doesNotExist()
    }

    @Test
    fun aSecondNewGameAnnouncesTheRecordsItBreaksOfTheFirstOne() {
        val divisions = LeagueFactory.standard().bundled().groups()
        startNewGameWith(divisions.first().teamNames().first())

        startNewGameWith(divisions.last().teamNames().first())

        assertThat(state()).isInstanceOf(RecordNewsSheet::class.java)
    }

    private fun olderSave(): Season {
        val season = seasonWithEconomyInProgress()
        LeagueSimulator.standard().simulateRound(season)
        val awaiting = CareerProgress.awaitingBackfill(false)
        season.recordCareerProgress(awaiting)
        return season
    }

    private fun writeABookWhoseMoraleIsEasilyBeaten() {
        val key = RecordKey.of(RecordKind.HIGHEST_MORALE)
        val holder = RecordHolder.of("Atletico Rovigo", 1)
        val mark = RecordMark(BEATABLE_MORALE_TENTHS, holder, "another-career")
        val book = RecordBook.of(mapOf(key to mark))
        FileRecordBookRepository(directory).save(book)
    }

    private fun finishAMatch() {
        openSaved(seasonWithEconomyInProgress())
        playTheNextMatch()
        model.leaveResult()
        settle()
    }

    private fun buyTheFirstMarketPlayer() {
        openSaved(seasonWithOpenMarket())
        model.openMarket()
        settle()
        val playerId = (state() as LeagueScreenState.Market).view.lines().first().playerId()
        model.openMarketPlayer(playerId)
        model.buyPlayer()
        settle()
    }

    private fun chooseToRest() {
        openSaved(seasonWithEconomyInProgress())
        model.openCoach()
        model.requestTraining(TrainingChoice.REST)
        model.confirmTraining()
        settle()
    }

    private fun startNewGameWith(teamName: String) {
        newModel(saved = null)
        model.start(LeagueStart.BUNDLED)
        model.finishGenerationIntro()
        model.selectTeam(teamName)
        model.confirmTeam()
        settle()
    }

    private fun newModel(saved: Season?) {
        repository = InMemorySeasonRepository(saved) { savedFiles.add("season") }
        val books = FileRecordBookRepository(directory, write = ::writeBook)
        val newLeagues = NewLeagueFactory(LeagueFactory.standard()) { SEED }
        val progression = SeasonProgression.standard()
        val presenter = LeaguePresenter.italian()
        val planner = UserMatchPlanner.standard()
        model = LeagueViewModel(
            repository,
            newLeagues,
            progression,
            presenter,
            planner,
            worker,
            recordBooks = books,
        )
    }

    private fun writeBook(book: RecordBook, output: OutputStream) {
        if (bookWriteFailures > 0) {
            bookWriteFailures -= 1
            throw IOException("the disk is full")
        }
        savedFiles.add("book")
        RecordBookWriter().write(book, output)
    }

    private fun openSaved(saved: Season) {
        newModel(saved)
        model.continueSaved()
        settle()
    }

    private fun generateOverTheSave() {
        model.start(LeagueStart.BUNDLED)
        model.confirmOverwrite()
        settle()
    }

    private fun playTheNextMatch() {
        model.openNextMatch()
        model.play()
        settle()
        val playing = stateAs<Playing>()
        model.finishMatch(playing.matchKey, summaryOf(Score(1, 0)))
        settle()
    }

    private fun returnHome() {
        repeat(SHEETS_AFTER_A_MATCH) {
            if (state() !is Home) {
                model.back()
                settle()
            }
        }
    }

    private fun saveWithoutAnyRecordMoment() {
        val opponent = LeagueFactory.standard().bundled().groups().first().teamNames()[1]
        model.openStandings()
        model.openTeamDetail(opponent)
        model.toggleTracking()
        settle()
    }

    private fun openTheRecords() {
        model.openRecords()
        settle()
    }

    private fun state(): LeagueScreenState = model.state.value

    private inline fun <reified T : LeagueScreenState> stateAs(): T {
        val current = model.state.value
        assertThat(current).isInstanceOf(T::class.java)
        return current as T
    }

    private fun settle() {
        executor.submit(Runnable {}).get(SETTLE_SECONDS, TimeUnit.SECONDS)
    }
}
