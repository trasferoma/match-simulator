package org.tasktelemetry.matchsimulator.android.league

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.save.InvalidSaveFileException
import org.tasktelemetry.matchsimulator.league.save.SeasonReader
import org.tasktelemetry.matchsimulator.league.save.SeasonWriter

class InMemorySeasonRepository(
    saved: Season? = null,
    private val beforeSaving: () -> Unit = {},
) : SeasonRepository {

    @Volatile
    private var savedBytes: ByteArray? = saved?.let { season -> bytesOf(season) }

    @Volatile
    private var saveFailure: () -> Throwable = { IOException(DISK_FULL) }

    @Volatile
    private var loadFailure: Throwable? = null

    private val remainingSaveFailures = AtomicInteger(0)
    private val saveAttempts = AtomicInteger(0)
    private val completedSaves = AtomicInteger(0)
    private val savingThreads = CopyOnWriteArrayList<Thread>()
    private val loadingThreads = CopyOnWriteArrayList<Thread>()

    val saveAttemptCount: Int
        get() = saveAttempts.get()

    val savedCount: Int
        get() = completedSaves.get()

    val threadsThatSaved: List<Thread>
        get() = savingThreads.toList()

    val threadsThatLoaded: List<Thread>
        get() = loadingThreads.toList()

    fun failSaving(times: Int, failure: () -> Throwable = { IOException(DISK_FULL) }) {
        saveFailure = failure
        remainingSaveFailures.set(times)
    }

    fun failLoadingWith(failure: Throwable) {
        loadFailure = failure
    }

    fun savedFileContent(): ByteArray? = savedBytes?.copyOf()

    fun savedSeason(): Season {
        val bytes = checkNotNull(savedBytes) { "nothing has been saved" }
        return SeasonReader().read(ByteArrayInputStream(bytes))
    }

    override fun hasSave(): Boolean = savedBytes != null

    override fun load(): Season {
        loadingThreads.add(Thread.currentThread())
        loadFailure?.let { failure -> throw failure }
        return savedSeason()
    }

    override fun save(season: Season) {
        savingThreads.add(Thread.currentThread())
        saveAttempts.incrementAndGet()
        beforeSaving()
        if (consumeOneProgrammedFailure()) {
            throw saveFailure()
        }
        savedBytes = bytesOf(season)
        completedSaves.incrementAndGet()
    }

    private fun consumeOneProgrammedFailure(): Boolean {
        val remaining = remainingSaveFailures.getAndUpdate { count -> maxOf(count - 1, 0) }
        return remaining > 0
    }

    companion object {

        private const val DISK_FULL = "the disk is full"
        private const val NOT_A_SAVE = "questo non è un salvataggio"

        fun corruptedFileFailure(): InvalidSaveFileException {
            val content = NOT_A_SAVE.toByteArray()
            val failure = runCatching { SeasonReader().read(ByteArrayInputStream(content)) }.exceptionOrNull()
            return failure as InvalidSaveFileException
        }

        private fun bytesOf(season: Season): ByteArray {
            val output = ByteArrayOutputStream()
            SeasonWriter().write(season, output)
            return output.toByteArray()
        }
    }
}
