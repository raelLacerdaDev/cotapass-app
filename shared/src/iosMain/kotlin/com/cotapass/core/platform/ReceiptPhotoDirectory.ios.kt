package com.cotapass.core.platform

import kotlinx.cinterop.ExperimentalForeignApi
import okio.Path
import okio.Path.Companion.toPath
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

internal actual class ReceiptPhotoDirectory {
    @OptIn(ExperimentalForeignApi::class)
    actual fun path(): Path {
        val support = NSFileManager.defaultManager.URLForDirectory(
            directory = NSApplicationSupportDirectory,
            inDomain = NSUserDomainMask,
            appropriateForURL = null,
            create = true,
            error = null,
        )
        val location = checkNotNull(support?.path) { "Não foi possível acessar Application Support." }
        return location.toPath() / "receipt-photos"
    }
}
