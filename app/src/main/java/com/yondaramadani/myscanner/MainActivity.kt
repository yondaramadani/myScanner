package com.yondaramadani.myscanner

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.yondaramadani.myscanner.ui.ScannerNav
import com.yondaramadani.myscanner.ui.theme.MyScannerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyScannerTheme {
                ScannerNav()
            }
        }
    }
}
