package org.tasktelemetry.matchsimulator.android.selection

import androidx.compose.runtime.saveable.listSaver

data class TeamChoice(val homeFileName: String, val awayFileName: String, val seedText: String) {

    fun withHome(fileName: String): TeamChoice = copy(homeFileName = fileName)

    fun withAway(fileName: String): TeamChoice = copy(awayFileName = fileName)

    fun withSeedText(text: String): TeamChoice = copy(seedText = text)

    fun canPlayWith(teams: List<BundledTeam>): Boolean = homeIn(teams) != null && awayIn(teams) != null

    fun requestFor(teams: List<BundledTeam>, seed: Long): MatchRequest? {
        val home = homeIn(teams) ?: return null
        val away = awayIn(teams) ?: return null
        return MatchRequest(home, away, seed)
    }

    private fun homeIn(teams: List<BundledTeam>): BundledTeam.Valid? = validTeamIn(teams, homeFileName)

    private fun awayIn(teams: List<BundledTeam>): BundledTeam.Valid? = validTeamIn(teams, awayFileName)

    private fun validTeamIn(teams: List<BundledTeam>, fileName: String): BundledTeam.Valid? =
        teams.filterIsInstance<BundledTeam.Valid>().firstOrNull { it.fileName == fileName }

    companion object {

        private const val NO_SEED_TEXT = ""

        val Saver = listSaver<TeamChoice, String>(
            save = { listOf(it.homeFileName, it.awayFileName, it.seedText) },
            restore = { TeamChoice(it[0], it[1], it[2]) },
        )

        fun initial(teams: List<BundledTeam>): TeamChoice {
            val firstValid = teams.filterIsInstance<BundledTeam.Valid>().firstOrNull()
            val fileName = firstValid?.fileName.orEmpty()
            return TeamChoice(fileName, fileName, NO_SEED_TEXT)
        }
    }
}
