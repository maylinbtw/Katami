package com.katami.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import com.katami.app.R

private val SerifItalic = FontFamily(Font(R.font.noto_serif_italic))
private val Mono = FontFamily(Font(R.font.droid_sans_mono))

internal val KatamiTypography = Typography(
    displayLarge = TextStyle(fontFamily = Mono, fontSize = 56.sp, letterSpacing = 3.sp, lineHeight = 68.sp),
    headlineLarge = TextStyle(fontFamily = SerifItalic, fontSize = 42.sp, lineHeight = 53.sp),
    headlineMedium = TextStyle(fontFamily = SerifItalic, fontSize = 30.sp, lineHeight = 39.sp),
    titleLarge = TextStyle(fontFamily = SerifItalic, fontSize = 24.sp, lineHeight = 32.sp),
    bodyLarge = TextStyle(fontFamily = Mono, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = Mono, fontSize = 13.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = Mono, fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = Mono, fontSize = 13.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontFamily = Mono, fontSize = 11.sp, lineHeight = 15.sp),
    labelSmall = TextStyle(fontFamily = Mono, fontSize = 10.sp, lineHeight = 14.sp, letterSpacing = 0.4.sp)
)
