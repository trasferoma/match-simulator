package org.tasktelemetry.matchsimulator.android.league

import java.io.File
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.tasktelemetry.matchsimulator.league.records.RecordBook
import org.tasktelemetry.matchsimulator.league.records.RecordHolder
import org.tasktelemetry.matchsimulator.league.records.RecordKey
import org.tasktelemetry.matchsimulator.league.records.RecordKind
import org.tasktelemetry.matchsimulator.league.records.RecordMark

class FileRecordBookRepositoryTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun savingANewSeasonDoesNotTouchTheRecordBookSavedBesideIt() {
        val books = FileRecordBookRepository(directory)
        val key = RecordKey.of(RecordKind.WIN_MARGIN)
        val mark = RecordMark.ofSingleEvent(4, RecordHolder.of("Atletico Rovigo", 2))
        val book = RecordBook.of(mapOf(key to mark))
        books.save(book)
        val bookFile = File(directory, "record.json")
        val bytesBefore = bookFile.readBytes()

        FileSeasonRepository(directory).save(seasonWithoutEconomy())

        assertThat(bookFile.readBytes()).isEqualTo(bytesBefore)
        assertThat(books.load()).isEqualTo(book)
        assertThat(directory.list()).containsExactlyInAnyOrder("record.json", "stagione.json")
    }
}
