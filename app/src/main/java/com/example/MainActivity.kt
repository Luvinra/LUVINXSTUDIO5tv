package com.example

import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.state.EditorState
import com.example.ui.MainStudioScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    private lateinit var editorState: EditorState

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        editorState = EditorState(this)
        enableEdgeToEdge()
        setupImmersiveFullscreen()

        setContent {
            val tabletSettings = editorState.tabletSettings
            LaunchedEffect(tabletSettings.keepScreenOn, tabletSettings.immersiveFullscreen) {
                applyWindowSettings(tabletSettings.keepScreenOn, tabletSettings.immersiveFullscreen)
            }

            MyApplicationTheme {
                var isSplashActive by remember { mutableStateOf(true) }

                Box(modifier = Modifier.fillMaxSize()) {
                    when (editorState.currentScreen) {
                        com.example.model.AppScreen.GALLERY -> com.example.ui.screens.GalleryScreen(editorState = editorState)
                        com.example.model.AppScreen.EDITOR -> MainStudioScreen(editorState = editorState)
                    }

                    if (isSplashActive) {
                        SplashScreen(
                            onSplashFinished = {
                                isSplashActive = false
                            }
                        )
                    }
                }
            }
        }
    }

    private fun setupImmersiveFullscreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        applyWindowSettings(editorState.tabletSettings.keepScreenOn, editorState.tabletSettings.immersiveFullscreen)
    }

    private fun applyWindowSettings(keepOn: Boolean, immersive: Boolean) {
        if (keepOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (immersive) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && ::editorState.isInitialized && editorState.tabletSettings.immersiveFullscreen) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (event != null && ::editorState.isInitialized) {
            if (editorState.handleInputKeyEvent(event)) {
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (event != null && ::editorState.isInitialized) {
            if (editorState.handleInputKeyEvent(event)) {
                return true
            }
        }
        return super.onKeyUp(keyCode, event)
    }

    override fun onPause() {
        super.onPause()
        if (::editorState.isInitialized) {
            editorState.saveCurrentProject(showToast = false)
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (::editorState.isInitialized) {
            editorState.onTrimMemory(level)
        }
    }
}
