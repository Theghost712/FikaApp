package com.example.fikaapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.fikaapp.ui.passenger.PassengerApp
import com.example.fikaapp.ui.theme.FikaAppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FikaAppTheme {
                PassengerApp()
            }
        }
    }
}
