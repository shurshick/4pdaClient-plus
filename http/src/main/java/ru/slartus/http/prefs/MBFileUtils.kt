package ru.slartus.http.prefs

import android.util.AtomicFile
import java.io.File
import java.io.IOException

object MBFileUtils {
    fun fileExists(filePath: String): Boolean =
        File(filePath).exists() || File("$filePath.bak").exists()

    @Throws(IOException::class)
    fun createFile(filePath: String, content: String) = writeToFile(content, filePath)

    @Throws(IOException::class)
    fun readFile(filePath: String): String =
        AtomicFile(File(filePath)).readFully().toString(Charsets.UTF_8)

    @Throws(IOException::class)
    fun writeToFile(content: String, filePath: String) {
        val file = AtomicFile(File(filePath))
        val stream = file.startWrite()
        try {
            stream.write(content.toByteArray(Charsets.UTF_8))
            file.finishWrite(stream)
        } catch (ex: Throwable) {
            file.failWrite(stream)
            throw ex
        }
    }
}
