package com.rollcall.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.rollcall.app.ui.RollCallApp
import com.rollcall.app.ui.theme.RollCallTheme
import com.rollcall.app.ui.util.SanctuaryHaptics
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        SanctuaryHaptics.init(applicationContext)
        setContent {
            RollCallTheme {
                RollCallApp()
            }
        }
    }
}
