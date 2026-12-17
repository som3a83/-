package com.example

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.data.local.AppPreferences
import com.example.ui.AppLockBridge
import com.example.ui.MoratabiApp
import com.example.ui.theme.MoratabiTheme
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {

    private var wentToBackground = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appPreferences = AppPreferences(applicationContext)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(
                    appPreferences.securitySettings,
                    AppLockBridge.isLocked
                ) { sec, locked ->
                    sec.screenProtectionEnabled || locked
                }.collect { secure ->
                    if (secure) {
                        window.setFlags(
                            WindowManager.LayoutParams.FLAG_SECURE,
                            WindowManager.LayoutParams.FLAG_SECURE
                        )
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                }
            }
        }

        setContent {
            MoratabiTheme {
                MoratabiApp()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (wentToBackground) {
            wentToBackground = false
            AppLockBridge.notifyAppReturnedFromBackground()
        }
        AppLockBridge.clearSuppression()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            wentToBackground = true
        }
    }
}
