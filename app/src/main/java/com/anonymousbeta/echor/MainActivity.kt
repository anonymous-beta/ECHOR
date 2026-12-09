
package com.anonymousbeta.echor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.anonymousbeta.echor.ui.EchorApp
import com.anonymousbeta.echor.ui.theme.EchorTheme
import com.anonymousbeta.echor.ui.theme.EchorThemeController

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        EchorThemeController.load(applicationContext)

        setContent {
            EchorTheme {
                EchorApp()
            }
        }
    }
}
