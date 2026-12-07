package org.tasktelemetry.matchsimulator.android.league

import androidx.lifecycle.ViewModel
import java.util.concurrent.Executors
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.ChoosingTeam
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Home
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.LeagueFailed
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.LoadFailed
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.NextMatch
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.PlayerSheet
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Playing
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Preparing
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.RoundFailed
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Standings
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Start
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.TeamSheet
import org.tasktelemetry.matchsimulator.android.selection.MatchViewMode
import org.tasktelemetry.matchsimulator.dugout.StarRater
import org.tasktelemetry.matchsimulator.engine.state.Score
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory
import org.tasktelemetry.matchsimulator.league.model.ExternalMatchResult
import org.tasktelemetry.matchsimulator.league.model.League
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.presentation.LeaguePresenter
import org.tasktelemetry.matchsimulator.league.presentation.TeamChoiceView
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator
import org.tasktelemetry.matchsimulator.league.simulation.UserMatch
import org.tasktelemetry.matchsimulator.league.simulation.UserMatchPlanner

class LeagueViewModel(
    private val repository: SeasonRepository,
    private val newLeagues: NewLeagueFactory,
    private val closeRound: (Season, ExternalMatchResult) -> Unit,
    private val presenter: LeaguePresenter,
    private val planner: UserMatchPlanner,
    private val seasonWorker: ExecutorCoroutineDispatcher,
) : ViewModel(), LeagueControls {

    private val commandScope = scopeOnTheWorker()
    private val screen = screenFlowAtStart()

    private var pendingLeague: League? = null
    private var season: Season? = null
    private var saveFailure: String? = null
    private var closingFailure: String? = null
    private var matchesStarted = 0

    val state: StateFlow<LeagueScreenState> = screen.asStateFlow()

    val dugoutStars: StarRater = presenter.starRater()

    override fun start(kind: LeagueStart) = enqueue { startLeague(kind) }

    override fun confirmOverwrite() = enqueue(::generateOverwritingLeague)

    override fun cancelOverwrite() = enqueue(::keepSavedLeague)

    override fun continueSaved() = enqueue(::continueSavedLeague)

    override fun selectTeam(name: String) = enqueue { selectTeamNamed(name) }

    override fun confirmTeam() = enqueue(::confirmSelectedTeam)

    override fun openNextMatch() = enqueue(::openNextMatchScreen)

    override fun chooseViewMode(mode: MatchViewMode) = enqueue { chooseMatchViewMode(mode) }

    override fun play() = enqueue(::playNextMatch)

    override fun finishMatch(matchKey: String, officialScore: Score) =
        enqueue { closeRoundAndSave(matchKey, officialScore) }

    override fun leaveResult() = enqueue(::leaveMatch)

    override fun abandonMatch() = enqueue(::leaveMatch)

    override fun openStandings() = enqueue(::openStandingsScreen)

    override fun selectTable(index: Int) = enqueue { selectStandingsTable(index) }

    override fun openSquad() = enqueue(::openSquadScreen)

    override fun openPlayer(index: Int) = enqueue { openPlayerScreen(index) }

    override fun confirmExitWithoutSave() = enqueue(::leaveWithoutSaving)

    override fun cancelExit() = enqueue(::stayAfterExitRequest)

    override fun back() = enqueue(::goBack)

    override fun onCleared() {
        commandScope.cancel()
        seasonWorker.close()
    }

    private fun enqueue(command: () -> Unit) {
        commandScope.launch { runGuarded(command) }
    }

    private fun runGuarded(command: () -> Unit) {
        try {
            command()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Throwable) {
            val reason = reasonOf(failure)
            screen.value = LeagueFailed(reason)
        }
    }

    private fun startLeague(kind: LeagueStart) {
        val current = screen.value as? Start ?: return
        if (current.saveAvailable) {
            screen.value = current.copy(pendingOverwrite = kind)
            return
        }
        generateLeague(kind)
    }

    private fun generateOverwritingLeague() {
        val current = screen.value as? Start ?: return
        val kind = current.pendingOverwrite ?: return
        generateLeague(kind)
    }

    private fun keepSavedLeague() {
        val current = screen.value as? Start ?: return
        screen.value = current.copy(pendingOverwrite = null)
    }

    private fun generateLeague(kind: LeagueStart) {
        discardSession()
        screen.value = Preparing(Preparation.GENERATING)
        val league = newLeagues.create(kind)
        val teamChoice = presenter.teamChoice(league)
        pendingLeague = league
        screen.value = ChoosingTeam(teamChoice, null)
    }

    private fun continueSavedLeague() {
        val current = screen.value as? Start ?: return
        if (!current.saveAvailable) {
            return
        }
        discardSession()
        screen.value = Preparing(Preparation.LOADING)
        screen.value = loadSavedSeason()
    }

    private fun loadSavedSeason(): LeagueScreenState {
        val loading = runCatching { repository.load() }
        val loaded = loading.getOrElse { failure -> return unreadableSave(failure) }
        return openLoadedSeason(loaded)
    }

    private fun unreadableSave(failure: Throwable): LeagueScreenState {
        val reason = reasonOf(failure)
        return LoadFailed(LoadProblem.UNREADABLE, reason)
    }

    private fun openLoadedSeason(loaded: Season): LeagueScreenState {
        val league = loaded.league()
        if (league.userTeam().isEmpty()) {
            return LoadFailed(LoadProblem.NO_USER_TEAM, NO_DETAIL)
        }
        season = loaded
        return homeScreen()
    }

    private fun selectTeamNamed(name: String) {
        val current = screen.value as? ChoosingTeam ?: return
        if (!offersTeam(current.choice, name)) {
            return
        }
        screen.value = current.copy(selectedTeam = name)
    }

    private fun offersTeam(choice: TeamChoiceView, name: String): Boolean {
        val offeredNames = choice.groups()
            .flatMap { group -> group.teams() }
            .map { line -> line.teamName() }
        return name in offeredNames
    }

    private fun confirmSelectedTeam() {
        val current = screen.value as? ChoosingTeam ?: return
        val teamName = current.selectedTeam ?: return
        val league = requirePendingLeague()
        val leagueWithUserTeam = league.withUserTeam(teamName)
        season = Season(leagueWithUserTeam)
        pendingLeague = null
        saveSeason()
        showHome()
    }

    private fun openNextMatchScreen() {
        val current = screen.value as? Home ?: return
        if (current.home.seasonOver()) {
            return
        }
        screen.value = NextMatch(current.home, MatchViewMode.HIGHLIGHTS)
    }

    private fun chooseMatchViewMode(mode: MatchViewMode) {
        val current = screen.value as? NextMatch ?: return
        screen.value = current.copy(viewMode = mode)
    }

    private fun playNextMatch() {
        val current = screen.value as? NextMatch ?: return
        val match = plannedUserMatch()
        val matchKey = issueMatchKey(match.round())
        screen.value = Playing(match, current.viewMode, matchKey)
    }

    private fun plannedUserMatch(): UserMatch {
        val currentSeason = requireSeason()
        val planned = planner.nextUserMatch(currentSeason)
        return planned.orElseThrow { IllegalStateException("the next round has no match for the user team") }
    }

    private fun issueMatchKey(round: Int): String {
        matchesStarted += 1
        return "$MATCH_KEY_PREFIX$round-$matchesStarted"
    }

    private fun closeRoundAndSave(matchKey: String, officialScore: Score) {
        val playing = screen.value as? Playing ?: return
        if (!isAwaitingResultOf(playing, matchKey)) {
            return
        }
        screen.value = playing.copy(roundClosing = RoundClosing.IN_PROGRESS)
        val closing = closeUserRound(playing.match, officialScore)
        screen.value = playing.copy(roundClosing = closing)
    }

    private fun isAwaitingResultOf(playing: Playing, matchKey: String): Boolean {
        val isSameMatch = playing.matchKey == matchKey
        val isNotClosed = playing.roundClosing == RoundClosing.NOT_STARTED
        return isSameMatch && isNotClosed
    }

    private fun closeUserRound(match: UserMatch, officialScore: Score): RoundClosing {
        val userResult = match.resultWith(officialScore)
        val currentSeason = requireSeason()
        val failure = runCatching { closeRound(currentSeason, userResult) }.exceptionOrNull()
        if (failure != null) {
            closingFailure = reasonOf(failure)
            return RoundClosing.FAILED
        }
        saveSeason()
        return RoundClosing.DONE
    }

    private fun leaveMatch() {
        val playing = screen.value as? Playing ?: return
        screen.value = screenAfterLeaving(playing)
    }

    private fun screenAfterLeaving(playing: Playing): LeagueScreenState {
        if (playing.roundClosing == RoundClosing.FAILED) {
            val reason = requireClosingFailure()
            return RoundFailed(reason)
        }
        return homeScreen()
    }

    private fun openStandingsScreen() {
        if (screen.value !is Home) {
            return
        }
        val currentSeason = requireSeason()
        val board = presenter.standings(currentSeason)
        screen.value = Standings(board, board.userTableIndex())
    }

    private fun selectStandingsTable(index: Int) {
        val current = screen.value as? Standings ?: return
        if (index !in current.board.tables().indices) {
            return
        }
        screen.value = current.copy(selectedTable = index)
    }

    private fun openSquadScreen() {
        if (screen.value !is Home) {
            return
        }
        val currentSeason = requireSeason()
        val squad = presenter.squad(currentSeason)
        screen.value = TeamSheet(squad)
    }

    private fun openPlayerScreen(index: Int) {
        val current = screen.value as? TeamSheet ?: return
        if (index !in current.squad.players().indices) {
            return
        }
        val currentSeason = requireSeason()
        val player = presenter.playerDetail(currentSeason, index)
        screen.value = PlayerSheet(player, current.squad)
    }

    private fun leaveWithoutSaving() {
        val current = screen.value as? Home ?: return
        if (!current.exitWithoutSaveRequested) {
            return
        }
        returnToStart()
    }

    private fun stayAfterExitRequest() {
        val current = screen.value as? Home ?: return
        if (!current.exitWithoutSaveRequested) {
            return
        }
        showHome()
    }

    private fun goBack() {
        when (val current = screen.value) {
            is Start, is Preparing, is Playing -> Unit
            is LoadFailed, is LeagueFailed, is ChoosingTeam -> returnToStart()
            is Home -> goBackFromHome(current)
            is PlayerSheet -> screen.value = TeamSheet(current.squad)
            is Standings, is TeamSheet, is NextMatch, is RoundFailed -> showHome()
        }
    }

    private fun goBackFromHome(current: Home) {
        if (current.exitWithoutSaveRequested) {
            showHome()
            return
        }
        if (saveFailure != null) {
            retrySaveBeforeLeaving()
            return
        }
        returnToStart()
    }

    private fun retrySaveBeforeLeaving() {
        screen.value = Preparing(Preparation.SAVING)
        saveSeason()
        if (saveFailure == null) {
            returnToStart()
            return
        }
        screen.value = homeScreenAskingToExit()
    }

    private fun returnToStart() {
        discardSession()
        screen.value = startScreen()
    }

    private fun discardSession() {
        pendingLeague = null
        season = null
        saveFailure = null
        closingFailure = null
    }

    private fun saveSeason() {
        val currentSeason = requireSeason()
        val failure = runCatching { repository.save(currentSeason) }.exceptionOrNull()
        saveFailure = failure?.let(::reasonOf)
    }

    private fun scopeOnTheWorker(): CoroutineScope {
        val job = SupervisorJob()
        return CoroutineScope(job + seasonWorker)
    }

    private fun screenFlowAtStart(): MutableStateFlow<LeagueScreenState> {
        val firstScreen = startScreen()
        return MutableStateFlow(firstScreen)
    }

    private fun startScreen(): Start {
        val saveAvailable = repository.hasSave()
        return Start(saveAvailable, null)
    }

    private fun homeScreen(): Home {
        val currentSeason = requireSeason()
        val homeView = presenter.home(currentSeason)
        return Home(homeView, saveFailure)
    }

    private fun showHome() {
        screen.value = homeScreen()
    }

    private fun homeScreenAskingToExit(): Home = homeScreen().copy(exitWithoutSaveRequested = true)

    private fun requireSeason(): Season = checkNotNull(season) { "the league has no season in progress" }

    private fun requirePendingLeague(): League = checkNotNull(pendingLeague) { "no league is waiting for a team" }

    private fun requireClosingFailure(): String = checkNotNull(closingFailure) { "the round did not fail" }

    private fun reasonOf(failure: Throwable): String {
        val message = failure.message
        if (message.isNullOrBlank()) {
            return failure.javaClass.simpleName
        }
        return message
    }

    companion object {

        private const val MATCH_KEY_PREFIX = "league-"
        private const val NO_DETAIL = ""

        fun standard(repository: SeasonRepository): LeagueViewModel {
            val leagueFactory = LeagueFactory.standard()
            val newLeagues = NewLeagueFactory(leagueFactory, Random.Default::nextLong)
            val simulator = LeagueSimulator.standard()
            val presenter = LeaguePresenter.italian()
            val planner = UserMatchPlanner.standard()
            val seasonWorker = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
            return LeagueViewModel(repository, newLeagues, simulator::playRound, presenter, planner, seasonWorker)
        }
    }
}
