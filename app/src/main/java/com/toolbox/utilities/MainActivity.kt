package com.toolbox.utilities

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.fragment.app.FragmentActivity
import com.toolbox.utilities.billing.BillingManager
import com.toolbox.utilities.data.AppPrefs
import com.toolbox.utilities.navigation.ToolboxNavGraph
import com.toolbox.utilities.ui.theme.ToolboxTheme

/** FragmentActivity (a ComponentActivity subclass) so BiometricPrompt can attach to it. */
class MainActivity : FragmentActivity() {
    private lateinit var billing: BillingManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        billing = BillingManager(applicationContext)
        billing.start()
        setContent {
            val prefs = remember { AppPrefs.get(applicationContext) }
            val themeMode by prefs.themeMode.collectAsState(initial = AppPrefs.ThemeMode.SYSTEM)
            val dynamic by prefs.dynamicColor.collectAsState(initial = false)
            ToolboxTheme(themeMode = themeMode, dynamicColor = dynamic) {
                ToolboxNavGraph(billing = billing)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::billing.isInitialized) billing.refreshPurchases()
    }

    override fun onDestroy() {
        if (::billing.isInitialized) billing.stop()
        super.onDestroy()
    }
}
