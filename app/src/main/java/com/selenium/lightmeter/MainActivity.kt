package com.selenium.lightmeter

import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.selenium.lightmeter.ui.MeterViewModel
import com.selenium.lightmeter.ui.SeleniumRoot
import com.selenium.lightmeter.ui.SeleniumTab

class MainActivity : ComponentActivity() {

    private val viewModel: MeterViewModel by viewModels {
        MeterViewModel.Factory((application as SeleniumApp).container)
    }

    @Volatile
    private var currentTab: SeleniumTab = SeleniumTab.METER

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            SeleniumRoot(
                viewModel = viewModel,
                onActiveTabChanged = { tab -> currentTab = tab }
            )
        }
    }

    /**
     * Hardware Volume Up / Down keys act as a one-handed physical Hold/Lock trigger
     * while on the main light meter screen.
     */
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (currentTab == SeleniumTab.METER &&
            (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)
        ) {
            if (event?.repeatCount == 0) {
                viewModel.onToggleHold()
            }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }
}
