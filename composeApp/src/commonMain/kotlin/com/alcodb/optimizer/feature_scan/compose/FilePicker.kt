package com.alcodb.optimizer.feature_scan.compose

import androidx.compose.runtime.Composable
import java.io.File

@Composable
expect fun rememberBackupFilePickerLauncher(onResult: (File?) -> Unit): () -> Unit