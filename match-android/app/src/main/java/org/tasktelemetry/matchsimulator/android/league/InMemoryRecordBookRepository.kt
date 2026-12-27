package org.tasktelemetry.matchsimulator.android.league

import org.tasktelemetry.matchsimulator.league.records.RecordBook

class InMemoryRecordBookRepository : RecordBookRepository {

    @Volatile
    private var savedBook: RecordBook = RecordBook.empty()

    override fun load(): RecordBook = savedBook

    override fun save(book: RecordBook) {
        savedBook = book
    }

    override fun setAsideUnreadableBook() {
        savedBook = RecordBook.empty()
    }
}
