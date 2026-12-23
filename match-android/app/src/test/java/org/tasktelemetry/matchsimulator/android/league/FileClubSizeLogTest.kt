package org.tasktelemetry.matchsimulator.android.league

import java.io.File
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class FileClubSizeLogTest {

    @TempDir
    lateinit var root: File

    @Test
    fun theHeaderIsWrittenOnlyWhenTheFileDoesNotExistSoDifferentGamesAccumulateInTheSameFile() {
        val file = File(File(root, "files"), "registro.csv")
        val firstGame = FileClubSizeLog(file, "colonne")
        val secondGame = FileClubSizeLog(file, "colonne")

        firstGame.record(listOf("7;1;a1", "7;1;a2"))
        secondGame.record(listOf("9;1;a1"))

        assertThat(file.readLines()).containsExactly("colonne", "7;1;a1", "7;1;a2", "9;1;a1")
    }

    @Test
    fun withoutRowsNoFileIsCreated() {
        val file = File(root, "registro.csv")

        FileClubSizeLog(file, "colonne").record(emptyList())

        assertThat(file).doesNotExist()
    }
}
