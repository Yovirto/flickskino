package io.github.yovirto.kinokino

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.yovirto.kinokino.ui.navigation.KinoNavGraph
import io.github.yovirto.kinokino.ui.theme.KinoKinoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        val appContainer = (application as KinoKinoApplication).container
        setContent {
            KinoKinoTheme {
                KinoNavGraph(container = appContainer)
            }
        }
    }
}
