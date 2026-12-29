package com.fedha.kjsearevision.core.designsystem

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Agriculture
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.MaterialTheme

data class SubjectVisual(
    val icon: ImageVector,
    val containerColor: Color,
    val iconTint: Color
)

@Composable
fun rememberSubjectVisual(subjectId: String, category: String?): SubjectVisual {
    val isDark = MaterialTheme.colorScheme.background.red < 0.2f
    val icon = when (subjectId.lowercase()) {
        "mathematics" -> Icons.Outlined.Calculate
        "english" -> Icons.AutoMirrored.Outlined.MenuBook
        "kiswahili" -> Icons.Outlined.Translate
        "integrated-science" -> Icons.Outlined.Science
        "agriculture" -> Icons.Outlined.Agriculture
        "social-studies" -> Icons.Outlined.Public
        "cre", "ire", "hre" -> Icons.Outlined.AutoStories
        "creative-arts" -> Icons.Outlined.Palette
        "pre-technical-studies" -> Icons.Outlined.Build
        else -> when (category?.lowercase()) {
            "sciences" -> Icons.Outlined.Science
            "languages" -> Icons.Outlined.Forum
            "technical" -> Icons.Outlined.Build
            "humanities" -> Icons.Outlined.Public
            else -> Icons.AutoMirrored.Outlined.MenuBook
        }
    }

    // Restrained, accessible educational palette paired with distinct icons
    val (bg, fg) = when (category?.lowercase()) {
        "sciences" -> if (isDark) Color(0xFF173A5C) to Color(0xFF9AC6F7)
        else Color(0xFFE3EEF9) to Color(0xFF123A63)

        "languages" -> if (isDark) Color(0xFF0E4742) to Color(0xFF7ADAD0)
        else Color(0xFFDEF2EE) to Color(0xFF0C685E)

        "technical" -> if (isDark) Color(0xFF28374D) to Color(0xFFB5C9E2)
        else Color(0xFFE7EDF4) to Color(0xFF274566)

        "humanities" -> if (isDark) Color(0xFF3E3323) to Color(0xFFE7C799)
        else Color(0xFFF6EFE3) to Color(0xFF6B4F24)

        else -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    }

    return SubjectVisual(icon = icon, containerColor = bg, iconTint = fg)
}
