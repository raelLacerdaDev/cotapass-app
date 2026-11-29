package com.raellacerda.developer.cotapass

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.raellacerda.developer.cotapass.trips.NightSkyTheme
import com.raellacerda.developer.cotapass.trips.TripsNavigation

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            NightSkyTheme {
                TripsNavigation()
            }
        }
    }
}
