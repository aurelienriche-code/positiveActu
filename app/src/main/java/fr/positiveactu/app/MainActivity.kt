package fr.positiveactu.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import fr.positiveactu.app.ui.navigation.AppNavigation
import fr.positiveactu.app.ui.theme.PositiveActuTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PositiveActuTheme {
                AppNavigation()
            }
        }
    }
}
