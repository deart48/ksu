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
import com.example.myvoronesh.core.platform.AndroidMapKitController
import com.example.myvoronesh.core.ui.theme.MyVoroneshDesignTheme
import com.example.myvoronesh.core.ui.theme.ThemeManager
import org.koin.compose.koinInject

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val themeManager: ThemeManager = koinInject()
            MyVoroneshDesignTheme(darkTheme = themeManager.isDarkTheme) {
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
        AndroidMapKitController.onStart()
    }

    override fun onStop() {
        AndroidMapKitController.onStop()
        super.onStop()
    }
}
