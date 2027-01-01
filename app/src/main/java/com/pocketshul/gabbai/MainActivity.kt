package com.pocketshul.gabbai

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.pocketshul.gabbai.ui.AppModel
import com.pocketshul.gabbai.ui.ShulRoot

class MainActivity : ComponentActivity() {
    private val model: AppModel by viewModels { AppModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Stays until the stored data is there, so the app never opens on a half-empty screen.
        installSplashScreen().setKeepOnScreenCondition { model.board.value == null }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT))
        setContent { ShulRoot(model) }
    }

    override fun onStart() {
        super.onStart()
        model.onVisible()
    }
}
