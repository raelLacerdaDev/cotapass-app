package com.cotapass.core.platform

import android.content.Context
import okio.Path
import okio.Path.Companion.toPath

internal actual class ReceiptPhotoDirectory(context: Context) {
    private val appContext = context.applicationContext

    actual fun path(): Path = appContext.filesDir.resolve("receipt-photos").absolutePath.toPath()
}
