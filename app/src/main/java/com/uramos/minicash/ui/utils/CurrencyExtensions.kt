package com.uramos.minicash.ui.utils

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.uramos.minicash.ui.theme.MinicashThemeExtensions

@Composable
fun getAmountColor(amount: Long): Color {
    val financialColors = MinicashThemeExtensions.financialColors
    return when {
        amount > 0 -> financialColors.income
        amount < 0 -> financialColors.expense
        else -> financialColors.neutral
    }
}
