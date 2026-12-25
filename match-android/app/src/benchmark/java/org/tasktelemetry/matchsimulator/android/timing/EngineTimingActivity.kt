package org.tasktelemetry.matchsimulator.android.timing

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import kotlin.concurrent.thread
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.selection.AndroidTeamAssets
import org.tasktelemetry.matchsimulator.android.selection.BundledTeam
import org.tasktelemetry.matchsimulator.android.selection.BundledTeams
import org.tasktelemetry.matchsimulator.android.theme.MatchSimulatorTheme
import org.tasktelemetry.matchsimulator.android.theme.ScrollableScreenColumn
import org.tasktelemetry.matchsimulator.coach.squad.Squad
import org.tasktelemetry.matchsimulator.engine.MatchEngine
import org.tasktelemetry.matchsimulator.engine.SimulationEngine
import org.tasktelemetry.matchsimulator.engine.agents.AgentMatchEngine
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig
import org.tasktelemetry.matchsimulator.engine.config.agents.AgentEngineConfig
import org.tasktelemetry.matchsimulator.teamfile.TeamFileReader

class EngineTimingActivity : ComponentActivity() {

    private val timer = EngineTimer(MEASURED_MATCHES, THREADS, WARM_UP_MATCHES)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            MatchSimulatorTheme {
                EngineTimingScreen(lines.value)
            }
        }
        startMeasurementOncePerProcess()
    }

    private fun startMeasurementOncePerProcess() {
        if (isMeasurementStarted) {
            return
        }
        isMeasurementStarted = true
        thread(name = WORKER_NAME, block = this::measureEnginesShowingFailures)
    }

    private fun measureEnginesShowingFailures() {
        try {
            measureEngines()
        } catch (failure: Exception) {
            showFailure(failure)
        }
    }

    private fun measureEngines() {
        showDevice()
        showText(R.string.engine_timing_running)
        val runner = referenceMatchRunner()
        val current = createCurrentEngine()
        val agents = createAgentEngine()
        showFingerprints(runner, agents)
        measureEngine(runner, current, R.string.engine_timing_engine_current)
        measureEngine(runner, agents, R.string.engine_timing_engine_agents)
        showText(R.string.engine_timing_done)
    }

    private fun createCurrentEngine(): SimulationEngine {
        val rules = EngineConfig.defaults()
        return MatchEngine(rules)
    }

    private fun createAgentEngine(): SimulationEngine {
        val rules = EngineConfig.defaults()
        val config = AgentEngineConfig.defaults()
        return AgentMatchEngine(rules, config)
    }

    private fun referenceMatchRunner(): MatchRunner {
        val teamAssets = AndroidTeamAssets(assets)
        val reader = TeamFileReader.italian()
        val teams = BundledTeams(teamAssets, reader).list()
        val home = squadOf(teams, HOME_TEAM_FILE)
        val away = squadOf(teams, AWAY_TEAM_FILE)
        return MatchRunner(home, away)
    }

    private fun squadOf(teams: List<BundledTeam>, fileName: String): Squad {
        val validTeams = teams.filterIsInstance<BundledTeam.Valid>()
        val team = validTeams.single { it.fileName == fileName }
        return team.squad
    }

    private fun showFingerprints(runner: MatchRunner, engine: SimulationEngine) {
        showText(R.string.engine_timing_fingerprints)
        for (seed in FINGERPRINT_SEEDS) {
            val fingerprint = runner.fingerprintOf(engine, seed)
            val line = getString(R.string.engine_timing_fingerprint, seed, fingerprint)
            show(line)
        }
    }

    private fun measureEngine(runner: MatchRunner, engine: SimulationEngine, @StringRes engineLabel: Int) {
        val engineName = getString(engineLabel)
        measureCompleteMatches(runner, engine, engineName)
        val mode = getString(R.string.engine_timing_mode_engine_only)
        measureMode(engineName, mode) { seed -> runner.playEngineOnly(engine, seed) }
    }

    private fun measureCompleteMatches(runner: MatchRunner, engine: SimulationEngine, engineName: String) {
        val mode = getString(R.string.engine_timing_mode_complete)
        if (!runner.acceptsInterventions(engine)) {
            val line = getString(R.string.engine_timing_unavailable, engineName, mode)
            show(line)
            return
        }
        measureMode(engineName, mode) { seed -> runner.playComplete(engine, seed) }
    }

    private fun measureMode(engineName: String, mode: String, playMatch: (Long) -> Int) {
        val section = getString(R.string.engine_timing_section, engineName, mode)
        show(section)
        val timing = timer.measure(playMatch)
        showTiming(timing)
    }

    private fun showTiming(timing: EngineTiming) {
        showSingleMatch(timing.singleMatchNanos)
        showMatchesInRow(timing.inRowNanos)
        showMatchesInParallel(timing.parallelNanos)
        val checksum = getString(R.string.engine_timing_checksum, timing.eventsRead)
        show(checksum)
    }

    private fun showSingleMatch(nanos: Long) {
        val millis = nanos / NANOS_PER_MILLI
        val line = getString(R.string.engine_timing_single, millis)
        show(line)
    }

    private fun showMatchesInRow(nanos: Long) {
        val millisPerMatch = nanos / NANOS_PER_MILLI / timer.matches
        val seconds = nanos / NANOS_PER_SECOND
        val line = getString(R.string.engine_timing_row, timer.matches, millisPerMatch, seconds)
        show(line)
    }

    private fun showMatchesInParallel(nanos: Long) {
        val millisPerMatch = nanos / NANOS_PER_MILLI / timer.matches
        val seconds = nanos / NANOS_PER_SECOND
        val line = getString(R.string.engine_timing_parallel, timer.matches, timer.threads, millisPerMatch, seconds)
        show(line)
    }

    private fun showDevice() {
        val text = getString(R.string.engine_timing_device, Build.MODEL, Build.VERSION.RELEASE, Build.VERSION.SDK_INT)
        show(text)
    }

    private fun showFailure(failure: Exception) {
        val description = failure.toString()
        val text = getString(R.string.engine_timing_failed, description)
        show(text)
    }

    private fun showText(@StringRes label: Int) {
        val text = getString(label)
        show(text)
    }

    private fun show(line: String) {
        lines.value = lines.value + line
    }

    private companion object {
        val lines = mutableStateOf(emptyList<String>())
        var isMeasurementStarted = false

        const val WORKER_NAME = "engine-timing"
        const val HOME_TEAM_FILE = "esempio-casa.json"
        const val AWAY_TEAM_FILE = "esempio-ospite.json"
        const val WARM_UP_MATCHES = 30
        const val MEASURED_MATCHES = 30
        const val THREADS = 8
        const val NANOS_PER_MILLI = 1_000_000.0
        const val NANOS_PER_SECOND = 1_000_000_000.0
        val FINGERPRINT_SEEDS = listOf(1L, 2L, 3L)
    }
}

@Composable
private fun EngineTimingScreen(lines: List<String>) {
    val style = MaterialTheme.typography.bodySmall
    ScrollableScreenColumn {
        for (line in lines) {
            Text(line, style = style)
        }
    }
}
