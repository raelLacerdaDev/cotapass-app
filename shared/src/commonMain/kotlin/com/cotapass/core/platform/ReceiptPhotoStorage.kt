package com.cotapass.core.platform

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path
import kotlin.uuid.Uuid

const val MAX_RECEIPT_PHOTO_BYTES = 12 * 1024 * 1024

internal expect class ReceiptPhotoDirectory {
    fun path(): Path
}

private val managedFile = Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(image|pending)")

internal class ReceiptPhotoStorage(private val directory: () -> Path) {
    private val fileSystem = FileSystem.SYSTEM

    suspend fun write(bytes: ByteArray): String = withContext(Dispatchers.IO) {
        require(bytes.isNotEmpty() && bytes.size <= MAX_RECEIPT_PHOTO_BYTES) {
            "Selecione uma imagem de até 12 MB."
        }
        val folder = directory()
        fileSystem.createDirectories(folder)
        val id = Uuid.random().toString()
        val key = "$id.image"
        val pending = folder / "$id.pending"
        fileSystem.write(pending) { write(bytes) }
        fileSystem.atomicMove(pending, folder / key)
        key
    }

    suspend fun read(key: String): ByteArray? = withContext(Dispatchers.IO) {
        if (!key.endsWith(".image") || !managedFile.matches(key)) return@withContext null
        val path = directory() / key
        if (!fileSystem.exists(path)) return@withContext null
        fileSystem.read(path) { readByteArray() }
    }

    suspend fun removeOrphans(referenced: Set<String>) = withContext(Dispatchers.IO) {
        val folder = directory()
        if (!fileSystem.exists(folder)) return@withContext
        for (path in fileSystem.list(folder)) {
            if (managedFile.matches(path.name) && path.name !in referenced) {
                try {
                    fileSystem.delete(path, mustExist = false)
                } catch (_: okio.IOException) {
                    // O próximo acesso pode tentar a remoção novamente.
                }
            }
        }
    }
}
