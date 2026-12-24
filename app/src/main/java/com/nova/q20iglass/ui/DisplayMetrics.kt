package com.nova.q20iglass.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Sheet geometry shared by the compact popup and the 7-tap hidden settings view. */
object PopupMetrics {
    const val WIDTH_FRACTION = 0.94f
    const val MAIN_HEIGHT_FRACTION = 0.58f
    const val SETTINGS_HEIGHT_FRACTION = 0.94f
    val OuterMargin = 10.dp
    val SheetCorner = 34.dp

    fun usableHeight(screenHeight: Dp, topInset: Dp, bottomInset: Dp): Dp =
        (screenHeight - topInset - bottomInset - 16.dp).coerceAtLeast(240.dp)

    fun sheetWidth(screenWidth: Dp): Dp = screenWidth * WIDTH_FRACTION

    fun sheetHeight(usableHeight: Dp, settingsOpen: Boolean): Dp =
        usableHeight * if (settingsOpen) SETTINGS_HEIGHT_FRACTION else MAIN_HEIGHT_FRACTION
}
