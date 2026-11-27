package org.tasktelemetry.matchsimulator.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import org.tasktelemetry.matchsimulator.narration.SetupDescription
import org.tasktelemetry.matchsimulator.android.selection.AndroidTeamAssets
import org.tasktelemetry.matchsimulator.android.selection.BundledTeam
import org.tasktelemetry.matchsimulator.android.selection.BundledTeams
import org.tasktelemetry.matchsimulator.android.selection.SeedInput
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
        setContent {
            MatchSimulatorTheme {
                MatchSimulatorApp(teams, seedInput, setupDescription)
            }
        }
    }

    private fun loadBundledTeams(): List<BundledTeam> {
        val teamAssets = AndroidTeamAssets(assets)
        val reader = TeamFileReader.italian()
        return BundledTeams(teamAssets, reader).list()
    }
}
