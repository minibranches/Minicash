package com.uramos.minicash.ui.components

import com.uramos.minicash.ui.utils.rememberMinicashHaptics
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.uramos.minicash.R
import com.uramos.minicash.ui.theme.minicashSpatialSpec
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.uramos.minicash.ui.utils.MinicashColorUtils

@Composable
fun MinicashColorPicker(
    selectedColorHex: String,
    onColorSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberMinicashHaptics()
    var showPastel by remember { mutableStateOf(ColorPalette.isPastel(selectedColorHex)) }
    val strongLabel = stringResource(R.string.color_strong)
    val pastelLabel = stringResource(R.string.color_pastel)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        MinicashSegmentedChoice(
            options = listOf(false, true),
            isSelected = { showPastel == it },
            onSelect = {
                haptics.tick()
                showPastel = it
            },
            label = { if (it) pastelLabel else strongLabel }
        )

        val colors = if (showPastel) ColorPalette.pastel else ColorPalette.strong
        colors.chunked(COLUMNS).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                row.forEach { hex ->
                    // La celda mide lo que el tono elegido: al crecer no empuja a los demás
                    Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                        ColorSwatch(
                            hexColor = hex,
                            isSelected = selectedColorHex.equals(hex, ignoreCase = true),
                            onClick = {
                                haptics.click()
                                onColorSelected(hex)
                            }
                        )
                    }
                }
            }
        }
    }
}

private const val COLUMNS = 6

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ColorSwatch(
    hexColor: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val isDarkTheme = isSystemInDarkTheme()
    val parsedColor = MinicashColorUtils.parseHexColor(hexColor, MaterialTheme.colorScheme.primary)
    val contentColor = MinicashColorUtils.getContrastingContentColor(parsedColor, isDarkTheme)

    val size by animateDpAsState(
        targetValue = if (isSelected) 44.dp else 38.dp,
        animationSpec = minicashSpatialSpec(),
        label = "swatch_size"
    )

    Surface(
        onClick = onClick,
        shape = if (isSelected) MaterialShapes.Cookie9Sided.toShape() else CircleShape,
        color = parsedColor,
        border = if (isSelected) {
            androidx.compose.foundation.BorderStroke(2.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            androidx.compose.foundation.BorderStroke(1.dp, Color.Black.copy(alpha = 0.12f))
        },
        modifier = Modifier.size(size)
    ) {
        Box(contentAlignment = Alignment.Center) {
            AnimatedVisibility(
                visible = isSelected,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
