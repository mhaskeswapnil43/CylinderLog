package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.ui.navigation.CylinderNavGraph
import com.example.ui.theme.CylinderLogTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as CylinderLogApp).container
        setContent {
            CylinderLogTheme {
                CylinderNavGraph(container = container)
            }
        }
    }
}
