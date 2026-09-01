package com.hiittimer.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.hiittimer.app.ui.nav.HiitTimerNavHost
import com.hiittimer.app.ui.nav.HiitTimerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HiitTimerTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    HiitTimerNavHost()
                }
            }
        }
    }
}
