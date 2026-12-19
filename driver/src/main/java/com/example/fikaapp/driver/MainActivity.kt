package com.example.fikaapp.driver

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DriverTheme {
                DriverRoot()
            }
        }
    }
}

/** Asks for location once, then shows the driver screens. */
@Composable
private fun DriverRoot() {
    val context = LocalContext.current
    val permissions = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }
    LaunchedEffect(Unit) {
        val granted = permissions.any {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        if (!granted) launcher.launch(permissions)
    }
    DriverApp()
}

@Composable
private fun DriverTheme(content: @Composable () -> Unit) {
    // Fika brand colors from the design system: Dark Navy, Dark Green, Warm White, Lime Green.
    val colors = lightColorScheme(
        primary = Color(0xFF335C26),
        onPrimary = Color.White,
        secondary = Color(0xFFB8E838),
        onSecondary = Color(0xFF0E171F),
        background = Color(0xFFFAFBF5),
        surface = Color.White,
        onBackground = Color(0xFF0E171F),
        onSurface = Color(0xFF0E171F),
        error = Color(0xFFB3261E)
    )
    MaterialTheme(colorScheme = colors, content = content)
}
