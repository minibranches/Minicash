package com.uramos.minicash.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uramos.minicash.R
import com.uramos.minicash.data.preferences.AppIcon
import com.uramos.minicash.ui.components.CardTonalLevel
import com.uramos.minicash.ui.components.MinicashCard
import com.uramos.minicash.ui.theme.MinicashShapes
import com.uramos.minicash.ui.theme.MinicashThemeExtensions
import com.uramos.minicash.ui.utils.rememberMinicashHaptics

private class IconArt(val background: Int, val foreground: Int, val label: Int)

private fun art(icon: AppIcon): IconArt = when (icon) {
    AppIcon.BLUE -> IconArt(R.drawable.ic_launcher_background, R.drawable.ic_launcher_foreground, R.string.icon_blue)
    AppIcon.GREEN -> IconArt(R.drawable.ic_launcher_green_background, R.drawable.ic_launcher_green_foreground, R.string.icon_green)
    AppIcon.PURPLE -> IconArt(R.drawable.ic_launcher_purple_background, R.drawable.ic_launcher_purple_foreground, R.string.icon_purple)
    AppIcon.PINK -> IconArt(R.drawable.ic_launcher_pink_background, R.drawable.ic_launcher_pink_foreground, R.string.icon_pink)
    AppIcon.ORANGE -> IconArt(R.drawable.ic_launcher_orange_background, R.drawable.ic_launcher_orange_foreground, R.string.icon_orange)
    AppIcon.DARK -> IconArt(R.drawable.ic_launcher_dark_background, R.drawable.ic_launcher_dark_foreground, R.string.icon_dark)
    AppIcon.CHRISTMAS -> IconArt(R.drawable.ic_launcher_christmas_background, R.drawable.ic_launcher_christmas_foreground, R.string.icon_christmas)
    AppIcon.DEAD_DAY -> IconArt(R.drawable.ic_launcher_deadday_background, R.drawable.ic_launcher_deadday_foreground, R.string.icon_deadday)
    AppIcon.INDEPENDENCE -> IconArt(R.drawable.ic_launcher_independence_background, R.drawable.ic_launcher_independence_foreground, R.string.icon_independence)
    AppIcon.VALENTINE -> IconArt(R.drawable.ic_launcher_valentine_background, R.drawable.ic_launcher_valentine_foreground, R.string.icon_valentine)
}

private const val COLUMNS = 3

/** Elección del ícono de la app (Ajustes > Apariencia). */
@Composable
fun AppIconCard(viewModel: SettingsViewModel) {
    val spacing = MinicashThemeExtensions.spacing
    val haptics = rememberMinicashHaptics()
    val selected by viewModel.appIcon.collectAsStateWithLifecycle()
    val seasonal by viewModel.seasonalIcon.collectAsStateWithLifecycle()

    MinicashCard(level = CardTonalLevel.LOW, shape = MinicashShapes.Card, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(spacing.standard),
            verticalArrangement = Arrangement.spacedBy(spacing.medium)
        ) {
            Text(stringResource(R.string.icon_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            listOf(false to R.string.icon_colors, true to R.string.icon_seasons).forEach { (isSeason, title) ->
                Text(
                    stringResource(title),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AppIcon.entries.filter { it.seasonal == isSeason }.chunked(COLUMNS).forEach { row ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        row.forEach { icon ->
                            IconOption(
                                icon = icon,
                                selected = icon == selected,
                                onClick = {
                                    haptics.tick()
                                    viewModel.setAppIcon(icon)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.icon_seasonal), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        stringResource(R.string.icon_seasonal_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = seasonal,
                    thumbContent = if (seasonal) {
                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(SwitchDefaults.IconSize)) }
                    } else null,
                    onCheckedChange = {
                        haptics.click()
                        viewModel.setSeasonalIcon(it)
                    }
                )
            }

            Text(
                stringResource(R.string.icon_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun IconOption(icon: AppIcon, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val art = art(icon)
    Column(
        modifier = modifier
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .then(
                    if (selected) Modifier.border(BorderStroke(3.dp, MaterialTheme.colorScheme.primary), CircleShape)
                    else Modifier.border(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), CircleShape)
                )
                .padding(5.dp)
                .clip(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            // Un ícono adaptativo muestra los 72 dp centrales de 108: se dibuja a 1.5 veces y se recorta
            Image(painterResource(art.background), contentDescription = null, modifier = Modifier.requiredSize(81.dp))
            Image(painterResource(art.foreground), contentDescription = null, modifier = Modifier.requiredSize(81.dp))
        }
        Text(
            stringResource(art.label),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            textAlign = TextAlign.Center,
            maxLines = 2
        )
    }
}
