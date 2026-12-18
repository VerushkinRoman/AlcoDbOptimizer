package com.alcodb.optimizer.app

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.core.splashscreen.SplashScreen
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.alcodb.optimizer.common.compose.AlcoDbOptimizerApp

class AppActivity : ComponentActivity() {
    @Volatile
    private var firstFrameDrawn = false

    private val systemBarStyleListener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
        applyLightSystemBarIcons()
    }

    companion object {
        private const val SPLASH_TIMEOUT_MS = 5_000L
        private const val SPLASH_EXIT_SCALE = 1.2f
        private const val SPLASH_EXIT_DURATION_MS = 300L
    }

    private fun animateSplashExit(splashScreen: SplashScreen) {
        splashScreen.setOnExitAnimationListener { provider ->
            val icon = provider.view
            ObjectAnimator.ofPropertyValuesHolder(
                icon,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, SPLASH_EXIT_SCALE),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, SPLASH_EXIT_SCALE),
                PropertyValuesHolder.ofFloat(View.ALPHA, 1f, 0f),
            ).apply {
                duration = SPLASH_EXIT_DURATION_MS
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        provider.remove()
                    }
                })
                start()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        splashScreen.setKeepOnScreenCondition { !firstFrameDrawn }
        animateSplashExit(splashScreen)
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

        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            firstFrameDrawn = true
        }, SPLASH_TIMEOUT_MS)

        setContent {
            LaunchedEffect(Unit) {
                withFrameNanos { firstFrameDrawn = true }
            }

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
