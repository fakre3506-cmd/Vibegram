package com.vibegram.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import com.example.ui.theme.VeloTheme

/**
 * VibeGram Compose theme entrypoint bridging the repository's existing design system
 * (`com.example.ui.theme.VeloTheme`).
 */
@Composable
fun VibeGramTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    VeloTheme(
        darkTheme = darkTheme,
        content = content,
    )
}
