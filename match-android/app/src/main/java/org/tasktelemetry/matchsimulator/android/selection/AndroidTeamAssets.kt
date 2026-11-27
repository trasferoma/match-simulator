package org.tasktelemetry.matchsimulator.android.selection

import android.content.res.AssetManager
import java.io.InputStream

class AndroidTeamAssets(private val assets: AssetManager) : TeamAssets {

    override fun fileNames(): List<String> = assets.list(TEAMS_DIRECTORY).orEmpty().toList()

    override fun open(fileName: String): InputStream = assets.open("$TEAMS_DIRECTORY/$fileName")
}
