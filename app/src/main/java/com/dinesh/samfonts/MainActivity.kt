package com.dinesh.samfonts

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dinesh.samfonts.ui.StudioScreen
import com.dinesh.samfonts.ui.StudioViewModel
import com.dinesh.samfonts.ui.theme.SamFontsOneUiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(Color.BLACK)
        )
        setContent {
            SamFontsOneUiTheme {
                val vm: StudioViewModel = viewModel()
                StudioScreen(viewModel = vm)
            }
        }
    }
}
