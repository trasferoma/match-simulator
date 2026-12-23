package org.tasktelemetry.matchsimulator.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import java.io.File
import org.tasktelemetry.matchsimulator.android.league.ClubSizeLog
import org.tasktelemetry.matchsimulator.android.league.FileClubSizeLog
import org.tasktelemetry.matchsimulator.android.league.FileSeasonRepository
import org.tasktelemetry.matchsimulator.android.league.SeasonRepository
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeLogFormatter
import org.tasktelemetry.matchsimulator.narration.SetupDescription
import org.tasktelemetry.matchsimulator.android.selection.AndroidTeamAssets
import org.tasktelemetry.matchsimulator.android.selection.BundledTeam
import org.tasktelemetry.matchsimulator.android.selection.BundledTeams
import org.tasktelemetry.matchsimulator.android.selection.SeedInput
import org.tasktelemetry.matchsimulator.android.selection.SharedPreferencesViewModePreference
import org.tasktelemetry.matchsimulator.android.theme.MatchSimulatorTheme
import org.tasktelemetry.matchsimulator.message.UserMessages
import org.tasktelemetry.matchsimulator.teamfile.TeamFileReader

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val teams = loadBundledTeams()
        val seedInput = SeedInput()
        val messages = UserMessages.italian()
        val setupDescription = SetupDescription(messages)
        val repository = seasonRepository()
        val viewModePreference = SharedPreferencesViewModePreference.inside(this)
        val clubSizeLog = clubSizeLog()
        setContent {
            MatchSimulatorTheme {
                MatchSimulatorApp(teams, seedInput, setupDescription, repository, viewModePreference, clubSizeLog)
            }
        }
    }

    private fun clubSizeLog(): ClubSizeLog {
        val directory = getExternalFilesDir(null) ?: filesDir
        val file = File(directory, CLUB_SIZE_LOG_FILE_NAME)
        val header = ClubSizeLogFormatter.standard().header()
        return FileClubSizeLog(file, header)
    }

    private fun seasonRepository(): SeasonRepository {
        val directory = File(filesDir, SAVE_DIRECTORY_NAME)
        return FileSeasonRepository(directory)
    }

    private fun loadBundledTeams(): List<BundledTeam> {
        val teamAssets = AndroidTeamAssets(assets)
        val reader = TeamFileReader.italian()
        return BundledTeams(teamAssets, reader).list()
    }

    private companion object {

        const val SAVE_DIRECTORY_NAME = "campionato"
        const val CLUB_SIZE_LOG_FILE_NAME = "registro-dimensione-club.csv"
    }
}
