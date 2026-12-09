package com.hamzacode.gigwake

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.hamzacode.gigwake.ui.screens.HomeScreen
import com.hamzacode.gigwake.ui.theme.GigWakeColors
import com.hamzacode.gigwake.ui.theme.GigWakeTheme

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        setContent {
            GigWakeTheme {
                Scaffold(
                    containerColor = GigWakeColors.GroupedBackground,
                    topBar = {
                        Surface(
                            color = GigWakeColors.GroupedBackground.copy(alpha = 0.92f),
                            shadowElevation = 0.dp
                        ) {
                            TopAppBar(
                                title = {
                                    Text(
                                        text = "GigWake",
                                        style = MaterialTheme.typography.headlineMedium
                                    )
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = Color.Transparent,
                                    titleContentColor = GigWakeColors.TextPrimary
                                )
                            )
                        }
                    }
                ) { innerPadding ->
                    HomeScreen(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}
