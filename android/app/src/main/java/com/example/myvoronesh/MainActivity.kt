package com.example.myvoronesh

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.example.myvoronesh.core.navigation.AppNavigation
import com.example.myvoronesh.core.ui.theme.MyVORONESHTheme
import com.example.myvoronesh.core.ui.theme.ThemeManager
import com.yandex.mapkit.MapKitFactory
import org.koin.compose.koinInject

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val themeManager: ThemeManager = koinInject()
            MyVORONESHTheme(
                darkTheme = themeManager.isDarkTheme,
                dynamicColor = false
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppNavigation()
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (MyVoroneshApplication.isMapKitInitialized) {
            try {
                MapKitFactory.getInstance()?.onStart()
            } catch (t: Throwable) {
                t.printStackTrace()
            }
        }
    }

    override fun onStop() {
        if (MyVoroneshApplication.isMapKitInitialized) {
            try {
                MapKitFactory.getInstance()?.onStop()
            } catch (t: Throwable) {
                t.printStackTrace()
            }
        }
        super.onStop()
    }
}
