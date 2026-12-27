package org.tasktelemetry.matchsimulator.android.league

import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import org.tasktelemetry.matchsimulator.league.records.RecordBook
import org.tasktelemetry.matchsimulator.league.save.RecordBookReader
import org.tasktelemetry.matchsimulator.league.save.RecordBookWriter

class FileRecordBookRepository(
    private val directory: File,
    private val write: (RecordBook, OutputStream) -> Unit = RecordBookWriter()::write,
    private val read: (InputStream) -> RecordBook = RecordBookReader()::read,
) : RecordBookRepository {

    private val bookFile = File(directory, BOOK_FILE_NAME)
    private val replacingWriter = ReplacingFileWriter(bookFile)

    override fun load(): RecordBook {
        if (!bookFile.exists()) {
            return RecordBook.empty()
        }
        return bookFile.inputStream().use(read)
    }

    override fun save(book: RecordBook) {
        replacingWriter.replaceWith { output -> write(book, output) }
    }

    override fun setAsideUnreadableBook() {
        val bookPath = bookFile.toPath()
        val copyPath = unusedCopyFile().toPath()
        Files.move(bookPath, copyPath)
    }

    private fun unusedCopyFile(): File =
        generateSequence(FIRST_COPY) { number -> number + 1 }
            .map { number -> File(directory, "$COPY_NAME_PREFIX$number$COPY_NAME_SUFFIX") }
            .first { copy -> !copy.exists() }

    private companion object {
        const val BOOK_FILE_NAME = "record.json"
        const val COPY_NAME_PREFIX = "record-illeggibile-"
        const val COPY_NAME_SUFFIX = ".json"
        const val FIRST_COPY = 1
    }
}
