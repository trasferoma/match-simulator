package org.tasktelemetry.matchsimulator.android.selection

import java.io.InputStream

const val TEAMS_DIRECTORY = "teams"

interface TeamAssets {

    fun fileNames(): List<String>

    fun open(fileName: String): InputStream
}
