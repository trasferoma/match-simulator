package org.tasktelemetry.matchsimulator.android.selection

import java.nio.file.Path
import org.tasktelemetry.matchsimulator.teamfile.InvalidTeamFileException
import org.tasktelemetry.matchsimulator.teamfile.TeamFileReader

class BundledTeams(private val assets: TeamAssets, private val reader: TeamFileReader) {

    fun list(): List<BundledTeam> {
        val fileNames = assets.fileNames().sorted()
        return fileNames.map(::load)
    }

    private fun load(fileName: String): BundledTeam {
        val source = Path.of(TEAMS_DIRECTORY, fileName)
        return try {
            val squad = reader.read({ assets.open(fileName) }, source)
            BundledTeam.Valid(fileName, squad)
        } catch (invalid: InvalidTeamFileException) {
            val message = invalid.message.orEmpty()
            BundledTeam.Invalid(fileName, message)
        }
    }
}
