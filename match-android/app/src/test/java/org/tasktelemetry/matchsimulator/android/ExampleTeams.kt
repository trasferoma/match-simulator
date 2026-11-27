package org.tasktelemetry.matchsimulator.android

import java.nio.file.Path
import org.tasktelemetry.matchsimulator.android.selection.BundledTeam
import org.tasktelemetry.matchsimulator.android.selection.BundledTeams
import org.tasktelemetry.matchsimulator.coach.squad.Squad
import org.tasktelemetry.matchsimulator.teamfile.TeamFileReader

object ExampleTeams {

    const val HOME_FILE = "esempio-casa.json"
    const val AWAY_FILE = "esempio-ospite.json"

    private val assets = DirectoryTeamAssets(Path.of(System.getProperty("teams.dir")))

    private val teams: List<BundledTeam> by lazy { BundledTeams(assets, TeamFileReader.italian()).list() }

    fun assets(): DirectoryTeamAssets = assets

    fun home(): Squad = squadOf(HOME_FILE)

    fun away(): Squad = squadOf(AWAY_FILE)

    private fun squadOf(fileName: String): Squad {
        val team = teams.first { it.fileName == fileName }
        return (team as BundledTeam.Valid).squad
    }
}
