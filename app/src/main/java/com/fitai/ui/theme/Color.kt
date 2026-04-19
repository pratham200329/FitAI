package com.fitai.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

val Primary = Color(0xFF7F5AF0)
val Secondary = Color(0xFF2CB67D)
val Accent = Color(0xFFFF7A18)
val BackgroundDark = Color(0xFF0F172A)
val CardDark = Color(0xFF1E293B)
val TextWhite = Color(0xFFF8FAFC)
val TextGray = Color(0xFF94A3B8)
val CardStroke = Color(0xFF334155)

val PurpleTealGradient = Brush.linearGradient(
    colors = listOf(Primary, Secondary)
)

val CoralAmberGradient = Brush.linearGradient(
    colors = listOf(Accent, Color(0xFFFFB15A))
)

val BlueCyanGradient = Brush.linearGradient(
    colors = listOf(Color(0xFF2563EB), Color(0xFF06B6D4))
)

val GreenLimeGradient = Brush.linearGradient(
    colors = listOf(Secondary, Color(0xFF84CC16))
)

val Purple40 = Primary
val PurpleGradients = Brush.verticalGradient(
    colors = listOf(Primary, Color(0xFF9c27b0))
)
