package org.tasktelemetry.matchsimulator.android.selection

import androidx.compose.runtime.saveable.listSaver
import org.tasktelemetry.matchsimulator.engine.MatchSide

data class TeamChoice(
    val homeFileName: String,
    val awayFileName: String,
    val seedText: String,
    val controlledSide: MatchSide? = null,
    val viewMode: MatchViewMode = MatchViewMode.DEFAULT,
) {

    fun withHome(fileName: String): TeamChoice = copy(homeFileName = fileName)

    fun withAway(fileName: String): TeamChoice = copy(awayFileName = fileName)

    fun withSeedText(text: String): TeamChoice = copy(seedText = text)

    fun withControlledSide(side: MatchSide?): TeamChoice = copy(controlledSide = side)

    fun withViewMode(mode: MatchViewMode): TeamChoice = copy(viewMode = mode)

    fun canPlayWith(teams: List<BundledTeam>): Boolean =
        homeIn(teams) != null && awayIn(teams) != null && !isQuickWithoutGuidedTeam()

    fun requestFor(
        teams: List<BundledTeam>,
        seed: Long,
        selections: MatchSelections = MatchSelections.free(),
    ): MatchRequest? {
        val home = homeIn(teams) ?: return null
        val away = awayIn(teams) ?: return null
        return MatchRequest(home.squad, away.squad, seed, controlledSide, viewMode, selections = selections)
    }

    fun guidedTeam(teams: List<BundledTeam>): GuidedTeam? {
        val side = controlledSide ?: return null
        val team = teamOn(side, teams) ?: return null
        return GuidedTeam(team.squad, side)
    }

    private fun isQuickWithoutGuidedTeam(): Boolean = viewMode == MatchViewMode.QUICK && controlledSide == null

    private fun teamOn(side: MatchSide, teams: List<BundledTeam>): BundledTeam.Valid? =
        when (side) {
            MatchSide.HOME -> homeIn(teams)
            MatchSide.AWAY -> awayIn(teams)
        }

    private fun homeIn(teams: List<BundledTeam>): BundledTeam.Valid? = validTeamIn(teams, homeFileName)

    private fun awayIn(teams: List<BundledTeam>): BundledTeam.Valid? = validTeamIn(teams, awayFileName)

    private fun validTeamIn(teams: List<BundledTeam>, fileName: String): BundledTeam.Valid? =
        teams.filterIsInstance<BundledTeam.Valid>().firstOrNull { it.fileName == fileName }

    companion object {

        private const val NO_SEED_TEXT = ""
        private const val NO_CONTROLLED_SIDE = ""

        val Saver = listSaver<TeamChoice, String>(
            save = {
                val controlledSide = controlledSideName(it.controlledSide)
                listOf(it.homeFileName, it.awayFileName, it.seedText, controlledSide, it.viewMode.name)
            },
            restore = {
                val controlledSide = controlledSideOf(it[3])
                val viewMode = MatchViewMode.valueOf(it[4])
                TeamChoice(it[0], it[1], it[2], controlledSide, viewMode)
            },
        )

        private fun controlledSideName(side: MatchSide?): String = side?.name ?: NO_CONTROLLED_SIDE

        private fun controlledSideOf(name: String): MatchSide? =
            if (name == NO_CONTROLLED_SIDE) null else MatchSide.valueOf(name)

        fun initial(teams: List<BundledTeam>, viewMode: MatchViewMode = MatchViewMode.DEFAULT): TeamChoice {
            val firstValid = teams.filterIsInstance<BundledTeam.Valid>().firstOrNull()
            val fileName = firstValid?.fileName.orEmpty()
            return TeamChoice(fileName, fileName, NO_SEED_TEXT, viewMode = viewMode)
        }
    }
}
