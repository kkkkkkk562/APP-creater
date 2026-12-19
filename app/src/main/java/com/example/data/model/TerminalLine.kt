package com.example.data.model

import androidx.compose.ui.graphics.Color
import java.util.UUID

data class TerminalLine(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val color: Color = Color(0xFFBCBEC4)
)
