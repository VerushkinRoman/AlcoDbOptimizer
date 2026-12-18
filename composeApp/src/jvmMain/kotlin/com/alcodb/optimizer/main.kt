package com.alcodb.optimizer

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.rememberWindowState
import com.alcodb.optimizer.common.compose.AlcoDbOptimizerApp
import com.alcodb.optimizer.common.core.platform.PlatformConfiguration
import com.alcodb.optimizer.common.core.platform.PlatformSDK
import com.alcodb.optimizer.common.data.database.createDatabaseDriver
import com.alcodb.optimizer.common.utils.AppLog
import com.alcodb.optimizer.common.utils.getDataDir
import java.awt.Dimension
import java.awt.EventQueue
import java.awt.MenuItem
import java.awt.PopupMenu
import java.awt.SystemTray
import java.awt.Toolkit
import java.awt.TrayIcon
import java.awt.image.BufferedImage
import java.io.File
import java.util.Locale
import java.awt.RenderingHints
import javax.imageio.ImageIO

fun main() = application {
    val databaseFile = File(getDataDir(), "optimizer.db").absoluteFile
    val backupDir = File(getDataDir(), "backups").apply { mkdirs() }
    PlatformSDK.init(
        PlatformConfiguration(
            isDebug = true,
            firebaseConfigPath = resolveFirebaseConfig(),
            databasePath = databaseFile.absolutePath,
            databaseBackupDir = backupDir.absolutePath,
            isDesktop = true,
        ),
        createDatabaseDriver(),
    )

    val windowState = rememberWindowState(width = 1100.dp, height = 602.dp)
    var visible by remember { mutableStateOf(true) }

    val appName = if (Locale.getDefault().language == "ru") "Алко Календарь - Обслуживание" else "Alco Calendar - Service"
    Window(
        title = appName,
        state = windowState,
        visible = visible,
        onCloseRequest = { visible = false },
    ) {
        LaunchedEffect(Unit) {
            window.minimumSize = Dimension(640, 480)
        }
        LaunchedEffect(Unit) {
            val img = try {
                ImageIO.read(javaClass.getResourceAsStream("/app_Icon_win.png"))
            } catch (_: Exception) {
                null
            }
            window.iconImages = img?.let { listOf(it) } ?: emptyList()
        }
        AlcoDbOptimizerApp(
            modifier = Modifier.fillMaxSize(),
        )
    }

    if (SystemTray.isSupported()) {
        val tray = SystemTray.getSystemTray()
        val image = try {
            val src = javaClass.getResourceAsStream("/app_Icon_win.png")?.let { ImageIO.read(it) }
            src?.let { original ->
                val scaled = BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB)
                val g = scaled.createGraphics()
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
                g.drawImage(original, 0, 0, 16, 16, null)
                g.dispose()
                scaled
            }
        } catch (e: Exception) {
            AppLog.log(e.stackTraceToString())
            null
        }
        val trayIcon = remember {
            TrayIcon(image ?: Toolkit.getDefaultToolkit().createImage(ByteArray(0)), appName).apply {
                isImageAutoSize = true
            }
        }
        DisposableEffect(Unit) {
            val popup = PopupMenu()
            val openItem = MenuItem("Открыть")
            openItem.addActionListener { visible = true }
            val exitItem = MenuItem("Выход")
            exitItem.addActionListener {
                try { tray.remove(trayIcon) } catch (_: Exception) { }
                exitApplication()
            }
            popup.add(openItem)
            popup.addSeparator()
            popup.add(exitItem)
            trayIcon.popupMenu = popup
            trayIcon.addActionListener { visible = true }
            EventQueue.invokeLater {
                try { tray.add(trayIcon) } catch (e: Exception) { AppLog.log(e.stackTraceToString()) }
            }
            onDispose {
                EventQueue.invokeLater {
                    try { tray.remove(trayIcon) } catch (_: Exception) { }
                }
            }
        }
    }
}

private fun resolveFirebaseConfig(): String {
    // Try environment variable
    System.getenv("FIREBASE_CONFIG_PATH")?.let { return it }

    // Try system property
    System.getProperty("firebase.config.path")?.let { return it }

    // Try config directory
    val configPaths = listOf(
        "config/firebase-service-account.json",
        "../config/firebase-service-account.json",
    )

    for (path in configPaths) {
        val file = File(path)
        if (file.exists()) {
            return file.absolutePath
        }
    }

    throw IllegalStateException(
        "Firebase service account key not found. " +
                "Set FIREBASE_CONFIG_PATH environment variable or place " +
                "firebase-service-account.json in config/ directory."
    )
}
