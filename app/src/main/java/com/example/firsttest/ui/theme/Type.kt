package com.example.firsttest.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val Default = Typography()

// Крупные стили плотнее и жирнее стандартных, остальные — как в Material 3.
val Typography = Typography(
    displayLarge = Default.displayLarge.copy(
        fontWeight = FontWeight.Bold,
        fontSize = 72.sp,
        lineHeight = 76.sp,
        letterSpacing = (-2).sp,
    ),
    displaySmall = Default.displaySmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineSmall = Default.headlineSmall.copy(fontWeight = FontWeight.Medium),
    titleLarge = Default.titleLarge.copy(fontWeight = FontWeight.SemiBold),
)
