package com.manihq.tripmate.android.platform

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.manihq.tripmate.domain.export.CsvExport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Writes the shared CSV to the app's cache (no storage permission needed) and opens the system share sheet
 * through a FileProvider URI, so any app the user picks (Drive, Gmail, Sheets...) can read it.
 */
object CsvShare {
    suspend fun share(context: Context, export: CsvExport) {
        val file = withContext(Dispatchers.IO) {
            File(context.cacheDir, "exports").apply { mkdirs() }.resolve(export.fileName).apply { writeText(export.content) }
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType(export.mimeType)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, export.fileName)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, "Export expenses").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
