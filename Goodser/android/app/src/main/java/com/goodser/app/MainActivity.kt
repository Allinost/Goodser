package com.goodser.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import coil.compose.LocalImageLoader
import com.goodser.app.ui.navigation.GoodserNavGraph
import com.goodser.app.ui.theme.AppThemeMode
import com.goodser.app.ui.theme.GoodserTheme
import com.goodser.app.ui.theme.ThemeController
import com.goodser.app.util.ImageCacheManager

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ThemeController.init(applicationContext)
        setContent {
            val mode by ThemeController.mode.collectAsState()
            val imageLoader by ImageCacheManager.loader.collectAsState()
            val darkTheme = when (mode) {
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }
            val activeLoader = imageLoader ?: ImageCacheManager.currentLoader(applicationContext)
            GoodserTheme(darkTheme = darkTheme) {
                CompositionLocalProvider(LocalImageLoader provides activeLoader) {
                    GoodserNavGraph()
                }
            }
        }
    }
}
