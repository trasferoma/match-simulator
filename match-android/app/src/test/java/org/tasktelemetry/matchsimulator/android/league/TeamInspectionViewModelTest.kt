package org.tasktelemetry.matchsimulator.android.league

import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.asCoroutineDispatcher
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.tasktelemetry.matchsimulator.android.NaturalLineups
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.ChoosingTeam
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.CupBoard
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Home
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Lineup
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.MatchRatingsSheet
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.NextMatch
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.PlayerSheet
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Playing
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.SeasonSummary
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Standings
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.TeamSheet
import org.tasktelemetry.matchsimulator.coach.human.LineupLetter
import org.tasktelemetry.matchsimulator.engine.state.Score
import org.tasktelemetry.matchsimulator.engine.team.Role
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.presentation.LeaguePresenter
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator
import org.tasktelemetry.matchsimulator.league.simulation.UserMatchPlanner
import org.tasktelemetry.matchsimulator.summary.MatchRatings
import org.tasktelemetry.matchsimulator.summary.PlayerRating

private const val SETTLE_SECONDS = 20L
private const val WORKER_NAME = "team-inspection-test-worker"
private const val SEED = 12345L
private const val UNKNOWN_TEAM = "Squadra Inesistente"
private const val YOUTH_NAME = "Primavera Prova"
private const val FULL_MATCH_MINUTES = 90
private const val RATING_TENTHS = 65
private const val SHORT_MATCH_MINUTES = 20

@Timeout(120)
class TeamInspectionViewModelTest {

    private val executor = Executors.newSingleThreadExecutor { task -> workerThreadFor(task) }
    private val worker = executor.asCoroutineDispatcher()
    private val bundledLeague by lazy { LeagueFactory.standard().bundled() }
    private val presenter = LeaguePresenter.italian()
    private lateinit var repository: InMemorySeasonRepository
    private lateinit var model: LeagueViewModel

    @AfterEach
    fun stopTheWorker() {
        executor.shutdownNow()
    }

    @Test
    fun aTeamOfTheStandingsOpensItsSheetAndBackReturnsToTheSameTable() {
        val standings = openStandings(seasonInProgress())
        val other = otherTeam()

        model.openTeamDetail(other)
        settle()
        val sheet = stateAs<TeamSheet>()
        model.back()
        settle()

        assertThat(sheet.squad.teamName()).isEqualTo(other)
        assertThat(sheet.returnTo).isSameAs(standings)
        assertThat(state()).isSameAs(standings)
    }

    @Test
    fun theSheetOfAnotherTeamHasNeitherLettersNorYouthWhileTheOwnSheetIsUnchanged() {
        openStandings(seasonInProgress())
        val saved = repository.savedSeason()
        val user = userTeam()
        val other = otherTeam()

        model.openTeamDetail(other)
        settle()
        val otherSheet = stateAs<TeamSheet>()
        model.back()
        model.openTeamDetail(user)
        settle()
        val ownSheet = stateAs<TeamSheet>()

        assertThat(otherSheet.squad).isEqualTo(presenter.squadOf(saved, other))
        assertThat(ownSheet.squad).isEqualTo(presenter.squad(saved))
        assertThat(otherSheet.canChooseTeam).isFalse()
    }

    @Test
    fun theCupBoardOpensASheetAndBackReturnsToTheBoard() {
        openHome(finishedSeason(), SeasonProgression.standard())
        model.openCup()
        settle()
        val cup = stateAs<CupBoard>()

        model.openTeamDetail(otherTeam())
        settle()
        val sheet = stateAs<TeamSheet>()
        model.back()
        settle()

        assertThat(sheet.returnTo).isSameAs(cup)
        assertThat(state()).isSameAs(cup)
    }

    @Test
    fun theNextMatchOpensTheSheetOfTheOpponentAndBackReturnsToIt() {
        val home = openHome(seasonInProgress())
        model.openNextMatch()
        settle()
        val nextMatch = stateAs<NextMatch>()

        model.openTeamDetail(home.home.opponentName())
        settle()
        val sheet = stateAs<TeamSheet>()
        model.back()
        settle()

        assertThat(sheet.squad.teamName()).isEqualTo(home.home.opponentName())
        assertThat(state()).isSameAs(nextMatch)
    }

    @Test
    fun aPlayerOfAnOpponentOpensWithoutAbsenceAndBackReturnsStepByStep() {
        val standings = openStandings(seasonInProgress())
        model.openTeamDetail(otherTeam())
        settle()
        val sheet = stateAs<TeamSheet>()
        val listed = sheet.squad.groups().first().players().first()

        model.openPlayer(listed.index())
        settle()
        val detail = stateAs<PlayerSheet>()
        model.back()
        settle()
        val afterFirstBack = state()
        model.back()
        settle()

        assertThat(detail.player.name()).isEqualTo(listed.name())
        assertThat(detail.player.statusLine()).isEmpty()
        assertThat(detail.returnTo).isSameAs(sheet)
        assertThat(afterFirstBack).isSameAs(sheet)
        assertThat(state()).isSameAs(standings)
    }

    @Test
    fun aPlayerNotListedInTheSheetDoesNotOpen() {
        openHome(seasonInProgress())
        model.openSquad()
        settle()
        val sheet = stateAs<TeamSheet>()
        val lastListedIndex = sheet.squad.groups().flatMap { group -> group.players() }.maxOf { it.index() }

        model.openPlayer(lastListedIndex + 1)
        settle()

        assertThat(state()).isSameAs(sheet)
    }

    @Test
    fun theOwnSheetFromTheHomeReturnsToTheHomeAndIsNotAnEntryPointForOtherSheets() {
        val home = openHome(seasonInProgress())
        model.openSquad()
        settle()
        val sheet = stateAs<TeamSheet>()

        model.openTeamDetail(otherTeam())
        settle()
        val afterIgnoredCommand = state()
        model.back()
        settle()

        assertThat(sheet.returnTo).isSameAs(home)
        assertThat(sheet.canChooseTeam).isFalse()
        assertThat(afterIgnoredCommand).isSameAs(sheet)
        assertThat(state()).isSameAs(home)
    }

    @Test
    fun anUnknownTeamAndAScreenNotAllowedLeaveTheStateUntouched() {
        val home = openHome(seasonInProgress())
        model.openTeamDetail(otherTeam())
        settle()
        val fromHome = state()
        model.openStandings()
        settle()
        val standings = state()

        model.openTeamDetail(UNKNOWN_TEAM)
        settle()

        assertThat(fromHome).isSameAs(home)
        assertThat(state()).isSameAs(standings)
    }

    @Test
    fun theLineupScreenDoesNotOpenTeamSheets() {
        openHome(seasonInProgress())
        model.openNextMatch()
        model.openLineup()
        settle()
        val lineup = stateAs<Lineup>()

        model.openTeamDetail(otherTeam())
        settle()

        assertThat(state()).isSameAs(lineup)
    }

    @Test
    fun aPlayerOfTheLineupOpensAndBackKeepsTheDraft() {
        openHome(seasonInProgress())
        model.openNextMatch()
        model.openLineup()
        settle()
        model.selectLetter(LineupLetter.GOALKEEPER)
        settle()
        val draftBefore = stateAs<Lineup>()

        model.openLineupPlayer(0)
        settle()
        val detail = stateAs<PlayerSheet>()
        model.back()
        settle()

        assertThat(detail.returnTo).isSameAs(draftBefore)
        assertThat(state()).isSameAs(draftBefore)
    }

    @Test
    fun theRatingsOpenSheetsOfTeamsAndPlayersAndEverythingReturnsToTheFinishedMatch() {
        val playing = openFinishedMatchWithRatings()
        val finished = state()
        model.showRatings()
        settle()
        val ratings = stateAs<MatchRatingsSheet>()
        val awayName = playing.match.away().name()
        val homeName = playing.match.home().name()
        val homePlayer = rosterOf(homeName).first()

        model.openTeamDetail(awayName)
        settle()
        val teamSheet = stateAs<TeamSheet>()
        model.back()
        settle()
        model.openRatedPlayer(homeName, homePlayer)
        settle()
        val playerSheet = stateAs<PlayerSheet>()
        model.back()
        settle()
        val backOnRatings = state()
        model.back()
        settle()

        assertThat(teamSheet.squad.teamName()).isEqualTo(awayName)
        assertThat(teamSheet.returnTo).isSameAs(ratings)
        assertThat(playerSheet.player.name()).isEqualTo(homePlayer)
        assertThat(playerSheet.returnTo).isSameAs(ratings)
        assertThat(backOnRatings).isSameAs(ratings)
        assertThat(state()).isSameAs(finished)
    }

    @Test
    fun onlyTheRatedPlayersOfARosterAreInspectable() {
        val playing = openFinishedMatchWithRatings()
        model.showRatings()
        settle()
        val ratings = stateAs<MatchRatingsSheet>()
        val homeName = playing.match.home().name()
        val awayName = playing.match.away().name()
        val unrated = rosterOf(homeName).last()

        model.openRatedPlayer(homeName, YOUTH_NAME)
        model.openRatedPlayer(homeName, unrated)
        model.openRatedPlayer(UNKNOWN_TEAM, unrated)
        settle()

        assertThat(ratings.inspectable).contains(PlayerKey(homeName, rosterOf(homeName).first()))
        assertThat(ratings.inspectable).contains(PlayerKey(awayName, rosterOf(awayName).first()))
        assertThat(ratings.inspectable).doesNotContain(PlayerKey(homeName, YOUTH_NAME))
        assertThat(ratings.inspectable).doesNotContain(PlayerKey(homeName, unrated))
        assertThat(state()).isSameAs(ratings)
    }

    @Test
    fun aRatedPlayerCannotBeOpenedOutsideTheRatings() {
        val home = openHome(seasonInProgress())

        model.openRatedPlayer(userTeam(), rosterOf(userTeam()).first())
        settle()

        assertThat(state()).isSameAs(home)
    }

    @Test
    fun theSeasonSummaryOpensASheetAndBackReturnsToTheSummary() {
        openHome(finishedSeason(), SeasonProgression.standard())
        model.openSeasonSummary()
        settle()
        val summary = stateAs<SeasonSummary>()

        model.openTeamDetail(otherTeam())
        settle()
        val sheet = stateAs<TeamSheet>()
        model.back()
        settle()

        assertThat(sheet.squad.teamName()).isEqualTo(otherTeam())
        assertThat(state()).isSameAs(summary)
    }

    @Test
    fun theInitialChoiceStillOffersDetailsPlayersAndTheChoiceOfTheTeam() {
        val choosing = chooseFromAFreshLeague()
        val other = choosing.choice.groups().flatMap { group -> group.teams() }[1].teamName()

        model.openTeamDetail(other)
        settle()
        val sheet = stateAs<TeamSheet>()
        val listed = sheet.squad.groups().first().players().first()
        model.openPlayer(listed.index())
        settle()
        val detail = stateAs<PlayerSheet>()
        model.back()
        settle()
        model.chooseSheetTeam()
        settle()

        assertThat(sheet.canChooseTeam).isTrue()
        assertThat(sheet.returnTo).isSameAs(choosing)
        assertThat(detail.player.name()).isEqualTo(listed.name())
        assertThat(stateAs<ChoosingTeam>().selectedTeam).isEqualTo(other)
    }

    private fun userTeam(): String = bundledLeague.groups().first().teamNames().first()

    private fun otherTeam(): String = bundledLeague.groups().first().teamNames()[1]

    private fun rosterOf(teamName: String): List<String> =
        bundledLeague.teamNamed(teamName).squad().players().map { player -> player.name() }

    private fun seasonInProgress(): Season {
        val user = userTeam()
        val season = Season.started(bundledLeague.withUserTeam(user))
        val lineup = NaturalLineups.draftFor(bundledLeague.teamNamed(user).squad())
        season.confirmUserLineup(lineup, emptyList())
        return season
    }

    private fun finishedSeason(): Season {
        val season = Season.started(bundledLeague.withUserTeam(userTeam()))
        LeagueSimulator.standard().simulateSeason(season)
        return season
    }

    private fun newModel(saved: Season?, progression: SeasonProgression) {
        repository = InMemorySeasonRepository(saved)
        val newLeagues = NewLeagueFactory(LeagueFactory.standard()) { SEED }
        val planner = UserMatchPlanner.standard()
        model = LeagueViewModel(repository, newLeagues, progression, presenter, planner, worker)
    }

    private fun openHome(
        saved: Season,
        progression: SeasonProgression = progressionClosingRoundsWith { _, _ -> },
    ): Home {
        newModel(saved, progression)
        model.continueSaved()
        settle()
        return stateAs()
    }

    private fun openStandings(saved: Season): Standings {
        openHome(saved)
        model.openStandings()
        settle()
        return stateAs()
    }

    private fun openFinishedMatchWithRatings(): Playing {
        openHome(seasonInProgress())
        model.openNextMatch()
        model.play()
        settle()
        val playing = stateAs<Playing>()
        val ratings = ratingsOf(playing)
        val summary = summaryOf(Score(1, 0)).withRatings(ratings)
        model.finishMatch(playing.matchKey, summary)
        settle()
        return playing
    }

    private fun ratingsOf(playing: Playing): MatchRatings {
        val homeName = playing.match.home().name()
        val awayName = playing.match.away().name()
        val homeFirst = ratingOf(homeName, rosterOf(homeName).first(), FULL_MATCH_MINUTES)
        val homeYouth = ratingOf(homeName, YOUTH_NAME, SHORT_MATCH_MINUTES)
        val awayFirst = ratingOf(awayName, rosterOf(awayName).first(), FULL_MATCH_MINUTES)
        return MatchRatings(listOf(homeFirst, homeYouth), listOf(awayFirst))
    }

    private fun ratingOf(teamName: String, playerName: String, minutes: Int): PlayerRating =
        PlayerRating(teamName, playerName, Role.MIDFIELDER, minutes, RATING_TENTHS)

    private fun chooseFromAFreshLeague(): ChoosingTeam {
        newModel(null, SeasonProgression.standard())
        model.start(LeagueStart.BUNDLED)
        model.finishGenerationIntro()
        settle()
        return stateAs()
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

private fun workerThreadFor(task: Runnable): Thread {
    val worker = Thread(task, WORKER_NAME)
    worker.isDaemon = true
    return worker
}
