package org.tasktelemetry.matchsimulator.android.league

import androidx.lifecycle.ViewModel
import java.util.Optional
import java.util.concurrent.Executors
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.ChoosingTeam
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Coach
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.CupBoard
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Finances
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.History
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Home
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Leaders
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.LeagueFailed
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Lineup
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.LoadFailed
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Management
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.ManagementMessageSheet
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Market
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.MarketPlayerSheet
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.MatchAnalysisSheet
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.MatchRatingsSheet
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.NextMatch
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.PastSeasons
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.PlayerSheet
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Playing
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Preparing
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.RecordBoard
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.RecordNewsSheet
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.RoundAvailability
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.RoundFailed
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.RoundSalesSheet
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.SeasonStartSheet
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.SeasonSummary
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Standings
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.Start
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.TeamSheet
import org.tasktelemetry.matchsimulator.android.league.LeagueScreenState.TrackedTeamsSheet
import org.tasktelemetry.matchsimulator.android.match.offersAnalysis
import org.tasktelemetry.matchsimulator.android.selection.EnginePolicy
import org.tasktelemetry.matchsimulator.android.selection.InMemoryViewModePreference
import org.tasktelemetry.matchsimulator.android.selection.MatchViewMode
import org.tasktelemetry.matchsimulator.android.selection.ViewModePreference
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft
import org.tasktelemetry.matchsimulator.coach.human.LineupLetter
import org.tasktelemetry.matchsimulator.dugout.StarRater
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory
import org.tasktelemetry.matchsimulator.league.lineup.LineupDesk
import org.tasktelemetry.matchsimulator.league.management.morale.TrainingChoice
import org.tasktelemetry.matchsimulator.league.model.League
import org.tasktelemetry.matchsimulator.league.evolution.SeasonEvolution
import org.tasktelemetry.matchsimulator.league.model.PlayerId
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.past.PastProgress
import org.tasktelemetry.matchsimulator.league.past.PastProgressListener
import org.tasktelemetry.matchsimulator.league.past.PastSeasonsSimulator
import org.tasktelemetry.matchsimulator.league.presentation.CupBoardView
import org.tasktelemetry.matchsimulator.league.presentation.CupViewMode
import org.tasktelemetry.matchsimulator.league.presentation.LeaguePresenter
import org.tasktelemetry.matchsimulator.league.presentation.ManagementMessageView
import org.tasktelemetry.matchsimulator.league.presentation.MarketFilterView
import org.tasktelemetry.matchsimulator.league.presentation.PlayerDetailView
import org.tasktelemetry.matchsimulator.league.presentation.RecordNewsView
import org.tasktelemetry.matchsimulator.league.presentation.RoundAvailabilityView
import org.tasktelemetry.matchsimulator.league.presentation.RoundSalesView
import org.tasktelemetry.matchsimulator.league.presentation.SeasonEvolutionView
import org.tasktelemetry.matchsimulator.league.presentation.SeasonStartView
import org.tasktelemetry.matchsimulator.league.presentation.SquadGroupView
import org.tasktelemetry.matchsimulator.league.presentation.SquadPlayerView
import org.tasktelemetry.matchsimulator.league.presentation.SquadView
import org.tasktelemetry.matchsimulator.league.presentation.TeamChoiceView
import org.tasktelemetry.matchsimulator.league.presentation.TeamTrackingView
import org.tasktelemetry.matchsimulator.league.presentation.TransferResponseView
import org.tasktelemetry.matchsimulator.league.records.BackfillStatus
import org.tasktelemetry.matchsimulator.league.records.BrokenRecord
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator
import org.tasktelemetry.matchsimulator.league.simulation.MatchCompetition
import org.tasktelemetry.matchsimulator.league.simulation.MatchRunner
import org.tasktelemetry.matchsimulator.league.simulation.UserMatch
import org.tasktelemetry.matchsimulator.league.simulation.UserMatchPlanner
import org.tasktelemetry.matchsimulator.summary.MatchSummary

class LeagueViewModel(
    private val repository: SeasonRepository,
    private val newLeagues: NewLeagueFactory,
    private val progression: SeasonProgression,
    private val presenter: LeaguePresenter,
    private val planner: UserMatchPlanner,
    private val seasonWorker: ExecutorCoroutineDispatcher,
    private val viewModePreference: ViewModePreference = InMemoryViewModePreference(),
    recordBooks: RecordBookRepository = InMemoryRecordBookRepository(),
) : ViewModel(), LeagueControls {

    private val recordDesk = RecordDesk(recordBooks)

    private val commandScope = scopeOnTheWorker()
    private val screen = screenFlowAtStart()

    private var seasonAwaitingChoice: Season? = null
    private var season: Season? = null
    private var saveFailure: String? = null
    private var closingFailure: String? = null
    private var matchesStarted = 0
    private var parkedDraft: LineupDraft? = null
    private var nextSeason: Season? = null
    private var nextSeasonStart: SeasonStartView? = null
    private var finishedSummary: MatchSummary? = null
    private var roundAvailability: RoundAvailabilityView? = null
    private var roundSales: RoundSalesView? = null
    private var roundRecordNews: RecordNewsView? = null

    val state: StateFlow<LeagueScreenState> = screen.asStateFlow()

    val dugoutStars: StarRater = presenter.starRater()

    override fun start(kind: LeagueStart) = enqueue { startLeague(kind) }

    override fun confirmOverwrite() = enqueue(::generateOverwritingLeague)

    override fun cancelOverwrite() = enqueue(::keepSavedLeague)

    override fun continueSaved() = enqueue(::continueSavedLeague)

    override fun selectTeamGroup(index: Int) = enqueue { selectChoiceGroup(index) }

    override fun selectTeam(name: String) = enqueue { selectTeamNamed(name) }

    override fun openTeamDetail(name: String) = enqueue { openTeamDetailNamed(name) }

    override fun chooseSheetTeam() = enqueue(::chooseTeamOfSheet)

    override fun toggleTracking() = enqueue(::toggleTrackingOfSheetTeam)

    override fun requestTeamConfirmation() = enqueue(::askToConfirmSelectedTeam)

    override fun cancelTeamConfirmation() = enqueue(::dropTeamConfirmationRequest)

    override fun confirmTeam() = enqueue(::confirmSelectedTeam)

    override fun openNextMatch() = enqueue(::openNextMatchScreen)

    override fun openLineup() = enqueue(::openLineupScreen)

    override fun chooseFormation(index: Int) = enqueue { chooseLineupFormation(index) }

    override fun chooseStyle(index: Int) = enqueue { chooseLineupStyle(index) }

    override fun selectLetter(letter: LineupLetter) = enqueue { selectLineupLetter(letter) }

    override fun tapPlayer(index: Int) = enqueue { tapLineupPlayer(index) }

    override fun confirmLineup() = enqueue(::confirmLineupDraft)

    override fun chooseViewMode(mode: MatchViewMode) = enqueue { chooseMatchViewMode(mode) }

    override fun play() = enqueue(::playNextMatch)

    override fun finishMatch(matchKey: String, summary: MatchSummary) =
        enqueue { closeRoundAndSave(matchKey, summary) }

    override fun leaveResult() = enqueue(::leaveMatch)

    override fun continueAfterRoundSales() = enqueue(::leaveRoundSales)

    override fun continueAfterManagementMessage() = enqueue(::leaveManagementMessage)

    override fun continueAfterTrackedTeams() = enqueue(::leaveTrackedTeams)

    override fun continueAfterRecordNews() = enqueue(::leaveRecordNews)

    override fun openRecords() = enqueue(::openRecordBoard)

    override fun requestRecordReset() = enqueue(::askToConfirmRecordReset)

    override fun confirmRecordReset() = enqueue(::resetRecordBook)

    override fun cancelRecordReset() = enqueue(::dropRecordResetRequest)

    override fun showRatings() = enqueue(::showRatingsSheet)

    override fun showAnalysis() = enqueue(::showAnalysisSheet)

    override fun abandonMatch() = enqueue(::leaveMatch)

    override fun openSeasonSummary() = enqueue(::openSeasonSummaryScreen)

    override fun startNewSeason() = enqueue(::startFollowingSeason)

    override fun continueAfterSeasonStart() = enqueue(::leaveSeasonStart)

    override fun openStandings() = enqueue(::openStandingsScreen)

    override fun selectTable(index: Int) = enqueue { selectStandingsTable(index) }

    override fun openScorers() = enqueue { openLeadersScreen(LeadersKind.SCORERS) }

    override fun openGoalkeepers() = enqueue { openLeadersScreen(LeadersKind.GOALKEEPERS) }

    override fun selectLeadersGroup(index: Int) = enqueue { selectLeadersGroupAt(index) }

    override fun selectLeadersKind(kind: LeadersKind) = enqueue { selectLeadersKindOf(kind) }

    override fun openManagement() = enqueue(::openManagementScreen)

    override fun openFinances() = enqueue(::openFinancesScreen)

    override fun openMarket() = enqueue(::openMarketScreen)

    override fun filterMarket(bandLabelIndex: Int, roleLabelIndex: Int) =
        enqueue { filterMarketBy(bandLabelIndex, roleLabelIndex) }

    override fun openMarketPlayer(playerId: Int) = enqueue { openMarketPlayerScreen(playerId) }

    override fun buyPlayer() = enqueue(::buyMarketPlayer)

    override fun listPlayer(percent: Int) = enqueue { listSheetPlayer(percent) }

    override fun withdrawPlayer() = enqueue(::withdrawSheetPlayer)

    override fun selectTerm(years: Int) = enqueue { selectSheetPlayerTerm(years) }

    override fun offerRenewal(years: Int, amountThousands: Int) =
        enqueue { offerSheetPlayerRenewal(years, amountThousands) }

    override fun reopenTalks() = enqueue(::reopenSheetPlayerTalks)

    override fun openCoach() = enqueue(::openCoachScreen)

    override fun requestTraining(choice: TrainingChoice) = enqueue { askToConfirmTraining(choice) }

    override fun confirmTraining() = enqueue(::applyRequestedTraining)

    override fun cancelTraining() = enqueue(::dropTrainingRequest)

    override fun openHistory() = enqueue(::openHistoryScreen)

    override fun openCup() = enqueue(::openCupScreen)

    override fun selectCupView(mode: CupViewMode) = enqueue { selectCupViewMode(mode) }

    override fun selectCupTurn(index: Int) = enqueue { selectCupTurnAt(index) }

    override fun openSquad() = enqueue(::openSquadScreen)

    override fun openPlayer(index: Int) = enqueue { openPlayerScreen(index) }

    override fun openLineupPlayer(index: Int) = enqueue { openLineupPlayerScreen(index) }

    override fun openRatedPlayer(teamName: String, playerName: String) =
        enqueue { openRatedPlayerScreen(teamName, playerName) }

    override fun confirmExitWithoutSave() = enqueue(::leaveWithoutSaving)

    override fun cancelExit() = enqueue(::stayAfterExitRequest)

    override fun confirmSeasonEnd() = enqueue(::endSeasonDespiteExpiringContracts)

    override fun cancelSeasonEnd() = enqueue(::stayAfterSeasonEndWarning)

    override fun back() {
        if (isPreparingTheNewLeague()) {
            return
        }
        enqueue(::goBack)
    }

    override fun onCleared() {
        commandScope.cancel()
        seasonWorker.close()
    }

    private fun isPreparingTheNewLeague(): Boolean {
        val current = screen.value
        return current is PastSeasons || current == Preparing(Preparation.GENERATING)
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
        screen.value = Preparing(Preparation.GENERATING)
        keepRecordsOfTheSaveToReplace()
        generateLeague(kind)
    }

    private fun keepRecordsOfTheSaveToReplace() {
        val loading = runCatching { repository.load() }
        val replaced = loading.getOrNull() ?: return
        if (replaced.league().userTeam().isEmpty || !awaitsRecords(replaced)) {
            return
        }
        recordDesk.initialize(replaced)
        recordDesk.save(replaced)
    }

    private fun awaitsRecords(loaded: Season): Boolean = loaded.careerProgress().backfill() != BackfillStatus.NONE

    private fun keepSavedLeague() {
        val current = screen.value as? Start ?: return
        screen.value = current.copy(pendingOverwrite = null)
    }

    private fun generateLeague(kind: LeagueStart) {
        discardSession()
        screen.value = Preparing(Preparation.GENERATING)
        val league = newLeagues.create(kind)
        val past = playPastOf(league)
        seasonAwaitingChoice = past
        val teamChoice = presenter.teamChoice(past.league())
        screen.value = ChoosingTeam(teamChoice, null)
    }

    private fun playPastOf(league: League): Season {
        val listener = PastProgressListener(::showPastProgress)
        return progression.playPast(league, listener)
    }

    private fun showPastProgress(progress: PastProgress) {
        commandScope.ensureActive()
        screen.value = PastSeasons(progress)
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
        if (awaitsRecords(loaded)) {
            recordDesk.initialize(loaded)
            saveSeason()
        }
        return homeScreen()
    }

    private fun selectChoiceGroup(index: Int) {
        val current = screen.value as? ChoosingTeam ?: return
        if (index !in current.choice.groups().indices) {
            return
        }
        screen.value = current.copy(selectedGroup = index)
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

    private fun openTeamDetailNamed(name: String) {
        val current = screen.value
        if (!allowsTeamDetail(current) || !isTeamOfLeague(name)) {
            return
        }
        val squad = squadOfTeam(name)
        val tracking = trackingOfTeam(name)
        screen.value = TeamSheet(squad, current, tracking)
    }

    private fun trackingOfTeam(teamName: String): TeamTrackingView? {
        val inProgress = season ?: return null
        return presenter.teamTrackingOf(inProgress, teamName).orElse(null)
    }

    private fun toggleTrackingOfSheetTeam() {
        val current = screen.value as? TeamSheet ?: return
        val tracking = current.tracking ?: return
        if (!tracking.enabled()) {
            return
        }
        val currentSeason = requireSeason()
        val updated = presenter.toggleTracking(currentSeason, current.squad.teamName())
        saveSeason()
        val returnTo = refreshedStandings(current.returnTo, currentSeason)
        screen.value = current.copy(tracking = updated, returnTo = returnTo)
    }

    private fun refreshedStandings(returnTo: LeagueScreenState, currentSeason: Season): LeagueScreenState {
        val standings = returnTo as? Standings ?: return returnTo
        val board = presenter.standings(currentSeason)
        return standings.copy(board = board)
    }

    private fun allowsTeamDetail(screenState: LeagueScreenState): Boolean =
        when (screenState) {
            is ChoosingTeam, is Standings, is CupBoard, is NextMatch, is MatchRatingsSheet, is SeasonSummary -> true
            else -> false
        }

    private fun isTeamOfLeague(name: String): Boolean {
        val teams = leagueInUse().groups().flatMap { group -> group.teams() }
        return teams.any { team -> team.name() == name }
    }

    private fun leagueInUse(): League {
        val inProgress = season
        if (inProgress != null) {
            return inProgress.league()
        }
        return requireSeasonAwaitingChoice().league()
    }

    private fun squadOfTeam(teamName: String): SquadView {
        val inProgress = season
        if (inProgress != null) {
            return presenter.squadOf(inProgress, teamName)
        }
        val awaiting = requireSeasonAwaitingChoice()
        return presenter.squadBeforeTakeover(awaiting, teamName)
    }

    private fun playerDetailOfTeam(teamName: String, index: Int): PlayerDetailView {
        val inProgress = season
        if (inProgress != null) {
            return presenter.playerDetailOf(inProgress, teamName, index)
        }
        val league = requireSeasonAwaitingChoice().league()
        return presenter.playerDetailOf(league, teamName, index)
    }

    private fun chooseTeamOfSheet() {
        val current = screen.value as? TeamSheet ?: return
        val choosing = current.returnTo as? ChoosingTeam ?: return
        screen.value = choosing.copy(selectedTeam = current.squad.teamName())
    }

    private fun askToConfirmSelectedTeam() {
        val current = screen.value as? ChoosingTeam ?: return
        if (current.selectedTeam == null) {
            return
        }
        screen.value = current.copy(confirmationRequested = true)
    }

    private fun dropTeamConfirmationRequest() {
        val current = screen.value as? ChoosingTeam ?: return
        screen.value = current.copy(confirmationRequested = false)
    }

    private fun confirmSelectedTeam() {
        val current = screen.value as? ChoosingTeam ?: return
        val teamName = current.selectedTeam ?: return
        val chosenSeason = requireSeasonAwaitingChoice()
        progression.startCareer(chosenSeason, teamName)
        season = chosenSeason
        seasonAwaitingChoice = null
        recordDesk.openCareer(chosenSeason)
        val news = recordNewsAfterClubChange(chosenSeason)
        saveSeason()
        val home = homeScreen()
        screen.value = withRecordNews(news, home)
    }

    private fun openNextMatchScreen() {
        val current = screen.value as? Home ?: return
        if (current.home.seasonOver()) {
            return
        }
        val rememberedViewMode = viewModePreference.read()
        screen.value = NextMatch(current.home, rememberedViewMode)
    }

    private fun openLineupScreen() {
        val current = screen.value as? NextMatch ?: return
        val currentSeason = requireSeason()
        val desk = deskOfNextMatchLineup(currentSeason)
        screen.value = lineupScreenOf(desk, current.viewMode)
    }

    private fun deskOfNextMatchLineup(currentSeason: Season): LineupDesk {
        val parked = parkedDraft
        if (parked != null) {
            return presenter.lineupPresenter().reopen(currentSeason, parked)
        }
        return presenter.lineupPresenter().open(currentSeason)
    }

    private fun parkLineupAndShowNextMatch(current: Lineup) {
        parkedDraft = current.desk.draft()
        screen.value = nextMatchScreen(current.viewMode)
    }

    private fun chooseLineupFormation(index: Int) {
        val current = screen.value as? Lineup ?: return
        if (index !in current.view.formations().indices) {
            return
        }
        val changedDesk = current.desk.chooseFormation(index)
        screen.value = lineupScreenOf(changedDesk, current.viewMode)
    }

    private fun chooseLineupStyle(index: Int) {
        val current = screen.value as? Lineup ?: return
        if (index !in current.view.styles().indices) {
            return
        }
        val changedDesk = current.desk.chooseStyle(index)
        screen.value = lineupScreenOf(changedDesk, current.viewMode)
    }

    private fun selectLineupLetter(letter: LineupLetter) {
        val current = screen.value as? Lineup ?: return
        val changedDesk = current.desk.selectLetter(letter)
        screen.value = lineupScreenOf(changedDesk, current.viewMode)
    }

    private fun tapLineupPlayer(index: Int) {
        val current = screen.value as? Lineup ?: return
        if (!offersPlayer(current.view.groups(), index)) {
            return
        }
        val changedDesk = current.desk.tapPlayer(index)
        screen.value = lineupScreenOf(changedDesk, current.viewMode)
    }

    private fun confirmLineupDraft() {
        val current = screen.value as? Lineup ?: return
        val draft = current.desk.completeDraft().orElse(null) ?: return
        val youth = current.desk.matchSquad().youth()
        val currentSeason = requireSeason()
        currentSeason.confirmUserLineup(draft, youth)
        parkedDraft = null
        saveSeason()
        screen.value = nextMatchScreen(current.viewMode)
    }

    private fun offersPlayer(groups: List<SquadGroupView>, index: Int): Boolean =
        playersOf(groups).any { player -> player.index() == index }

    private fun offersRosterPlayer(groups: List<SquadGroupView>, index: Int): Boolean =
        playersOf(groups).any { player -> player.index() == index && !player.youth() }

    private fun playersOf(groups: List<SquadGroupView>): List<SquadPlayerView> =
        groups.flatMap { group -> group.players() }

    private fun lineupScreenOf(desk: LineupDesk, viewMode: MatchViewMode): Lineup {
        val view = presenter.lineupPresenter().view(desk)
        return Lineup(desk, view, viewMode)
    }

    private fun nextMatchScreen(viewMode: MatchViewMode): NextMatch {
        val currentSeason = requireSeason()
        val homeView = presenter.home(currentSeason)
        return NextMatch(homeView, viewMode)
    }

    private fun chooseMatchViewMode(mode: MatchViewMode) {
        val current = screen.value as? NextMatch ?: return
        viewModePreference.write(mode)
        screen.value = current.copy(viewMode = mode)
    }

    private fun playNextMatch() {
        val current = screen.value as? NextMatch ?: return
        parkedDraft = null
        val match = plannedUserMatch()
        if (match == null) {
            screen.value = nextMatchScreen(current.viewMode)
            return
        }
        val matchKey = issueMatchKey(match.round())
        finishedSummary = null
        roundAvailability = null
        roundSales = null
        roundRecordNews = null
        screen.value = Playing(match, current.viewMode, matchKey)
    }

    private fun showRatingsSheet() {
        val current = screen.value as? Playing ?: return
        val summary = finishedSummary ?: return
        val homeName = current.match.home().name()
        val awayName = current.match.away().name()
        val ratings = summary.ratings()
        val league = leagueInUse()
        val inspectable = presenter.inspectablePlayers(league, ratings)
        screen.value = MatchRatingsSheet(ratings, homeName, awayName, current, inspectable)
    }

    private fun showAnalysisSheet() {
        val current = screen.value as? Playing ?: return
        val summary = finishedSummary ?: return
        val viewpoint = current.match.userSide()
        if (!offersAnalysis(summary, viewpoint)) {
            return
        }
        val analysis = summary.analysis().get()
        val homeName = current.match.home().name()
        val awayName = current.match.away().name()
        screen.value = MatchAnalysisSheet(analysis, viewpoint, homeName, awayName, current)
    }

    private fun plannedUserMatch(): UserMatch? {
        val currentSeason = requireSeason()
        progression.settleWaitingCupTurn(currentSeason)
        val planned = planner.nextUserMatch(currentSeason)
        return planned.orElse(null)
    }

    private fun issueMatchKey(round: Int): String {
        matchesStarted += 1
        return "$MATCH_KEY_PREFIX$round-$matchesStarted"
    }

    private fun closeRoundAndSave(matchKey: String, summary: MatchSummary) {
        val playing = screen.value as? Playing ?: return
        if (!isAwaitingResultOf(playing, matchKey)) {
            return
        }
        finishedSummary = summary
        screen.value = playing.copy(roundClosing = RoundClosing.IN_PROGRESS)
        val closing = closeUserRound(playing.match, summary)
        screen.value = playing.copy(roundClosing = closing)
    }

    private fun isAwaitingResultOf(playing: Playing, matchKey: String): Boolean {
        val isSameMatch = playing.matchKey == matchKey
        val isNotClosed = playing.roundClosing == RoundClosing.NOT_STARTED
        return isSameMatch && isNotClosed
    }

    private fun closeUserRound(match: UserMatch, summary: MatchSummary): RoundClosing {
        val currentSeason = requireSeason()
        val failure = runCatching { closeRoundOf(currentSeason, match, summary) }.exceptionOrNull()
        if (failure != null) {
            closingFailure = reasonOf(failure)
            return RoundClosing.FAILED
        }
        roundRecordNews = recordNewsAfterUserMatch(currentSeason, match, summary)
        saveSeason()
        return RoundClosing.DONE
    }

    private fun closeRoundOf(currentSeason: Season, match: UserMatch, summary: MatchSummary) {
        when (match.competition()) {
            MatchCompetition.LEAGUE -> closeLeagueRound(currentSeason, match, summary)
            MatchCompetition.CUP -> closeCupTurn(currentSeason, match, summary)
        }
    }

    private fun closeLeagueRound(currentSeason: Season, match: UserMatch, summary: MatchSummary) {
        val userResult = match.resultWith(summary)
        val absencesBeforeTheRound = currentSeason.absences()
        progression.closeRound(currentSeason, userResult)
        val sales = presenter.salesAfterRoundOf(currentSeason)
        roundSales = sales.orElse(null)
        val availability = presenter.availabilityAfterRoundOf(absencesBeforeTheRound, currentSeason)
        roundAvailability = availability.orElse(null)
    }

    private fun closeCupTurn(currentSeason: Season, match: UserMatch, summary: MatchSummary) {
        val knockoutResult = summary.knockoutResult().orElseThrow { missingKnockoutResult(match) }
        progression.closeCupTurn(currentSeason, match, knockoutResult)
    }

    private fun missingKnockoutResult(match: UserMatch): IllegalStateException =
        IllegalStateException("the cup match of turn ${match.round()} ended without a knockout result")

    private fun leaveMatch() {
        val playing = screen.value as? Playing ?: return
        screen.value = screenAfterLeaving(playing)
    }

    private fun screenAfterLeaving(playing: Playing): LeagueScreenState {
        if (playing.roundClosing == RoundClosing.FAILED) {
            val reason = requireClosingFailure()
            return RoundFailed(reason)
        }
        val destination = destinationWithoutMessageAfter(playing)
        if (playing.roundClosing != RoundClosing.DONE) {
            return destination
        }
        val afterTrackedTeams = withTrackedTeams(playing.match, destination)
        val afterMessage = withManagementMessage(playing.match, afterTrackedTeams)
        val afterSales = withRoundSales(afterMessage)
        return withRecordNews(roundRecordNews, afterSales)
    }

    private fun recordNewsAfterUserMatch(
        currentSeason: Season,
        match: UserMatch,
        summary: MatchSummary,
    ): RecordNewsView? {
        val broken = recordDesk.afterUserMatch(currentSeason, match, summary)
        return recordNewsOf(broken)
    }

    private fun recordNewsAfterClubChange(currentSeason: Season): RecordNewsView? {
        val broken = recordDesk.afterClubChange(currentSeason)
        return recordNewsOf(broken)
    }

    private fun recordNewsOf(broken: List<BrokenRecord>): RecordNewsView? = presenter.recordNews(broken).orElse(null)

    private fun withRecordNews(news: RecordNewsView?, destination: LeagueScreenState): LeagueScreenState {
        if (news == null) {
            return destination
        }
        return RecordNewsSheet(news, destination)
    }

    private fun leaveRecordNews() {
        val current = screen.value as? RecordNewsSheet ?: return
        screen.value = current.next
    }

    private fun openRecordBoard() {
        if (screen.value !is Home) {
            return
        }
        screen.value = recordBoardScreen()
    }

    private fun recordBoardScreen(): RecordBoard {
        val totals = requireSeason().careerProgress().totals()
        val book = recordDesk.book
        val status = recordDesk.status
        val view = presenter.records(book, status, totals)
        return RecordBoard(view)
    }

    private fun askToConfirmRecordReset() {
        val current = screen.value as? RecordBoard ?: return
        if (current.view.reset().isEmpty) {
            return
        }
        screen.value = current.copy(resetRequested = true)
    }

    private fun dropRecordResetRequest() {
        val current = screen.value as? RecordBoard ?: return
        screen.value = current.copy(resetRequested = false)
    }

    private fun resetRecordBook() {
        val current = screen.value as? RecordBoard ?: return
        if (!current.resetRequested) {
            return
        }
        if (recordDesk.reset()) {
            val currentSeason = requireSeason()
            recordDesk.initialize(currentSeason)
            saveSeason()
        }
        screen.value = recordBoardScreen()
    }

    private fun withTrackedTeams(match: UserMatch, destination: LeagueScreenState): LeagueScreenState {
        if (match.competition() != MatchCompetition.LEAGUE) {
            return destination
        }
        val tracked = presenter.trackedTeamsAfterRoundOf(requireSeason())
        if (tracked.isEmpty) {
            return destination
        }
        return TrackedTeamsSheet(tracked.get(), destination)
    }

    private fun withManagementMessage(match: UserMatch, destination: LeagueScreenState): LeagueScreenState {
        val message = managementMessageAfter(match)
        if (message.isEmpty) {
            return destination
        }
        return ManagementMessageSheet(message.get(), destination)
    }

    private fun withRoundSales(destination: LeagueScreenState): LeagueScreenState {
        val sales = roundSales ?: return destination
        return RoundSalesSheet(sales, destination)
    }

    private fun destinationWithoutMessageAfter(playing: Playing): LeagueScreenState {
        val availability = roundAvailability
        if (playing.roundClosing == RoundClosing.DONE && availability != null) {
            return RoundAvailability(availability)
        }
        return homeScreen()
    }

    private fun managementMessageAfter(match: UserMatch): Optional<ManagementMessageView> {
        val closedSeason = requireSeason()
        return when (match.competition()) {
            MatchCompetition.LEAGUE -> presenter.managementMessageAfterRound(closedSeason)
            MatchCompetition.CUP -> presenter.managementMessageAfterCupTurn(closedSeason)
        }
    }

    private fun leaveRoundSales() {
        val current = screen.value as? RoundSalesSheet ?: return
        screen.value = current.next
    }

    private fun leaveManagementMessage() {
        val current = screen.value as? ManagementMessageSheet ?: return
        screen.value = current.next
    }

    private fun leaveTrackedTeams() {
        val current = screen.value as? TrackedTeamsSheet ?: return
        screen.value = current.next
    }

    private fun openSeasonSummaryScreen() {
        val current = screen.value as? Home ?: return
        if (!current.home.seasonOver()) {
            return
        }
        val warning = presenter.expiringContractsWarning(requireSeason()).orElse(null)
        if (warning != null) {
            screen.value = current.copy(seasonEndWarning = warning)
            return
        }
        showSeasonSummary()
    }

    private fun endSeasonDespiteExpiringContracts() {
        val current = screen.value as? Home ?: return
        if (current.seasonEndWarning == null) {
            return
        }
        showSeasonSummary()
    }

    private fun stayAfterSeasonEndWarning() {
        val current = screen.value as? Home ?: return
        if (current.seasonEndWarning == null) {
            return
        }
        showHome()
    }

    private fun showSeasonSummary() {
        screen.value = Preparing(Preparation.NEW_SEASON)
        val finished = requireSeason()
        val review = presenter.seasonReview(finished)
        val evolved = progression.evolveNextSeason(finished)
        nextSeason = evolved.season()
        nextSeasonStart = presenter.seasonStart(evolved).orElse(null)
        val evolution = evolutionViewOf(evolved)
        screen.value = SeasonSummary(review, evolution)
    }

    private fun evolutionViewOf(evolved: SeasonEvolution): SeasonEvolutionView? {
        if (evolved.userRoster().isEmpty) {
            return null
        }
        return presenter.seasonEvolution(evolved)
    }

    private fun startFollowingSeason() {
        if (screen.value !is SeasonSummary) {
            return
        }
        screen.value = Preparing(Preparation.NEW_SEASON)
        val followingSeason = requireNextSeason()
        season = followingSeason
        nextSeason = null
        val news = recordNewsAfterClubChange(followingSeason)
        saveSeason()
        val destination = openingScreenOfTheFollowingSeason()
        screen.value = withRecordNews(news, destination)
    }

    private fun openingScreenOfTheFollowingSeason(): LeagueScreenState {
        val seasonStart = nextSeasonStart ?: return homeScreen()
        nextSeasonStart = null
        return SeasonStartSheet(seasonStart)
    }

    private fun leaveSeasonStart() {
        if (screen.value !is SeasonStartSheet) {
            return
        }
        showHome()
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

    private fun openLeadersScreen(kind: LeadersKind) {
        if (screen.value !is Home) {
            return
        }
        val currentSeason = requireSeason()
        val board = presenter.leaders(currentSeason)
        screen.value = Leaders(board, board.userGroupIndex(), kind)
    }

    private fun selectLeadersGroupAt(index: Int) {
        val current = screen.value as? Leaders ?: return
        if (index !in current.board.groups().indices) {
            return
        }
        screen.value = current.copy(selectedGroup = index)
    }

    private fun selectLeadersKindOf(kind: LeadersKind) {
        val current = screen.value as? Leaders ?: return
        screen.value = current.copy(selectedKind = kind)
    }

    private fun openManagementScreen() {
        if (screen.value !is Home) {
            return
        }
        val currentSeason = requireSeason()
        val view = presenter.management(currentSeason)
        screen.value = Management(view)
    }

    private fun openFinancesScreen() {
        if (screen.value !is Home) {
            return
        }
        val currentSeason = requireSeason()
        if (!currentSeason.economy().isOpen) {
            return
        }
        val view = presenter.finances(currentSeason)
        screen.value = Finances(view)
    }

    private fun openMarketScreen() {
        if (screen.value !is Home) {
            return
        }
        val currentSeason = requireSeason()
        if (!currentSeason.market().isOpen) {
            return
        }
        val everything = MarketFilterView.all()
        screen.value = marketScreenOf(currentSeason, everything)
    }

    private fun marketScreenOf(currentSeason: Season, filter: MarketFilterView): Market {
        val view = presenter.market(currentSeason, filter)
        return Market(view)
    }

    private fun filterMarketBy(bandLabelIndex: Int, roleLabelIndex: Int) {
        val current = screen.value as? Market ?: return
        if (!current.offersLabels(bandLabelIndex, roleLabelIndex)) {
            return
        }
        val filter = current.filterOf(bandLabelIndex, roleLabelIndex)
        val currentSeason = requireSeason()
        screen.value = marketScreenOf(currentSeason, filter)
    }

    private fun openMarketPlayerScreen(playerId: Int) {
        val current = screen.value as? Market ?: return
        if (!current.offersPlayer(playerId)) {
            return
        }
        val currentSeason = requireSeason()
        val id = PlayerId.of(playerId)
        val player = presenter.marketPlayerDetail(currentSeason, id)
        screen.value = MarketPlayerSheet(player, playerId, current.view.filter())
    }

    private fun leaveMarketPlayerSheet(current: MarketPlayerSheet) {
        val currentSeason = requireSeason()
        screen.value = marketScreenOf(currentSeason, current.filter)
    }

    private fun buyMarketPlayer() {
        val current = screen.value as? MarketPlayerSheet ?: return
        val currentSeason = requireSeason()
        val id = PlayerId.of(current.playerId)
        val transfersBefore = currentSeason.market().lastTransfers()
        val response = presenter.buyPlayer(currentSeason, id)
        val purchased = currentSeason.market().lastTransfers() != transfersBefore
        val news = if (purchased) recordNewsAfterClubChange(currentSeason) else null
        saveSeason()
        val sheet = current.copy(player = response.detail(), response = response.response())
        screen.value = withRecordNews(news, sheet)
    }

    private fun listSheetPlayer(percent: Int) {
        val sheet = screen.value
        val rosterIndex = rosterIndexOfSheetPlayer(sheet) ?: return
        val currentSeason = requireSeason()
        val response = presenter.listPlayer(currentSeason, rosterIndex, percent)
        saveSeason()
        screen.value = sheetAfterTransfer(sheet, response)
    }

    private fun withdrawSheetPlayer() {
        val sheet = screen.value
        val rosterIndex = rosterIndexOfSheetPlayer(sheet) ?: return
        val currentSeason = requireSeason()
        val response = presenter.withdrawPlayer(currentSeason, rosterIndex)
        saveSeason()
        screen.value = sheetAfterTransfer(sheet, response)
    }

    private fun rosterIndexOfSheetPlayer(sheet: LeagueScreenState): Int? =
        when (sheet) {
            is PlayerSheet -> sheet.rosterIndex
            is MarketPlayerSheet -> rosterIndexOfUserPlayer(sheet.playerId)
            else -> null
        }

    private fun rosterIndexOfUserPlayer(playerId: Int): Int? {
        val league = requireSeason().league()
        val userTeam = league.teamNamed(league.userTeamName())
        val id = PlayerId.of(playerId)
        val rosterIndex = userTeam.playerIds().indexOf(id)
        if (rosterIndex < 0) {
            return null
        }
        return rosterIndex
    }

    private fun sheetAfterTransfer(sheet: LeagueScreenState, response: TransferResponseView): LeagueScreenState =
        when (sheet) {
            is MarketPlayerSheet -> sheet.copy(player = response.detail(), response = response.response())
            is PlayerSheet -> sheet.copy(
                player = response.detail(),
                returnTo = squadSheetRefreshed(sheet.returnTo),
                renewalResponse = response.response(),
                years = 0,
            )
            else -> sheet
        }

    private fun squadSheetRefreshed(returnTo: LeagueScreenState): LeagueScreenState {
        if (returnTo !is TeamSheet) {
            return returnTo
        }
        val squad = presenter.squad(requireSeason())
        return returnTo.copy(squad = squad)
    }

    private fun selectSheetPlayerTerm(years: Int) {
        val current = screen.value as? PlayerSheet ?: return
        val rosterIndex = current.rosterIndex ?: return
        val currentSeason = requireSeason()
        val player = presenter.playerDetail(currentSeason, rosterIndex, years)
        screen.value = current.copy(player = player, years = years)
    }

    private fun offerSheetPlayerRenewal(years: Int, amountThousands: Int) {
        val current = screen.value as? PlayerSheet ?: return
        val rosterIndex = current.rosterIndex ?: return
        val currentSeason = requireSeason()
        val response = presenter.offerRenewal(currentSeason, rosterIndex, years, amountThousands)
        saveSeason()
        val returnTo = squadSheetRefreshed(current.returnTo)
        screen.value = PlayerSheet(response.player(), returnTo, rosterIndex, response.text(), years)
    }

    private fun reopenSheetPlayerTalks() {
        val current = screen.value as? PlayerSheet ?: return
        val rosterIndex = current.rosterIndex ?: return
        val currentSeason = requireSeason()
        val response = presenter.reopenTalks(currentSeason, rosterIndex)
        saveSeason()
        val returnTo = squadSheetRefreshed(current.returnTo)
        screen.value = PlayerSheet(response.player(), returnTo, rosterIndex, response.text())
    }

    private fun openCoachScreen() {
        if (screen.value !is Home) {
            return
        }
        val currentSeason = requireSeason()
        val view = presenter.coach(currentSeason)
        screen.value = Coach(view)
    }

    private fun askToConfirmTraining(choice: TrainingChoice) {
        val current = screen.value as? Coach ?: return
        if (!current.enabledButtonFor(choice)) {
            return
        }
        screen.value = current.copy(pendingTraining = choice)
    }

    private fun dropTrainingRequest() {
        val current = screen.value as? Coach ?: return
        screen.value = current.copy(pendingTraining = null)
    }

    private fun applyRequestedTraining() {
        val current = screen.value as? Coach ?: return
        val choice = current.pendingTraining ?: return
        val currentSeason = requireSeason()
        val view = presenter.chooseTraining(currentSeason, choice)
        val news = recordNewsAfterClubChange(currentSeason)
        saveSeason()
        val coach = Coach(view)
        screen.value = withRecordNews(news, coach)
    }

    private fun openHistoryScreen() {
        if (screen.value !is Home) {
            return
        }
        val currentSeason = requireSeason()
        val view = presenter.history(currentSeason)
        screen.value = History(view)
    }

    private fun openCupScreen() {
        if (screen.value !is Home) {
            return
        }
        val currentSeason = requireSeason()
        val board = presenter.cup(currentSeason).orElse(null) ?: return
        val latestTurn = latestTurnIndexOf(board)
        screen.value = CupBoard(board, board.mode(), latestTurn)
    }

    private fun latestTurnIndexOf(board: CupBoardView): Int = board.turns().lastIndex.coerceAtLeast(0)

    private fun selectCupViewMode(mode: CupViewMode) {
        val current = screen.value as? CupBoard ?: return
        if (mode == CupViewMode.BRACKET && current.board.mode() != CupViewMode.BRACKET) {
            return
        }
        screen.value = current.copy(selectedView = mode)
    }

    private fun selectCupTurnAt(index: Int) {
        val current = screen.value as? CupBoard ?: return
        if (index !in current.board.turns().indices) {
            return
        }
        screen.value = current.copy(selectedTurn = index)
    }

    private fun openSquadScreen() {
        val current = screen.value as? Home ?: return
        val currentSeason = requireSeason()
        val squad = presenter.squad(currentSeason)
        screen.value = TeamSheet(squad, current)
    }

    private fun openPlayerScreen(index: Int) {
        val current = screen.value as? TeamSheet ?: return
        if (!offersRosterPlayer(current.squad.groups(), index)) {
            return
        }
        val teamName = current.squad.teamName()
        screen.value = squadPlayerSheet(current, teamName, index)
    }

    private fun squadPlayerSheet(squadSheet: TeamSheet, teamName: String, index: Int): PlayerSheet {
        if (squadSheet.returnTo is SeasonSummary) {
            return readOnlyPlayerSheet(squadSheet, teamName, index)
        }
        val player = playerDetailOfTeam(teamName, index)
        return playerSheetOf(player, squadSheet, teamName, index)
    }

    private fun readOnlyPlayerSheet(squadSheet: TeamSheet, teamName: String, index: Int): PlayerSheet {
        val player = presenter.readOnlyPlayerDetail(requireSeason(), teamName, index)
        return PlayerSheet(player, squadSheet)
    }

    private fun openRatedPlayerScreen(teamName: String, playerName: String) {
        val current = screen.value as? MatchRatingsSheet ?: return
        if (!isInspectable(current, teamName, playerName)) {
            return
        }
        val league = leagueInUse()
        val rosterIndex = presenter.rosterIndexOf(league, teamName, playerName)
        if (rosterIndex.isEmpty) {
            return
        }
        val player = playerDetailOfTeam(teamName, rosterIndex.asInt)
        screen.value = playerSheetOf(player, current, teamName, rosterIndex.asInt)
    }

    private fun isInspectable(sheet: MatchRatingsSheet, teamName: String, playerName: String): Boolean =
        sheet.inspectable.any { key -> key.teamName() == teamName && key.playerName() == playerName }

    private fun openLineupPlayerScreen(index: Int) {
        val current = screen.value as? Lineup ?: return
        if (!offersRosterPlayer(current.view.groups(), index)) {
            return
        }
        val currentSeason = requireSeason()
        val player = presenter.playerDetail(currentSeason, index)
        screen.value = PlayerSheet(player, current, index)
    }

    private fun playerSheetOf(
        player: PlayerDetailView,
        returnTo: LeagueScreenState,
        teamName: String,
        index: Int,
    ): PlayerSheet {
        if (isUserTeam(teamName)) {
            return PlayerSheet(player, returnTo, index)
        }
        return PlayerSheet(player, returnTo)
    }

    private fun isUserTeam(teamName: String): Boolean = season?.league()?.userTeamName() == teamName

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
            is Start, is Preparing, is PastSeasons, is Playing -> Unit
            is MatchRatingsSheet -> screen.value = current.returnTo
            is MatchAnalysisSheet -> screen.value = current.returnTo
            is RoundSalesSheet -> screen.value = current.next
            is ManagementMessageSheet -> screen.value = current.next
            is TrackedTeamsSheet -> screen.value = current.next
            is RecordNewsSheet -> screen.value = current.next
            is LoadFailed, is LeagueFailed -> returnToStart()
            is ChoosingTeam -> goBackFromTeamChoice(current)
            is Home -> goBackFromHome(current)
            is PlayerSheet -> screen.value = current.returnTo
            is MarketPlayerSheet -> leaveMarketPlayerSheet(current)
            is TeamSheet -> screen.value = current.returnTo
            is Lineup -> parkLineupAndShowNextMatch(current)
            is Standings, is Leaders, is Management, is Finances, is Market, is Coach, is History, is CupBoard,
            is NextMatch, is RoundAvailability, is RoundFailed, is SeasonSummary, is SeasonStartSheet,
            is RecordBoard -> showHome()
        }
    }

    private fun goBackFromTeamChoice(current: ChoosingTeam) {
        if (current.confirmationRequested) {
            screen.value = current.copy(confirmationRequested = false)
            return
        }
        returnToStart()
    }

    private fun goBackFromHome(current: Home) {
        if (current.exitWithoutSaveRequested || current.seasonEndWarning != null) {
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
        parkedDraft = null
        seasonAwaitingChoice = null
        nextSeason = null
        nextSeasonStart = null
        finishedSummary = null
        roundAvailability = null
        roundSales = null
        roundRecordNews = null
        season = null
        saveFailure = null
        closingFailure = null
    }

    private fun saveSeason() {
        val currentSeason = requireSeason()
        recordDesk.save(currentSeason)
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

    private fun requireNextSeason(): Season = checkNotNull(nextSeason) { "the next season was not prepared" }

    private fun requireSeasonAwaitingChoice(): Season =
        checkNotNull(seasonAwaitingChoice) { "no season is waiting for a team" }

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

        fun standard(
            repository: SeasonRepository,
            viewModePreference: ViewModePreference,
            clubSizeLog: ClubSizeLog,
            recordBooks: RecordBookRepository,
        ): LeagueViewModel {
            val leagueFactory = LeagueFactory.standard()
            val newLeagues = NewLeagueFactory(leagueFactory, Random.Default::nextLong)
            val simulator = leagueSimulatorOf(EnginePolicy.APP)
            val pastRunner = MatchRunner.onSpareProcessors()
            val past = PastSeasonsSimulator.standard(pastRunner)
            val progression = SeasonProgression.standard(past::play, clubSizeLog, simulator)
            val presenter = LeaguePresenter.italian()
            val planner = UserMatchPlanner.standard()
            val seasonWorker = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
            return LeagueViewModel(
                repository,
                newLeagues,
                progression,
                presenter,
                planner,
                seasonWorker,
                viewModePreference,
                recordBooks,
            )
        }

        private fun leagueSimulatorOf(policy: EnginePolicy): LeagueSimulator {
            val engine = policy.leagueEngine.createEngine()
            val runner = MatchRunner.onSpareProcessors()
            return LeagueSimulator.standard().playingOn(engine, runner)
        }
    }
}
