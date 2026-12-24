package com.seba.autohz

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.seba.autohz.data.ConfigStore
import com.seba.autohz.service.AutoHzService
import com.seba.autohz.ui.AutoHzScreen
import com.seba.autohz.ui.theme.AutoHzTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val cfg = ConfigStore.load(this)
        if (cfg.enabled) {
            AutoHzService.start(this)
        }

        setContent {
            AutoHzTheme {
                val config by ConfigStore.config.collectAsState()
                val status by ConfigStore.status.collectAsState()

                AutoHzScreen(
                    config = config,
                    status = status,
                    onUpdateConfig = { transform ->
                        val updated = ConfigStore.update(this, transform)
                        if (updated.enabled) {
                            AutoHzService.start(this)
                            AutoHzService.triggerEvaluate(this)
                        } else {
                            AutoHzService.stop(this)
                        }
                    }
                )
            }
        }
    }
}
