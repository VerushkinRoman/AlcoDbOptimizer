package com.alcodb.optimizer.feature_scan.compose

import alcodboptimizer.composeapp.generated.resources.Res
import alcodboptimizer.composeapp.generated.resources.restore_file_picker_title
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import org.jetbrains.compose.resources.stringResource
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import javax.imageio.ImageIO

@Composable
actual fun rememberBackupFilePickerLauncher(onResult: (File?) -> Unit): () -> Unit {
    val title = stringResource(Res.string.restore_file_picker_title)
    return remember(title) {
        {
            val owner = Frame().apply {
                iconImage = runCatching {
                    ImageIO.read(javaClass.getResourceAsStream("/app_Icon_win.png"))
                }.getOrNull()
            }
            val dialog = FileDialog(owner, title, FileDialog.LOAD)
            try {
                dialog.isVisible = true
                val file = dialog.file
                val dir = dialog.directory
                if (file != null && dir != null) {
                    onResult(File(dir, file))
                } else {
                    onResult(null)
                }
            } finally {
                dialog.dispose()
                owner.dispose()
            }
        }
    }
}
