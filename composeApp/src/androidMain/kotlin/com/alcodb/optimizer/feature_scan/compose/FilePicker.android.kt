package com.alcodb.optimizer.feature_scan.compose

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.io.File
import java.io.FileOutputStream

@Composable
actual fun rememberBackupFilePickerLauncher(onResult: (File?) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) {
            onResult(null)
            return@rememberLauncherForActivityResult
        }
        val file = copyUriToTempFile(context, uri)
        onResult(file)
    }
    return remember(launcher) { { launcher.launch(arrayOf("*/*")) } }
}

private fun copyUriToTempFile(context: Context, uri: Uri): File? = runCatching {
    val name = uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
        ?: "backup_${System.currentTimeMillis()}.db"
    val temp = File(context.cacheDir, "restore_$name")
    context.contentResolver.openInputStream(uri)?.use { input ->
        FileOutputStream(temp).use { output -> input.copyTo(output) }
    } ?: return null
    if (temp.exists() && temp.length() > 0L) temp else null
}.getOrNull()