package com.karbi.llbot

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewmodel.compose.viewModel
import com.karbi.llbot.model.AppTheme
import com.karbi.llbot.ui.ChatScreen
import com.karbi.llbot.ui.ChatViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: ChatViewModel = viewModel()
            val state by vm.uiState.collectAsState()
            MaterialTheme(colorScheme = themeColors(state.appTheme, state.isDarkMode)) {
                ChatScreen(viewModel = vm)
            }
        }
    }
}

private fun themeColors(theme: AppTheme, dark: Boolean): ColorScheme = when (theme) {
    AppTheme.KARBI_HILLS -> if (dark) darkColorScheme(
        primary = Color(0xFF81C784),
        primaryContainer = Color(0xFF1B5E20),
        onPrimaryContainer = Color(0xFFE8F5E9),
        surface = Color(0xFF121814),
        surfaceVariant = Color(0xFF1E2922),
        surfaceContainer = Color(0xFF18241C)
    ) else lightColorScheme(
        primary = Color(0xFF1B5E20),
        primaryContainer = Color(0xFFC8E6C9),
        onPrimaryContainer = Color(0xFF0A2E0D),
        surface = Color(0xFFF6FAF6),
        surfaceVariant = Color(0xFFE3EFE4),
        surfaceContainer = Color(0xFFDCECDC)
    )
    AppTheme.INDIGO -> if (dark) darkColorScheme(
        primary = Color(0xFF9FA8DA),
        primaryContainer = Color(0xFF283593),
        onPrimaryContainer = Color(0xFFE8EAF6),
        surface = Color(0xFF12131A),
        surfaceVariant = Color(0xFF1E202B),
        surfaceContainer = Color(0xFF191C28)
    ) else lightColorScheme(
        primary = Color(0xFF283593),
        primaryContainer = Color(0xFFDDE1FA),
        onPrimaryContainer = Color(0xFF11174A),
        surface = Color(0xFFF8F9FD),
        surfaceVariant = Color(0xFFE8EAF6),
        surfaceContainer = Color(0xFFE1E5F5)
    )
    AppTheme.TERRACOTTA -> if (dark) darkColorScheme(
        primary = Color(0xFFFFAB91),
        primaryContainer = Color(0xFF8D2B12),
        onPrimaryContainer = Color(0xFFFBE9E7),
        surface = Color(0xFF1A1210),
        surfaceVariant = Color(0xFF2B1D19),
        surfaceContainer = Color(0xFF261814)
    ) else lightColorScheme(
        primary = Color(0xFF9E3214),
        primaryContainer = Color(0xFFFFDBD0),
        onPrimaryContainer = Color(0xFF421004),
        surface = Color(0xFFFDF8F6),
        surfaceVariant = Color(0xFFF5E6E1),
        surfaceContainer = Color(0xFFF0DDD6)
    )
    AppTheme.OCEAN -> if (dark) darkColorScheme(
        primary = Color(0xFF4DD0E1),
        primaryContainer = Color(0xFF006064),
        onPrimaryContainer = Color(0xFFE0F7FA),
        surface = Color(0xFF0F1719),
        surfaceVariant = Color(0xFF192629),
        surfaceContainer = Color(0xFF142124)
    ) else lightColorScheme(
        primary = Color(0xFF006978),
        primaryContainer = Color(0xFFCDEFF4),
        onPrimaryContainer = Color(0xFF00272E),
        surface = Color(0xFFF5FAFB),
        surfaceVariant = Color(0xFFE0F0F3),
        surfaceContainer = Color(0xFFD5EAEE)
    )
}
