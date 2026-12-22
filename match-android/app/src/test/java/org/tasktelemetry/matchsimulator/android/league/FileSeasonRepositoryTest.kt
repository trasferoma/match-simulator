package org.tasktelemetry.matchsimulator.android.league

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.Optional
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.tasktelemetry.matchsimulator.android.NaturalLineups
import org.tasktelemetry.matchsimulator.league.availability.Absence
import org.tasktelemetry.matchsimulator.league.availability.AbsenceCause
import org.tasktelemetry.matchsimulator.league.availability.Absences
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory
import org.tasktelemetry.matchsimulator.league.history.SeasonHistory
import org.tasktelemetry.matchsimulator.league.history.SeasonRecord
import org.tasktelemetry.matchsimulator.league.leaders.PodiumSelector
import org.tasktelemetry.matchsimulator.league.model.Cup
import org.tasktelemetry.matchsimulator.league.model.MatchResult
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.presentation.LeaguePresenter
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger
import org.tasktelemetry.matchsimulator.league.save.InvalidSaveFileException
import org.tasktelemetry.matchsimulator.league.save.SaveFileProblem
import org.tasktelemetry.matchsimulator.league.save.SeasonWriter
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator
import org.tasktelemetry.matchsimulator.league.transition.FirstSeasonStarter
import org.tasktelemetry.matchsimulator.league.transition.NextSeasonStarter

private const val ABSENCE_ROUNDS = 2
private const val SECOND_SEASON = 2

class FileSeasonRepositoryTest {

    @TempDir
    lateinit var root: File

    private lateinit var saveDirectory: File
    private lateinit var saveFile: File
    private lateinit var temporaryFile: File

    @BeforeEach
    fun locateTheSaveFiles() {
        saveDirectory = File(root, "campionato")
        saveFile = File(saveDirectory, "stagione.json")
        temporaryFile = File(saveDirectory, "stagione.json.tmp")
    }

    @Test
    fun withoutAFileThereIsNoSave() {
        val repository = FileSeasonRepository(saveDirectory)

        assertThat(repository.hasSave()).isFalse()
    }

    @Test
    fun savingCreatesTheDirectoryAndTheSavedSeasonReadsBackEqual() {
        val repository = FileSeasonRepository(saveDirectory)
        val season = seasonWithOneClosedRound()

        repository.save(season)
        val loaded = repository.load()

        assertThat(repository.hasSave()).isTrue()
        assertThat(bytesOf(loaded)).isEqualTo(bytesOf(season))
        assertThat(loaded.closedRoundCount()).isEqualTo(1)
    }

    @Test
    fun theAbsencesAndTheRememberedLineupSurviveTheRoundTrip() {
        val repository = FileSeasonRepository(saveDirectory)
        val season = seasonWithAbsenceAndLineup()

        repository.save(season)
        val loaded = repository.load()

        assertThat(loaded.absences()).isEqualTo(season.absences())
        assertThat(loaded.absences().entries()).hasSize(1)
        assertThat(loaded.userLineup()).isEqualTo(season.userLineup())
        assertThat(loaded.userLineup()).isPresent()
        assertThat(bytesOf(loaded)).isEqualTo(bytesOf(season))
    }

    @Test
    fun theTemporaryFileIsGoneAfterASuccessfulSave() {
        val repository = FileSeasonRepository(saveDirectory)

        repository.save(seasonWithOneClosedRound())

        assertThat(temporaryFile).doesNotExist()
        assertThat(saveDirectory.list()).containsExactly("stagione.json")
    }

    @Test
    fun aSecondSaveReplacesTheFirst() {
        val repository = FileSeasonRepository(saveDirectory)
        val season = seasonWithOneClosedRound()
        repository.save(season)
        LeagueSimulator.standard().simulateRound(season)

        repository.save(season)

        assertThat(repository.load().closedRoundCount()).isEqualTo(2)
        assertThat(temporaryFile).doesNotExist()
    }

    @Test
    fun aWriterFailingHalfwayLeavesThePreviousFileUntouchedAndNoTemporaryFile() {
        val season = seasonWithOneClosedRound()
        FileSeasonRepository(saveDirectory).save(season)
        val previousBytes = saveFile.readBytes()
        val failing = FileSeasonRepository(saveDirectory, write = this::writeHalfThenFail)

        assertThatThrownBy { failing.save(season) }
            .isInstanceOf(IllegalStateException::class.java)
            .hasMessage("the disk is full")

        assertThat(saveFile.readBytes()).isEqualTo(previousBytes)
        assertThat(temporaryFile).doesNotExist()
    }

    @Test
    fun aWriterFailingOnTheFirstSaveLeavesNoFileAtAll() {
        val failing = FileSeasonRepository(saveDirectory, write = this::writeHalfThenFail)

        assertThatThrownBy { failing.save(seasonWithOneClosedRound()) }
            .isInstanceOf(IllegalStateException::class.java)

        assertThat(saveFile).doesNotExist()
        assertThat(temporaryFile).doesNotExist()
        assertThat(failing.hasSave()).isFalse()
    }

    @Test
    fun aFailureWhileReplacingTheSaveFileRemovesTheTemporaryFile() {
        val blockingDirectory = File(saveFile, "occupied")
        blockingDirectory.mkdirs()
        val repository = FileSeasonRepository(saveDirectory)

        assertThatThrownBy { repository.save(seasonWithOneClosedRound()) }
            .isInstanceOf(IOException::class.java)

        assertThat(temporaryFile).doesNotExist()
        assertThat(blockingDirectory).isDirectory()
    }

    @Test
    fun loadingWithoutAFileFails() {
        val repository = FileSeasonRepository(saveDirectory)

        assertThatThrownBy { repository.load() }.isInstanceOf(IllegalStateException::class.java)
    }

    @Test
    fun aFileThatIsNotJsonIsRefusedAndLeftIdentical() {
        val content = "questo non è un salvataggio".toByteArray()

        val problem = problemOfLoadingTheFileWith(content)

        assertThat(problem).isEqualTo(SaveFileProblem.NOT_JSON)
        assertThat(saveFile.readBytes()).isEqualTo(content)
        assertThat(temporaryFile).doesNotExist()
    }

    @Test
    fun aSeasonWithTheCupInProgressReadsBackEqual() {
        val repository = FileSeasonRepository(saveDirectory)
        val season = seasonWithTheFirstCupTurnClosed()

        repository.save(season)
        val loaded = repository.load()

        assertThat(loaded.cupSurvivors()).isEqualTo(season.cupSurvivors())
        assertThat(loaded.cupSurvivors().size).isLessThan(teamCountOf(season))
        assertThat(bytesOf(loaded)).isEqualTo(bytesOf(season))
    }

    @Test
    fun aSeasonWithTheArchivedPodiumsReadsBackEqualWithTheLedgerAndThePodiums() {
        val repository = FileSeasonRepository(saveDirectory)
        val season = seasonWithArchivedPodiums()

        repository.save(season)
        val loaded = repository.load()

        assertThat(loaded.tallies()).isEqualTo(season.tallies())
        assertThat(loaded.history()).isEqualTo(season.history())
        assertThat(loaded.history().records().single().podiums().groups()).isNotEmpty()
        assertThat(bytesOf(loaded)).isEqualTo(bytesOf(season))
    }

    @Test
    fun aSeasonWithTheEconomyIsSavedInFormatElevenAndReadsBackWithContractsAndAccounts() {
        val repository = FileSeasonRepository(saveDirectory)
        val season = seasonWithEconomyInProgress()

        repository.save(season)
        val loaded = repository.load()

        assertThat(saveFile.readText()).contains("\"formatVersion\":12")
        assertThat(loaded.economy().isOpen).isTrue()
        assertThat(loaded.economy()).isEqualTo(season.economy())
        assertThat(bytesOf(loaded)).isEqualTo(bytesOf(season))
    }

    @Test
    fun aSeasonWithTheMarketReadsBackEqualAndEveryFreeAgentSheetIsTheSameWithThePastRatings() {
        val repository = FileSeasonRepository(saveDirectory)
        val season = secondSeasonWithTheMarket()
        val presenter = LeaguePresenter.italian()
        val freeAgentsBefore = season.market().freeAgents()
        val sheetsBefore = freeAgentsBefore.map { agent -> presenter.marketPlayerDetail(season, agent.id()) }

        repository.save(season)
        val loaded = repository.load()

        val freeAgentsAfter = loaded.market().freeAgents()
        val sheetsAfter = freeAgentsAfter.map { agent -> presenter.marketPlayerDetail(loaded, agent.id()) }
        assertThat(saveFile.readText()).contains("\"market\"")
        assertThat(sheetsBefore).isNotEmpty()
        assertThat(freeAgentsAfter).isEqualTo(freeAgentsBefore)
        assertThat(sheetsAfter).isEqualTo(sheetsBefore)
        repository.save(loaded)
        val reloaded = repository.load()
        assertThat(bytesOf(reloaded)).isEqualTo(bytesOf(loaded))
    }

    @Test
    fun aSeasonWithRenewalTalksInProgressReadsBackWithTheTalksAndTheAttachments() {
        val repository = FileSeasonRepository(saveDirectory)
        val season = seasonWithTalksInProgress()

        repository.save(season)
        val loaded = repository.load()

        assertThat(saveFile.readText()).contains("\"negotiation\"")
        assertThat(loaded.negotiations().talks().entries()).hasSize(1)
        assertThat(loaded.negotiations()).isEqualTo(season.negotiations())
        assertThat(bytesOf(loaded)).isEqualTo(bytesOf(season))
    }

    @Test
    fun aSeasonWithoutTheEconomyReadsBackWithoutIt() {
        val repository = FileSeasonRepository(saveDirectory)
        val season = seasonWithoutEconomy()

        repository.save(season)
        val loaded = repository.load()

        assertThat(loaded.economy().isOpen).isFalse()
        assertThat(bytesOf(loaded)).isEqualTo(bytesOf(season))
    }

    @Test
    fun anUnknownFormatVersionIsRefusedAndLeftIdentical() {
        val saved = savedText()
        val content = saved.replace("\"formatVersion\":12", "\"formatVersion\":13").toByteArray()

        val problem = problemOfLoadingTheFileWith(content)

        assertThat(problem).isEqualTo(SaveFileProblem.UNKNOWN_VERSION)
        assertThat(saveFile.readBytes()).isEqualTo(content)
    }

    @Test
    fun anInconsistentContentIsRefusedAndLeftIdentical() {
        val saved = savedText()
        val userTeam = seasonWithOneClosedRound().league().userTeamName()
        val content = saved.replace("\"userTeam\":\"$userTeam\"", "\"userTeam\":\"Squadra Inesistente\"").toByteArray()

        val problem = problemOfLoadingTheFileWith(content)

        assertThat(problem).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT)
        assertThat(saveFile.readBytes()).isEqualTo(content)
    }

    @Test
    fun aCorruptedFileStillCountsAsASave() {
        saveDirectory.mkdirs()
        saveFile.writeText("{")
        val repository = FileSeasonRepository(saveDirectory)

        assertThat(repository.hasSave()).isTrue()
    }

    private fun problemOfLoadingTheFileWith(content: ByteArray): SaveFileProblem {
        saveDirectory.mkdirs()
        saveFile.writeBytes(content)
        val repository = FileSeasonRepository(saveDirectory)
        val failure = catchThrowable { repository.load() }
        assertThat(failure).isInstanceOf(InvalidSaveFileException::class.java)
        return (failure as InvalidSaveFileException).problem()
    }

    private fun catchThrowable(action: () -> Unit): Throwable? =
        try {
            action()
            null
        } catch (failure: Exception) {
            failure
        }

    private fun savedText(): String {
        FileSeasonRepository(saveDirectory).save(seasonWithOneClosedRound())
        return saveFile.readText()
    }

    private fun writeHalfThenFail(season: Season, output: OutputStream) {
        val complete = bytesOf(season)
        output.write(complete, 0, complete.size / 2)
        throw IllegalStateException("the disk is full")
    }

    private fun bytesOf(season: Season): ByteArray {
        val output = ByteArrayOutputStream()
        SeasonWriter().write(season, output)
        return output.toByteArray()
    }

    private fun seasonWithAbsenceAndLineup(): Season {
        val closed = seasonWithOneClosedRound()
        val league = closed.league()
        val squad = league.teamNamed(league.userTeamName()).squad()
        val absentPlayer = squad.players().last()
        val absence = Absence(AbsenceCause.INJURED, closed.nextRound() + ABSENCE_ROUNDS)
        val absences = Absences.none().with(league.idOf(squad.name(), absentPlayer.name()), absence)
        val draft = NaturalLineups.draftFor(squad)
        return Season(league, closed.closedResults(), absences, draft)
    }

    private fun seasonWithTheFirstCupTurnClosed(): Season {
        val league = LeagueFactory.standard().bundled()
        val userTeam = league.groups().first().teamNames().first()
        val leagueWithUser = league.withUserTeam(userTeam)
        val season = Season.started(leagueWithUser)
        val simulator = LeagueSimulator.standard()
        while (season.cupSurvivors().size == teamCountOf(season)) {
            simulator.simulateRound(season)
        }
        return season
    }

    private fun teamCountOf(season: Season): Int =
        season.league().groups().sumOf { group -> group.teamNames().size }

    private fun seasonWithArchivedPodiums(): Season {
        val league = LeagueFactory.standard().bundled()
        val userTeam = league.groups().first().teamNames().first()
        val leagueWithUser = league.withUserTeam(userTeam)
        val noAbsences = Absences.none()
        val noCup = Cup.none()
        val noResults = emptyList<List<MatchResult>>()
        val season = Season(leagueWithUser, noResults, noAbsences, noCup, SECOND_SEASON, RatingLedger.EMPTY)
        LeagueSimulator.standard().simulateSeason(season)
        val selector = PodiumSelector.standard()
        val podiums = selector.select(season.league(), season.tallies(), season.closedRoundCount())
        val record = SeasonRecord(1, RatingLedger.EMPTY, Optional.empty(), podiums)
        val history = SeasonHistory.of(listOf(record))
        season.recordHistory(history)
        return season
    }

    private fun secondSeasonWithTheMarket(): Season {
        val league = LeagueFactory.standard().bundled()
        val userTeam = league.groups().first().teamNames().first()
        val first = FirstSeasonStarter.standard().start(league.withUserTeam(userTeam))
        LeagueSimulator.standard().simulateSeason(first)
        return NextSeasonStarter.standard().startNextSeason(first)
    }

    private fun seasonWithOneClosedRound(): Season {
        val league = LeagueFactory.standard().bundled()
        val userTeam = league.groups().first().teamNames().first()
        val season = Season(league.withUserTeam(userTeam))
        LeagueSimulator.standard().simulateRound(season)
        return season
    }
}
