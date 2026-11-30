package com.raellacerda.developer.cotapass.receipts

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.cotapass.feature.receipts.ui.DeclarationPreview
import com.cotapass.feature.settings.ui.CustomsGuide
import com.raellacerda.developer.cotapass.trips.TripNotice
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DeclarationFileProvider : FileProvider()

@Composable
internal fun DeclarationDialog(preview: DeclarationPreview?, onClose: () -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    var working by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!working) onClose() },
        title = { Text("Resumo Declaração e-DBV") },
        text = {
            Column(
                Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(preview?.text ?: "Resumo indisponível.")
                TextButton(onClick = {
                    try {
                        uriHandler.openUri(CustomsGuide.declarationServiceUrl)
                    } catch (_: IllegalArgumentException) {
                        error = "Não foi possível abrir o serviço da Receita Federal."
                    }
                }, enabled = !working) { Text("Serviço oficial da Receita Federal") }
                error?.let { TripNotice(it, isError = true) }
            }
        },
        confirmButton = {
            Button(enabled = preview != null && !working, onClick = {
                val text = requireNotNull(preview).text
                working = true
                error = null
                scope.launch {
                    try {
                        val intent = withContext(Dispatchers.IO) { declarationShareIntent(context, text) }
                        context.startActivity(Intent.createChooser(intent, "Compartilhar extrato"))
                    } catch (failure: CancellationException) {
                        throw failure
                    } catch (_: Exception) {
                        error = "Não foi possível compartilhar o extrato. Tente novamente."
                    } finally {
                        working = false
                    }
                }
            }) { Text("Compartilhar .txt") }
        },
        dismissButton = { TextButton(onClick = onClose, enabled = !working) { Text("Fechar") } },
    )
}

private fun declarationShareIntent(context: Context, text: String): Intent {
    val directory = File(context.cacheDir, "declarations")
    check(directory.isDirectory || directory.mkdirs() || directory.isDirectory)
    val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1_000L
    directory.listFiles()?.filter { it.extension == "txt" && it.lastModified() < cutoff }?.forEach { it.delete() }
    val file = File.createTempFile("CotaPass-eDBV-", ".txt", directory)
    try {
        file.writeText(text, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.declarations", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri("Extrato CotaPass", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    } catch (failure: Exception) {
        file.delete()
        throw failure
    }
}
