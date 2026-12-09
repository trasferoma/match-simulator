package org.tasktelemetry.matchsimulator.android.selection

import androidx.lifecycle.ViewModel
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.tasktelemetry.matchsimulator.android.league.LineupControls
import org.tasktelemetry.matchsimulator.android.selection.FriendlyLineupState.Guided
import org.tasktelemetry.matchsimulator.android.selection.FriendlyLineupState.Unguided
import org.tasktelemetry.matchsimulator.coach.config.CoachConfig
import org.tasktelemetry.matchsimulator.coach.human.LineupLetter
import org.tasktelemetry.matchsimulator.coach.lineup.SideSelection
import org.tasktelemetry.matchsimulator.league.availability.MatchSquad
import org.tasktelemetry.matchsimulator.league.lineup.LineupDesk
import org.tasktelemetry.matchsimulator.league.presentation.LeaguePresenter
import org.tasktelemetry.matchsimulator.league.presentation.LineupPresenter
import org.tasktelemetry.matchsimulator.league.presentation.LineupView

class FriendlyLineupViewModel(
    private val lineupPresenter: LineupPresenter,
    private val config: CoachConfig,
    private val worker: ExecutorCoroutineDispatcher,
) : ViewModel(), LineupControls {

    private val commandScope = scopeOnTheWorker()
    private val current = MutableStateFlow<FriendlyLineupState>(Unguided)

    val state: StateFlow<FriendlyLineupState> = current.asStateFlow()

    fun follow(team: GuidedTeam?) = enqueue { followTeam(team) }

    fun openLineup() = enqueue(::openSheet)

    override fun chooseFormation(index: Int) = enqueue { chooseFormationAt(index) }

    override fun chooseStyle(index: Int) = enqueue { chooseStyleAt(index) }

    override fun selectLetter(letter: LineupLetter) = enqueue { selectLetterOnDesk(letter) }

    override fun tapPlayer(index: Int) = enqueue { tapPlayerOnDesk(index) }

    override fun confirmLineup() = enqueue(::confirmDraft)

    override fun back() = enqueue(::closeSheet)

    override fun onCleared() {
        commandScope.cancel()
        worker.close()
    }

    private fun enqueue(command: () -> Unit) {
        commandScope.launch { command() }
    }

    private fun followTeam(team: GuidedTeam?) {
        if (team == null) {
            current.value = Unguided
            return
        }
        val guided = current.value as? Guided
        if (guided?.team == team) {
            return
        }
        current.value = guidedBy(team)
    }

    private fun guidedBy(team: GuidedTeam): Guided {
        val matchSquad = MatchSquad.of(team.squad)
        val desk = LineupDesk.openEmpty(matchSquad, config)
        val view = lineupPresenter.view(desk)
        return Guided(team, desk, view, sheetOpen = false, confirmed = null)
    }

    private fun openSheet() {
        val guided = current.value as? Guided ?: return
        current.value = guided.copy(sheetOpen = true, confirmed = null)
    }

    private fun closeSheet() {
        val guided = guidedWithOpenSheet() ?: return
        current.value = guided.copy(sheetOpen = false)
    }

    private fun chooseFormationAt(index: Int) {
        val guided = guidedWithOpenSheet() ?: return
        if (index !in guided.view.formations().indices) {
            return
        }
        val changedDesk = guided.desk.chooseFormation(index)
        showDesk(guided, changedDesk)
    }

    private fun chooseStyleAt(index: Int) {
        val guided = guidedWithOpenSheet() ?: return
        if (index !in guided.view.styles().indices) {
            return
        }
        val changedDesk = guided.desk.chooseStyle(index)
        showDesk(guided, changedDesk)
    }

    private fun selectLetterOnDesk(letter: LineupLetter) {
        val guided = guidedWithOpenSheet() ?: return
        val changedDesk = guided.desk.selectLetter(letter)
        showDesk(guided, changedDesk)
    }

    private fun tapPlayerOnDesk(index: Int) {
        val guided = guidedWithOpenSheet() ?: return
        if (!offersPlayer(guided.view, index)) {
            return
        }
        val changedDesk = guided.desk.tapPlayer(index)
        showDesk(guided, changedDesk)
    }

    private fun confirmDraft() {
        val guided = guidedWithOpenSheet() ?: return
        val draft = guided.desk.completeDraft().orElse(null) ?: return
        val unavailable = guided.desk.matchSquad().unavailable()
        val selection = SideSelection.chosen(unavailable, draft)
        current.value = guided.copy(sheetOpen = false, confirmed = selection)
    }

    private fun showDesk(guided: Guided, desk: LineupDesk) {
        val view = lineupPresenter.view(desk)
        current.value = guided.copy(desk = desk, view = view)
    }

    private fun guidedWithOpenSheet(): Guided? {
        val guided = current.value as? Guided ?: return null
        return guided.takeIf { it.sheetOpen }
    }

    private fun offersPlayer(view: LineupView, index: Int): Boolean =
        view.groups().any { group -> group.players().any { player -> player.index() == index } }

    private fun scopeOnTheWorker(): CoroutineScope {
        val job = SupervisorJob()
        return CoroutineScope(job + worker)
    }

    companion object {

        fun standard(): FriendlyLineupViewModel {
            val presenter = LeaguePresenter.italian()
            val lineupPresenter = presenter.lineupPresenter()
            val config = CoachConfig.defaults()
            val worker = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
            return FriendlyLineupViewModel(lineupPresenter, config, worker)
        }
    }
}
