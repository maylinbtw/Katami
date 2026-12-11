package com.katami.app.data.audio

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class VoiceStorage(context: Context) {
    private val drafts = File(context.cacheDir, "voice-drafts")
    private val recordings = File(context.filesDir, "voices")

    fun createDraft(): File = createFileIn(drafts)

    fun createImportedRecording(): File = createFileIn(recordings)

    fun findDraft(uri: String): File? = findFile(uri, drafts)

    fun findRecording(uri: String): File? = findFile(uri, recordings)

    suspend fun archive(draft: File): String = withContext(Dispatchers.IO) {
        val destination = createFileIn(recordings)
        try {
            draft.inputStream().use { input ->
                destination.outputStream().use { output -> input.copyTo(output) }
            }
        } catch (error: Exception) {
            destination.delete()
            throw error
        }
        Uri.fromFile(destination).toString()
    }

    private fun createFileIn(directory: File): File {
        if (!directory.isDirectory && !directory.mkdirs() && !directory.isDirectory) {
            throw IOException("Could not create voice directory")
        }
        return File.createTempFile("voice-", ".m4a", directory)
    }

    private fun findFile(uri: String, directory: File): File? {
        val parsed = uri.toUri()
        if (parsed.scheme != "file") return null
        val path = parsed.path ?: return null
        return File(path).takeIf { it.parentFile == directory && it.isFile && it.length() > 0 }
    }
}
