package familytree.core

import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.channels.FileLock
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.TRUNCATE_EXISTING
import java.nio.file.StandardOpenOption.WRITE
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.fileSize
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readText

/** Keeps the tree in one folder: family.json plus the last [KEEP] backups. */
class Storage(val folder: Path) {
    private val file = folder.resolve("family.json")
    private val backups = folder.resolve("backups")
    private var lock: FileLock? = null
    private var backedUp = false

    /** False when another window of the app already has this tree open. */
    fun open(): Boolean {
        folder.createDirectories()
        val channel = FileChannel.open(folder.resolve(".lock"), CREATE, WRITE)
        lock = try {
            channel.tryLock()
        } catch (_: java.nio.channels.OverlappingFileLockException) {
            null
        }
        if (lock == null) channel.close()
        return lock != null
    }

    fun close() {
        lock?.channel()?.close()
        lock = null
    }

    fun load(): Loaded {
        if (!file.exists()) return Loaded(Family.EMPTY, emptyList())
        try {
            return readFrom(file)
        } catch (_: FamilyError) {
            // Never overwrite a file we could not read: put it aside first.
            val aside = folder.resolve("family-damaged-${stamp()}.json")
            Files.move(file, aside)
            for (backup in backupFiles().asReversed()) {
                val loaded = try {
                    readFrom(backup)
                } catch (_: FamilyError) {
                    continue
                }
                return Loaded(
                    loaded.family,
                    listOf("Your file was damaged, so the backup ${backup.name} was opened. The damaged file is kept as ${aside.name}."),
                )
            }
            return Loaded(Family.EMPTY, listOf("Your file was damaged and there is no backup. It is kept as ${aside.name}."))
        }
    }

    fun save(family: Family) {
        // One backup per session holds the tree as it was when you sat down.
        if (!backedUp) backup()
        writeTo(file, family)
    }

    /** Copy the current file. Called before anything that replaces the whole tree. */
    fun backup() {
        backedUp = true
        if (!file.exists()) return
        backups.createDirectories()
        val copy = backups.resolve("family-${stamp()}.json")
        Files.copy(file, copy, REPLACE_EXISTING)
        backupFiles().dropLast(KEEP).forEach(Files::deleteIfExists)
    }

    private fun backupFiles() =
        if (backups.exists()) backups.listDirectoryEntries("family-*.json").sortedBy { it.name } else emptyList()

    companion object {
        const val KEEP = 20
        val DEFAULT_FOLDER: Path = Path.of(System.getProperty("user.home"), "Family Tree")

        private fun stamp() = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS"))

        fun readFrom(path: Path): Loaded {
            if (path.fileSize() > FamilyFile.MAX_BYTES) throw FamilyError("This file is too large to be a family tree.")
            return FamilyFile.read(path.readText())
        }

        /** Write beside the target, then swap, so a power cut cannot leave half a file. */
        fun writeTo(path: Path, family: Family) {
            val temp = path.resolveSibling("${path.name}.tmp")
            try {
                FileChannel.open(temp, CREATE, WRITE, TRUNCATE_EXISTING).use { channel ->
                    val bytes = java.nio.ByteBuffer.wrap(FamilyFile.write(family).encodeToByteArray())
                    while (bytes.hasRemaining()) channel.write(bytes)
                    channel.force(true)
                }
                try {
                    Files.move(temp, path, ATOMIC_MOVE, REPLACE_EXISTING)
                } catch (_: AtomicMoveNotSupportedException) {
                    Files.move(temp, path, REPLACE_EXISTING)
                }
            } catch (e: IOException) {
                Files.deleteIfExists(temp)
                throw e
            }
        }
    }
}
