package org.tasktelemetry.matchsimulator.android.league

import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

class ReplacingFileWriter(private val target: File) {

    private val directory: File = requireNotNull(target.parentFile) { "the target file needs a parent directory" }
    private val temporaryFile = File(directory, target.name + TEMPORARY_SUFFIX)

    fun replaceWith(write: (OutputStream) -> Unit) {
        val directoryPath = directory.toPath()
        Files.createDirectories(directoryPath)
        try {
            writeTemporaryFile(write)
            replaceTargetWithTemporaryFile()
        } catch (failure: Exception) {
            temporaryFile.delete()
            throw failure
        }
    }

    private fun writeTemporaryFile(write: (OutputStream) -> Unit) {
        FileOutputStream(temporaryFile).use { output ->
            write(output)
            output.fd.sync()
        }
    }

    private fun replaceTargetWithTemporaryFile() {
        val temporaryPath = temporaryFile.toPath()
        val targetPath = target.toPath()
        Files.move(
            temporaryPath,
            targetPath,
            StandardCopyOption.ATOMIC_MOVE,
            StandardCopyOption.REPLACE_EXISTING,
        )
    }

    private companion object {
        const val TEMPORARY_SUFFIX = ".tmp"
    }
}
