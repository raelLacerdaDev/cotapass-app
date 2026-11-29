package com.cotapass.core.platform

import com.cotapass.core.database.ReceiptDao
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal class ReceiptPhotos(
    private val dao: ReceiptDao,
    private val storage: ReceiptPhotoStorage,
) {
    private val mutex = Mutex()

    suspend fun <T> mutate(operation: suspend () -> T): T = mutex.withLock {
        withContext(NonCancellable) {
            try {
                operation()
            } finally {
                reconcile()
            }
        }
    }

    suspend fun collectOrphans() = mutex.withLock { reconcile() }

    private suspend fun reconcile() {
        try {
            storage.removeOrphans(dao.photoPaths().toSet())
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            // A limpeza é repetida na próxima leitura ou escrita.
        }
    }
}
