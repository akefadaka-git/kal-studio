package com.qalstudio.app.data.backup

import android.content.Context
import com.qalstudio.app.data.local.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.io.OutputStream
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.IOException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.CipherOutputStream
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Portable logical backup: a transaction-consistent Room snapshot plus private audio. */
class KalBackupArchive(private val context: Context, private val database: QalDatabase) {
    data class Result(val records: Int, val recordings: Int, val bytes: Long)

    suspend fun export(output: OutputStream, passphrase: CharArray): Result = withContext(Dispatchers.IO) {
        check(!recordingActive()) { "Stop the active recording before creating a backup." }
        val snapshot = database.backupDao().createSnapshot()
        val files = snapshot.audioRecordings.map { row ->
            val file = File(row.filePath).canonicalFile
            val root = File(context.filesDir, "recordings").canonicalFile
            require(file.toPath().startsWith(root.toPath()) && file.isFile && file.length() > 0L) {
                "Recording '${row.title}' is missing or outside private storage."
            }
            row.id to file
        }
        require(passphrase.size >= MIN_PASSPHRASE_LENGTH) { "Backup password must contain at least 12 characters." }
        val payload = encode(snapshot).toByteArray(Charsets.UTF_8)
        val manifest = JSONObject()
            .put("formatVersion", FORMAT_VERSION).put("schemaVersion", SCHEMA_VERSION)
            .put("createdAt", System.currentTimeMillis()).put("databaseSha256", digest(payload))
            .put("recordings", JSONArray().apply {
                files.forEach { (id, file) ->
                    put(JSONObject().put("id", id).put("entry", "recordings/$id.m4a")
                        .put("sha256", digest(file)).put("bytes", file.length()))
                }
            })
        var bytes = payload.size.toLong()
        ZipOutputStream(encryptedOutput(output, passphrase).buffered()).use { zip ->
            zip.putNextEntry(ZipEntry(DATABASE_ENTRY)); zip.write(payload); zip.closeEntry()
            files.forEach { (id, file) ->
                zip.putNextEntry(ZipEntry("recordings/$id.m4a"))
                file.inputStream().buffered().use { bytes += it.copyTo(zip) }
                zip.closeEntry()
            }
            zip.putNextEntry(ZipEntry(MANIFEST_ENTRY))
            val meta = manifest.toString().toByteArray(Charsets.UTF_8)
            zip.write(meta); bytes += meta.size; zip.closeEntry()
        }
        Result(count(snapshot), files.size, bytes)
    }

    suspend fun restore(input: InputStream, passphrase: CharArray): Result = withContext(Dispatchers.IO) {
        check(!recordingActive()) { "Stop the active recording before restoring a backup." }
        require(passphrase.size >= MIN_PASSPHRASE_LENGTH) { "Backup password must contain at least 12 characters." }
        val staging = File(context.cacheDir, "kal-restore-${UUID.randomUUID()}").apply { mkdirs() }
        val installed = mutableListOf<File>()
        try {
            val decryptedArchive = File(staging, "decrypted-backup.zip")
            decryptToFile(input, passphrase, decryptedArchive)
            extract(FileInputStream(decryptedArchive), staging)
            decryptedArchive.delete()
            val manifestFile = File(staging, MANIFEST_ENTRY)
            require(manifestFile.isFile) { "Backup manifest is missing." }
            val manifest = JSONObject(manifestFile.readText(Charsets.UTF_8))
            require(manifest.getInt("formatVersion") == FORMAT_VERSION) { "Unsupported backup format." }
            require(manifest.getInt("schemaVersion") == SCHEMA_VERSION) { "Unsupported database schema version." }
            val dbFile = File(staging, DATABASE_ENTRY)
            require(dbFile.isFile) { "Backup database payload is missing." }
            val bytes = dbFile.readBytes()
            require(digest(bytes) == manifest.getString("databaseSha256")) { "Database checksum mismatch." }
            val snapshot = decode(JSONObject(bytes.toString(Charsets.UTF_8)))
            val index = manifest.getJSONArray("recordings")
            require(index.length() == snapshot.audioRecordings.size) { "Recording index does not match database." }
            val targetDir = File(context.filesDir, "recordings").apply { mkdirs() }
            val previousAudioPaths = database.backupDao().createSnapshot().audioRecordings.map { File(it.filePath).canonicalFile }
            val paths = mutableMapOf<String, String>()
            for (i in 0 until index.length()) {
                val item = index.getJSONObject(i)
                val id = item.getString("id")
                require(ID.matches(id) && item.getString("entry") == "recordings/$id.m4a") {
                    "Invalid recording identifier or archive path."
                }
                val source = File(staging, "recordings/$id.m4a")
                require(source.isFile && source.length() == item.getLong("bytes")) { "Recording missing or size mismatch." }
                require(digest(source) == item.getString("sha256")) { "Recording checksum mismatch." }
                val target = File(targetDir, "restored-$id-${UUID.randomUUID()}.m4a")
                source.copyTo(target, overwrite = false); installed += target
                paths[id] = target.absolutePath
            }
            require(snapshot.audioRecordings.all { paths.containsKey(it.id) }) {
                "A database recording has no matching audio payload."
            }
            val restored = snapshot.copy(audioRecordings = snapshot.audioRecordings.map {
                it.copy(filePath = paths.getValue(it.id))
            })
            database.backupDao().replaceAll(restored)
            previousAudioPaths.filter { old ->
                old.toPath().startsWith(targetDir.canonicalFile.toPath()) && installed.none { it.canonicalFile == old }
            }.forEach { old -> runCatching { old.delete() } }
            Result(count(restored), restored.audioRecordings.size, bytes.size.toLong())
        } catch (failure: Exception) {
            installed.forEach { runCatching { it.delete() } }
            throw failure
        } finally {
            staging.deleteRecursively()
        }
    }


    private fun encryptedOutput(output: OutputStream, passphrase: CharArray): OutputStream {
        val salt = ByteArray(SALT_BYTES).also(SecureRandom()::nextBytes)
        val nonce = ByteArray(NONCE_BYTES).also(SecureRandom()::nextBytes)
        output.write(MAGIC)
        output.write(salt)
        output.write(nonce)
        output.flush()
        return CipherOutputStream(output, cipher(Cipher.ENCRYPT_MODE, passphrase, salt, nonce))
    }

    /** Fully decrypts and authenticates GCM before any archive content is parsed or installed. */
    private fun decryptToFile(input: InputStream, passphrase: CharArray, destination: File) {
        BufferedInputStream(input).use { source ->
            val magic = ByteArray(MAGIC.size)
            readFully(source, magic)
            require(magic.contentEquals(MAGIC)) { "Not a Kal Studio encrypted backup." }
            val salt = ByteArray(SALT_BYTES).also { readFully(source, it) }
            val nonce = ByteArray(NONCE_BYTES).also { readFully(source, it) }
            val decryptor = cipher(Cipher.DECRYPT_MODE, passphrase, salt, nonce)
            BufferedOutputStream(destination.outputStream()).use { output ->
                val buffer = ByteArray(8192)
                var encryptedBytes = 0L
                var plainBytes = 0L
                while (true) {
                    val count = source.read(buffer)
                    if (count < 0) break
                    encryptedBytes += count
                    require(encryptedBytes <= MAX_TOTAL + MAX_ENTRY + GCM_TAG_BYTES) {
                        "Encrypted backup exceeds the maximum size."
                    }
                    val decoded = decryptor.update(buffer, 0, count)
                    if (decoded != null) {
                        plainBytes += decoded.size
                        require(plainBytes <= MAX_TOTAL + MAX_ENTRY) { "Decrypted backup exceeds the maximum size." }
                        output.write(decoded)
                    }
                }
                // Call doFinal directly: GCM authentication failures must never be swallowed as EOF.
                val finalBytes = decryptor.doFinal()
                plainBytes += finalBytes.size
                require(plainBytes <= MAX_TOTAL + MAX_ENTRY) { "Decrypted backup exceeds the maximum size." }
                output.write(finalBytes)
            }
        }
    }

    private fun readFully(input: InputStream, target: ByteArray) {
        var offset = 0
        while (offset < target.size) {
            val count = input.read(target, offset, target.size - offset)
            if (count < 0) throw IOException("Encrypted backup header is truncated.")
            offset += count
        }
    }

    private fun cipher(mode: Int, passphrase: CharArray, salt: ByteArray, nonce: ByteArray): Cipher {
        val spec = PBEKeySpec(passphrase, salt, KDF_ITERATIONS, 256)
        val key = try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
        return try {
            Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, nonce))
            }
        } finally {
            key.fill(0)
        }
    }

    private fun extract(input: InputStream, root: File) {
        var total = 0L
        val seenEntries = mutableSetOf<String>()
        ZipInputStream(input.buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                require(!entry.isDirectory && (entry.name == DATABASE_ENTRY || entry.name == MANIFEST_ENTRY ||
                    AUDIO_ENTRY.matches(entry.name))) { "Unexpected backup archive entry." }
                require(seenEntries.add(entry.name)) { "Backup contains duplicate archive entries." }
                val target = File(root, entry.name).canonicalFile
                require(target.toPath().startsWith(root.canonicalFile.toPath())) { "Unsafe archive path." }
                target.parentFile?.mkdirs()
                var entryBytes = 0L
                target.outputStream().buffered().use { out ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val n = zip.read(buffer); if (n < 0) break
                        entryBytes += n; total += n
                        require(entryBytes <= MAX_ENTRY && total <= MAX_TOTAL) { "Backup exceeds size limits." }
                        out.write(buffer, 0, n)
                    }
                }
                zip.closeEntry()
            }
        }
    }

    private fun recordingActive() = context.getSharedPreferences("qal_recording_state", Context.MODE_PRIVATE)
        .getBoolean("active", false)

    private fun encode(s: KalBackupSnapshot) = JSONObject()
        .put("sermonDrafts", JSONArray().apply { s.sermonDrafts.forEach { put(it.toJson()) } })
        .put("audioRecordings", JSONArray().apply { s.audioRecordings.forEach { put(it.toJson()) } })
        .put("translations", JSONArray().apply { s.translations.forEach { put(it.toJson()) } })
        .put("verses", JSONArray().apply { s.verses.forEach { put(it.toJson()) } })
        .put("bookmarks", JSONArray().apply { s.bookmarks.forEach { put(it.toJson()) } })
        .put("highlights", JSONArray().apply { s.highlights.forEach { put(it.toJson()) } })
        .put("studyNotes", JSONArray().apply { s.studyNotes.forEach { put(it.toJson()) } }).toString()

    private fun decode(o: JSONObject) = KalBackupSnapshot(
        o.items("sermonDrafts") { SermonDraftEntity(getString("id"), getString("title"), getString("passage"), getString("outline"), getLong("createdAt"), getLong("updatedAt")) },
        o.items("audioRecordings") { AudioRecordingEntity(getString("id"), getString("title"), getString("filePath"), getLong("durationMs"), getLong("createdAt"), getString("recoveryState")) },
        o.items("translations") { BibleTranslationEntity(
            getString("id"), getString("displayName"), getString("languageCode"), getString("publisher"),
            getString("licenseName"), getString("licenseUrl"), getBoolean("rightsVerified"), getLong("importedAt"),
            getString("sourceUrl"), getString("sourceArchive"), getString("sourceArchiveSha256"),
            getString("printedEdition"), getString("digitalRevision"), getString("corpusScope"),
            getString("copyrightNotice"), getString("rightsStatus")) },
        o.items("verses") { BibleVerseEntity(getLong("id"), getString("translationId"), getString("bookCode"), getString("bookName"), getInt("bookOrder"), getInt("chapter"), getInt("verseNumber"), getInt("verseEndNumber"), getString("text")) },
        o.items("bookmarks") { BibleBookmarkEntity(getString("id"), getString("translationId"), getString("bookCode"), getString("bookName"), getInt("bookOrder"), getInt("chapter"), getInt("verseNumber"), getInt("verseEndNumber"), getString("label"), getLong("createdAt")) },
        o.items("highlights") { BibleHighlightEntity(getString("id"), getString("translationId"), getString("bookCode"), getString("bookName"), getInt("bookOrder"), getInt("chapter"), getInt("verseNumber"), getInt("verseEndNumber"), getString("colorKey"), getLong("createdAt")) },
        o.items("studyNotes") { BibleStudyNoteEntity(getString("id"), getString("translationId"), getString("bookCode"), getString("bookName"), getInt("bookOrder"), getInt("chapter"), getInt("verseNumber"), getInt("verseEndNumber"), getString("title"), getString("content"), getLong("createdAt"), getLong("updatedAt")) }
    )

    private inline fun <T> JSONObject.items(key: String, crossinline decode: JSONObject.() -> T): List<T> {
        val a = getJSONArray(key)
        return (0 until a.length()).map { decode(a.getJSONObject(it)) }
    }

    private fun SermonDraftEntity.toJson() = JSONObject().put("id",id).put("title",title).put("passage",passage).put("outline",outline).put("createdAt",createdAt).put("updatedAt",updatedAt)
    private fun AudioRecordingEntity.toJson() = JSONObject().put("id",id).put("title",title).put("filePath",filePath).put("durationMs",durationMs).put("createdAt",createdAt).put("recoveryState",recoveryState)
    private fun BibleTranslationEntity.toJson() = JSONObject().put("id",id).put("displayName",displayName).put("languageCode",languageCode).put("publisher",publisher).put("licenseName",licenseName).put("licenseUrl",licenseUrl).put("rightsVerified",rightsVerified).put("importedAt",importedAt).put("sourceUrl",sourceUrl).put("sourceArchive",sourceArchive).put("sourceArchiveSha256",sourceArchiveSha256).put("printedEdition",printedEdition).put("digitalRevision",digitalRevision).put("corpusScope",corpusScope).put("copyrightNotice",copyrightNotice).put("rightsStatus",rightsStatus)
    private fun BibleVerseEntity.toJson() = JSONObject().put("id",id).put("translationId",translationId).put("bookCode",bookCode).put("bookName",bookName).put("bookOrder",bookOrder).put("chapter",chapter).put("verseNumber",verseNumber).put("verseEndNumber",verseEndNumber).put("text",text)
    private fun BibleBookmarkEntity.toJson() = JSONObject().put("id",id).put("translationId",translationId).put("bookCode",bookCode).put("bookName",bookName).put("bookOrder",bookOrder).put("chapter",chapter).put("verseNumber",verseNumber).put("verseEndNumber",verseEndNumber).put("label",label).put("createdAt",createdAt)
    private fun BibleHighlightEntity.toJson() = JSONObject().put("id",id).put("translationId",translationId).put("bookCode",bookCode).put("bookName",bookName).put("bookOrder",bookOrder).put("chapter",chapter).put("verseNumber",verseNumber).put("verseEndNumber",verseEndNumber).put("colorKey",colorKey).put("createdAt",createdAt)
    private fun BibleStudyNoteEntity.toJson() = JSONObject().put("id",id).put("translationId",translationId).put("bookCode",bookCode).put("bookName",bookName).put("bookOrder",bookOrder).put("chapter",chapter).put("verseNumber",verseNumber).put("verseEndNumber",verseEndNumber).put("title",title).put("content",content).put("createdAt",createdAt).put("updatedAt",updatedAt)

    private fun count(s: KalBackupSnapshot) = s.sermonDrafts.size+s.audioRecordings.size+s.translations.size+s.verses.size+s.bookmarks.size+s.highlights.size+s.studyNotes.size
    private fun digest(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).hex()
    private fun digest(file: File): String {
        val d=MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input -> val b=ByteArray(8192); while(true) { val n=input.read(b); if(n<0) break; d.update(b,0,n) } }
        return d.digest().hex()
    }
    private fun ByteArray.hex() = joinToString("") { "%02x".format(it) }

    companion object {
        const val FORMAT_VERSION=1
        const val MIN_PASSPHRASE_LENGTH=12
        private const val KDF_ITERATIONS=310_000
        private const val SALT_BYTES=16
        private const val NONCE_BYTES=12
        private const val GCM_TAG_BITS=128
        private const val GCM_TAG_BYTES=16L
        private val MAGIC="KALBKP01".toByteArray(Charsets.US_ASCII)
        const val SCHEMA_VERSION=4
        const val DATABASE_ENTRY="database.json"
        const val MANIFEST_ENTRY="manifest.json"
        private const val MAX_ENTRY=512L*1024L*1024L
        private const val MAX_TOTAL=1024L*1024L*1024L
        private val ID=Regex("[A-Za-z0-9_-]{1,80}")
        private val AUDIO_ENTRY=Regex("recordings/[A-Za-z0-9_-]{1,80}\\.m4a")
    }
}
