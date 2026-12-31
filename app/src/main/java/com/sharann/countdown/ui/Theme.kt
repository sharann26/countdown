@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package com.sharann.countdown.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.sharann.countdown.R

private fun variable(res: Int, weight: FontWeight) =
    Font(res, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

private val Display = FontFamily(
    variable(R.font.space_grotesk, FontWeight.SemiBold),
    variable(R.font.space_grotesk, FontWeight.Bold),
)
private val Body = FontFamily(
    variable(R.font.geist, FontWeight.Normal),
    variable(R.font.geist, FontWeight.Medium),
    variable(R.font.geist, FontWeight.SemiBold),
)
val Mono = FontFamily(Font(R.font.space_mono_bold, FontWeight.Bold))

private fun style(family: FontFamily, size: Int, weight: FontWeight, line: Int) =
    TextStyle(fontFamily = family, fontSize = size.sp, fontWeight = weight, lineHeight = line.sp)

private val AppType = Typography(
    headlineLarge = style(Display, 28, FontWeight.Bold, 34),
    headlineMedium = style(Display, 22, FontWeight.SemiBold, 28),
    titleLarge = style(Body, 20, FontWeight.SemiBold, 26),
    bodyLarge = style(Body, 16, FontWeight.Normal, 24),
    bodyMedium = style(Body, 14, FontWeight.Normal, 20),
    labelLarge = style(Body, 14, FontWeight.SemiBold, 20),
    labelMedium = style(Body, 12, FontWeight.Medium, 16),
    labelSmall = style(Body, 12, FontWeight.Medium, 14),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFACC7FF), onPrimary = Color(0xFF002F67),
    background = Color(0xFF11131A), surface = Color(0xFF11131A),
    onSurface = Color(0xFFE1E2EB), onSurfaceVariant = Color(0xFFC2C6D5),
    surfaceContainerLow = Color(0xFF191C22), surfaceContainer = Color(0xFF1D2026),
    surfaceContainerHigh = Color(0xFF272A31), surfaceContainerHighest = Color(0xFF32353C),
    outline = Color(0xFF8C909E), outlineVariant = Color(0xFF424753),
)
private val Light = lightColorScheme(
    primary = Color(0xFF0059B9), onPrimary = Color.White,
    background = Color(0xFFF9F9FF), surface = Color(0xFFF9F9FF),
    onSurface = Color(0xFF191C22), onSurfaceVariant = Color(0xFF424753),
    surfaceContainerLow = Color(0xFFF2F3FC), surfaceContainer = Color(0xFFECEDF6),
    surfaceContainerHigh = Color(0xFFE7E8F1), surfaceContainerHighest = Color(0xFFE1E2EB),
    outline = Color(0xFF727784), outlineVariant = Color(0xFFC2C6D5),
)

@Composable
fun CountdownTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = if (isSystemInDarkTheme()) Dark else Light,
    typography = AppType,
    content = content,
)
