package org.tasktelemetry.matchsimulator.android.league

import org.tasktelemetry.matchsimulator.league.records.RecordBook

interface RecordBookRepository {

    fun load(): RecordBook

    fun save(book: RecordBook)

    fun setAsideUnreadableBook()
}
