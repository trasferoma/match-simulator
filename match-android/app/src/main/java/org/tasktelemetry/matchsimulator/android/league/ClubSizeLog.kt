package org.tasktelemetry.matchsimulator.android.league

fun interface ClubSizeLog {

    fun record(rows: List<String>)

    companion object {

        fun none(): ClubSizeLog = ClubSizeLog { }
    }
}
