package org.tasktelemetry.matchsimulator.android.league

import java.io.File
import java.io.InputStream
import java.io.OutputStream
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.save.SeasonReader
import org.tasktelemetry.matchsimulator.league.save.SeasonWriter

class FileSeasonRepository(
    directory: File,
    private val write: (Season, OutputStream) -> Unit = SeasonWriter()::write,
    private val read: (InputStream) -> Season = SeasonReader()::read,
) : SeasonRepository {

    private val saveFile = File(directory, SAVE_FILE_NAME)
    private val replacingWriter = ReplacingFileWriter(saveFile)

    override fun hasSave(): Boolean = saveFile.exists()

    override fun load(): Season {
        check(hasSave()) { "there is no saved season in $saveFile" }
        return saveFile.inputStream().use(read)
    }

    override fun save(season: Season) {
        replacingWriter.replaceWith { output -> write(season, output) }
    }

    private companion object {
        const val SAVE_FILE_NAME = "stagione.json"
    }
}
