package org.tasktelemetry.matchsimulator.android.league

import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import org.tasktelemetry.matchsimulator.league.model.Season
import org.tasktelemetry.matchsimulator.league.save.SeasonReader
import org.tasktelemetry.matchsimulator.league.save.SeasonWriter

class FileSeasonRepository(
    private val directory: File,
    private val write: (Season, OutputStream) -> Unit = SeasonWriter()::write,
    private val read: (InputStream) -> Season = SeasonReader()::read,
) : SeasonRepository {

    private val saveFile = File(directory, SAVE_FILE_NAME)
    private val temporaryFile = File(directory, TEMPORARY_FILE_NAME)

    override fun hasSave(): Boolean = saveFile.exists()

    override fun load(): Season {
        check(hasSave()) { "there is no saved season in $saveFile" }
        return saveFile.inputStream().use(read)
    }

    override fun save(season: Season) {
        val directoryPath = directory.toPath()
        Files.createDirectories(directoryPath)
        try {
            writeTemporaryFile(season)
            replaceSaveFileWithTemporaryFile()
        } catch (failure: Exception) {
            temporaryFile.delete()
            throw failure
        }
    }

    private fun writeTemporaryFile(season: Season) {
        FileOutputStream(temporaryFile).use { output ->
            write(season, output)
            output.fd.sync()
        }
    }

    private fun replaceSaveFileWithTemporaryFile() {
        val temporaryPath = temporaryFile.toPath()
        val savePath = saveFile.toPath()
        Files.move(
            temporaryPath,
            savePath,
            StandardCopyOption.ATOMIC_MOVE,
            StandardCopyOption.REPLACE_EXISTING,
        )
    }

    private companion object {
        const val SAVE_FILE_NAME = "stagione.json"
        const val TEMPORARY_FILE_NAME = "stagione.json.tmp"
    }
}
