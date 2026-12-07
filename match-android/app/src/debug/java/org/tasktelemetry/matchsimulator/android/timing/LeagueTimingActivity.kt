package org.tasktelemetry.matchsimulator.android.timing

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.annotation.StringRes
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.concurrent.thread
import org.tasktelemetry.matchsimulator.android.R
import org.tasktelemetry.matchsimulator.android.theme.MatchSimulatorTheme
import org.tasktelemetry.matchsimulator.android.theme.ScreenColumn
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory
import org.tasktelemetry.matchsimulator.league.model.League
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.save.SeasonReader
import org.tasktelemetry.matchsimulator.league.save.SeasonWriter
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator

class LeagueTimingActivity : ComponentActivity() {

    private val lines = mutableStateOf(emptyList<String>())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MatchSimulatorTheme {
                TimingScreen(lines.value)
            }
        }
        thread(name = WORKER_NAME, block = this::measureLeagueShowingFailures)
    }

    private fun measureLeagueShowingFailures() {
        try {
            measureLeague()
        } catch (failure: Exception) {
            showFailure(failure)
        }
    }

    private fun measureLeague() {
        showDevice()
        showRunning()
        val league = measureGeneration()
        val season = startSeasonWithUserTeam(league)
        measureRounds(season)
        measureSaveAndLoad(season)
        showDone()
    }

    private fun measureGeneration(): League {
        val generation = timed { LeagueFactory.standard().bundled() }
        val label = getString(R.string.timing_label_generation)
        showTime(label, generation.nanos)
        return generation.value
    }

    private fun startSeasonWithUserTeam(league: League): Season {
        val userTeam = league.groups().first().teamNames().first()
        val leagueWithUserTeam = league.withUserTeam(userTeam)
        return Season(leagueWithUserTeam)
    }

    private fun measureRounds(season: Season) {
        val simulator = LeagueSimulator.standard()
        repeat(WARM_UP_ROUNDS) { simulator.simulateRound(season) }
        val roundTimes = repeatedNanos(MEASURED_REPEATS) { simulator.simulateRound(season) }
        showTimes(roundTimes, R.string.timing_label_round, R.string.timing_label_round_average)
    }

    private fun measureSaveAndLoad(season: Season) {
        val writer = SeasonWriter()
        val reader = SeasonReader()
        val saved = saveToMemory(writer, season)
        loadFromMemory(reader, saved)
        val saveTimes = repeatedNanos(MEASURED_REPEATS) { saveToMemory(writer, season) }
        val loadTimes = repeatedNanos(MEASURED_REPEATS) { loadFromMemory(reader, saved) }
        showSize(saved)
        showTimes(saveTimes, R.string.timing_label_save, R.string.timing_label_save_average)
        showTimes(loadTimes, R.string.timing_label_load, R.string.timing_label_load_average)
    }

    private fun saveToMemory(writer: SeasonWriter, season: Season): ByteArray {
        val output = ByteArrayOutputStream()
        writer.write(season, output)
        return output.toByteArray()
    }

    private fun loadFromMemory(reader: SeasonReader, saved: ByteArray): Season {
        val input = ByteArrayInputStream(saved)
        return reader.read(input)
    }

    private fun showDevice() {
        val text = getString(R.string.timing_device, Build.MODEL, Build.VERSION.RELEASE, Build.VERSION.SDK_INT)
        show(text)
    }

    private fun showRunning() {
        val text = getString(R.string.timing_running)
        show(text)
    }

    private fun showDone() {
        val text = getString(R.string.timing_done)
        show(text)
    }

    private fun showFailure(failure: Exception) {
        val description = failure.toString()
        val text = getString(R.string.timing_failed, description)
        show(text)
    }

    private fun showSize(saved: ByteArray) {
        val text = getString(R.string.timing_size, saved.size)
        show(text)
    }

    private fun showTimes(nanos: List<Long>, @StringRes eachLabel: Int, @StringRes averageLabel: Int) {
        for ((index, value) in nanos.withIndex()) {
            val attempt = index + 1
            val label = getString(eachLabel, attempt)
            showTime(label, value)
        }
        val average = nanos.average().toLong()
        val averageText = getString(averageLabel)
        showTime(averageText, average)
    }

    private fun showTime(label: String, nanos: Long) {
        val seconds = nanos / NANOS_PER_SECOND
        val text = getString(R.string.timing_line, label, seconds)
        show(text)
    }

    private fun show(line: String) {
        lines.value = lines.value + line
    }

    private companion object {
        const val WORKER_NAME = "league-timing"
        const val WARM_UP_ROUNDS = 3
        const val MEASURED_REPEATS = 3
        const val NANOS_PER_SECOND = 1_000_000_000.0
    }
}

@Composable
private fun TimingScreen(lines: List<String>) {
    ScreenColumn {
        for (line in lines) {
            Text(line)
        }
    }
}

private class Timed<T>(val value: T, val nanos: Long)

private fun <T> timed(action: () -> T): Timed<T> {
    val start = System.nanoTime()
    val value = action()
    val nanos = System.nanoTime() - start
    return Timed(value, nanos)
}

private fun repeatedNanos(times: Int, action: () -> Unit): List<Long> =
    List(times) { timed(action).nanos }
