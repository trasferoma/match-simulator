package org.tasktelemetry.matchsimulator.android

import java.io.InputStream
import java.nio.file.Files
import java.nio.file.Path
import org.tasktelemetry.matchsimulator.android.selection.TeamAssets

class DirectoryTeamAssets(private val directory: Path) : TeamAssets {

    override fun fileNames(): List<String> =
        Files.list(directory).use { files -> files.map { it.fileName.toString() }.toList() }

    override fun open(fileName: String): InputStream = Files.newInputStream(directory.resolve(fileName))
}
