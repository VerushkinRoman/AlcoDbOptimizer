package com.alcodb.optimizer.app

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.core.view.WindowInsetsControllerCompat
import com.alcodb.optimizer.common.compose.AlcoDbOptimizerApp

class AppActivity : ComponentActivity() {
    private val systemBarStyleListener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
        applyLightSystemBarIcons()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Красная шапка/панель под системными полосами: всегда светлые (белые) значки,
        // как в CalendarKMP.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        // Рисуем под вырезом камеры на боковых кромках: подложка заливает и его.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        applyLightSystemBarIcons()
        window.decorView.addOnLayoutChangeListener(systemBarStyleListener)

        setContent {
            AlcoDbOptimizerApp(
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    override fun onDestroy() {
        window.decorView.removeOnLayoutChangeListener(systemBarStyleListener)
        super.onDestroy()
    }

    private fun applyLightSystemBarIcons() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
    }
}
