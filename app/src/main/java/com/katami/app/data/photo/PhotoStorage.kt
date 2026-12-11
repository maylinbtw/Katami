package com.katami.app.data.photo

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class PhotoStorage(private val context: Context) {
    private val photos = File(context.filesDir, "photos")
    private val drafts = File(context.filesDir, "photo-drafts")
    private val captures = File(context.cacheDir, "camera")

    fun newCapture(): String {
        if (!captures.isDirectory && !captures.mkdirs()) throw IOException("Camera directory")
        return File.createTempFile("capture-", ".jpg", captures).name
    }

    fun captureUri(name: String): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.photos", File(captures, name))

    fun discardCapture(name: String) {
        File(captures, name).delete()
    }

    fun newDraftUri(): Uri = Uri.fromFile(File(drafts, "${UUID.randomUUID()}.image"))

    suspend fun copyToDraft(source: Uri, destination: Uri) = withContext(Dispatchers.IO) {
        val file = File(checkNotNull(destination.path))
        if (!drafts.isDirectory && !drafts.mkdirs()) throw IOException("Draft directory")
        val input = context.contentResolver.openInputStream(source) ?: throw IOException("Photo stream")
        input.use { stream ->
            file.outputStream().use { output -> stream.copyTo(output) }
        }

        verifyPhoto(file)
    }

    suspend fun archiveDraft(uri: String): String = withContext(Dispatchers.IO) {
        val source = File(checkNotNull(Uri.parse(uri).path))
        val destination = File(photos, "${UUID.randomUUID()}.image")
        if (!photos.isDirectory && !photos.mkdirs()) throw IOException("Photo directory")
        try {
            source.copyTo(destination)
        } catch (error: IOException) {
            destination.delete()
            throw error
        }
        Uri.fromFile(destination).toString()
    }

    fun discardDraft(uri: String) = discard(uri, drafts)
    fun discardPhoto(uri: String) = discard(uri, photos)

    fun findPhoto(uri: String): File? {
        val parsed = Uri.parse(uri)
        if (parsed.scheme != "file") return null
        val path = parsed.path ?: return null
        return File(path).takeIf { it.parentFile == photos && it.isFile && it.length() > 0 }
    }

    fun createImportedPhoto(): File {
        if (!photos.isDirectory && !photos.mkdirs() && !photos.isDirectory) throw IOException("Photo directory")
        return File.createTempFile("import-", ".image", photos)
    }

    fun verifyPhoto(file: File) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("Invalid image")
    }

    private fun discard(uri: String, directory: File) {
        val path = Uri.parse(uri).path ?: return
        val file = File(path)
        if (file.parentFile == directory) file.delete()
    }
}
