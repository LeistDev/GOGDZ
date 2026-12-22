package io.github.leistdev.gogdz

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.github.leistdev.gogdz.ui.theme.OpenCodeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            OpenCodeTheme {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(OpenCodeTheme.colors.background),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        text = "GOGDZ",
                        style = OpenCodeTheme.typography.display.copy(
                            color = OpenCodeTheme.colors.heading,
                        ),
                    )
                }
            }
        }
    }
}
