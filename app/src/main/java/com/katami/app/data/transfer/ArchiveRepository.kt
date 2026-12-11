package com.katami.app.data.transfer

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import androidx.room.withTransaction
import com.katami.app.data.audio.VoiceStorage
import com.katami.app.data.local.AppDatabase
import com.katami.app.data.local.entity.Person
import com.katami.app.data.photo.PhotoStorage
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import org.json.JSONObject

class ArchiveRepository internal constructor(
    private val context: Context,
    private val database: AppDatabase,
    private val photos: PhotoStorage,
    private val voices: VoiceStorage
) {
    private val resolver = context.contentResolver
    private val family = database.family()
    private val nodes = database.nodes()
    private val logs = database.logs()
    private val marks = database.marks()

    suspend fun exportArchive(destination: Uri, nodeId: Long? = null) = withContext(Dispatchers.IO) {
        val backup = nodeId == null
        val data = snapshot().let { if (nodeId == null) it else it.item(nodeId) }
        val media = linkedMapOf<String, File>()
        fun entry(file: File?): String {
            val name = "media/${media.size + 1}"
            media[name] = file ?: throw IOException("Missing media file")
            return name
        }
        val manifest = encodeArchive(data.mapMedia({ entry(photos.findPhoto(it)) }, { entry(voices.findRecording(it)) }), backup)
        val temp = File.createTempFile("katami-export-", ".zip", context.cacheDir)
        try {
            ZipOutputStream(temp.outputStream().buffered()).use { zip ->
                zip.putNextEntry(ZipEntry("manifest.json"))
                zip.write(manifest.toString().toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                for ((name, file) in media) {
                    zip.putNextEntry(ZipEntry(name))
                    file.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
            writeDocument(destination, temp)
        } finally {
            temp.delete()
        }
    }

    suspend fun importArchive(source: Uri, backup: Boolean): Long? = withContext(NonCancellable + Dispatchers.IO) {
        val temp = File.createTempFile("katami-import-", ".zip", context.cacheDir)
        val staged = mutableListOf<File>()
        var committed = false
        try {
            val stream = resolver.openInputStream(source) ?: throw IOException("Could not open archive")
            stream.use { input -> temp.outputStream().use { input.copyTo(it) } }
            ZipFile(temp).use { zip ->
                val manifest = zip.getEntry("manifest.json") ?: throw IOException("Missing manifest")
                require(manifest.size in 1L..16_777_216L)
                val metadata = ByteArrayOutputStream()
                zip.getInputStream(manifest).use { it.copyEntry(metadata, manifest) }
                val json = metadata.toString(Charsets.UTF_8.name())
                val data = decodeArchive(JSONObject(json), backup)
                fun materialize(name: String, create: () -> File, verify: (File) -> Unit): String {
                    require(name.matches(Regex("media/[1-9][0-9]*")))
                    val entry = zip.getEntry(name) ?: throw IOException("Missing archive entry")
                    require(!entry.isDirectory && entry.size > 0)
                    val target = create()
                    staged.add(target)
                    zip.getInputStream(entry).use { input ->
                        target.outputStream().buffered().use { input.copyEntry(it, entry) }
                    }
                    verify(target)
                    return Uri.fromFile(target).toString()
                }
                val ready = data.mapMedia(
                    { materialize(it, photos::createImportedPhoto, photos::verifyPhoto) },
                    { materialize(it, voices::createImportedRecording, ::verifyVoice) }
                )
                var previous: ArchiveData? = null
                val imported = database.withTransaction {
                    if (backup) {
                        previous = readData()
                        nodes.clear()
                        family.clearPeople()
                    }
                    val people = importPeople(ready.people, backup)
                    val items = ready.nodes.associate { node ->
                        node.id to nodes.insert(node.copy(id = if (backup) node.id else 0))
                    }
                    for (link in ready.links) {
                        if (backup) family.insertLink(link)
                    }
                    for (owner in ready.ownerships) {
                        family.insertOwnership(owner.copy(
                            id = if (backup) owner.id else 0, nodeId = items.getValue(owner.nodeId),
                            personId = people.getValue(owner.personId)
                        ))
                    }
                    for (log in ready.logs) {
                        logs.insert(log.copy(id = if (backup) log.id else 0, nodeId = items.getValue(log.nodeId),
                            personId = log.personId?.let(people::getValue)))
                    }
                    for (mark in ready.marks) {
                        marks.insert(mark.copy(id = if (backup) mark.id else 0, nodeId = items.getValue(mark.nodeId)))
                    }
                    items.values.singleOrNull()
                }
                committed = true
                previous?.let { old ->
                    old.nodes.mapNotNull { it.photoUri }.forEach { photos.findPhoto(it)?.delete() }
                    (old.logs.mapNotNull { it.voiceUri } + old.marks.map { it.voiceUri })
                        .forEach { voices.findRecording(it)?.delete() }
                }
                if (backup) null else imported
            }
        } finally {
            temp.delete()
            if (!committed) staged.forEach(File::delete)
        }
    }

    suspend fun exportPdf(destination: Uri) = withContext(Dispatchers.IO) {
        val temp = File.createTempFile("katami-catalog-", ".pdf", context.cacheDir)
        try {
            val data = snapshot()
            temp.outputStream().use { writeArchivePdf(context, it, data, photos::findPhoto) }
            writeDocument(destination, temp)
        } finally {
            temp.delete()
        }
    }

    private suspend fun importPeople(incoming: List<Person>, backup: Boolean): Map<Long, Long> {
        return incoming.associate { person ->
            val stored = if (backup) person else person.copy(id = 0, isMe = false)
            person.id to family.insertPerson(stored)
        }
    }

    private suspend fun snapshot(): ArchiveData = database.withTransaction { readData() }

    private suspend fun readData() = ArchiveData(
        family.people(), family.links(), nodes.all(), family.ownerships(), logs.all(), marks.all()
    )

    private fun writeDocument(destination: Uri, temp: File) {
        val stream = resolver.openOutputStream(destination, "wt") ?: throw IOException("Could not open destination")
        stream.use { output -> temp.inputStream().use { it.copyTo(output) } }
    }
}

private fun InputStream.copyEntry(output: OutputStream, entry: ZipEntry) {
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    val checksum = CRC32()
    var remaining = entry.size
    while (remaining > 0) {
        val count = read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
        if (count < 0) throw IOException("Incomplete archive entry")
        output.write(buffer, 0, count)
        checksum.update(buffer, 0, count)
        remaining -= count
    }
    if (read() != -1 || checksum.value != entry.crc) throw IOException("Corrupt archive entry")
}

private fun verifyVoice(file: File) {
    val audio = MediaExtractor()
    try {
        audio.setDataSource(file.path)
        val hasAudio = (0 until audio.trackCount).any { index ->
            audio.getTrackFormat(index).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
        }
        if (!hasAudio) throw IOException("Invalid recording")
    } finally {
        audio.release()
    }
}
