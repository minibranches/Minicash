package com.uramos.minicash.ui.transactions

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uramos.minicash.R
import com.uramos.minicash.i18n.toCurrencyFormat
import com.uramos.minicash.ui.components.evaluateMathExpression
import kotlinx.coroutines.delay
import kotlin.math.roundToLong

/** Cuánto se puede retomar un borrador. */
const val DRAFT_MILLIS = 8_000

/** Aviso con cuenta regresiva para retomar un movimiento cerrado a medias; si no se toca, se descarta. */
@Composable
fun DraftBanner(
    viewModel: AddTransactionViewModel,
    visible: Boolean,
    onResume: () -> Unit,
    modifier: Modifier = Modifier
) {
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    // Se recuerda lo último mostrado para que no se vacíe mientras sale de pantalla
    var shown by remember { mutableStateOf<AddTransactionUiState?>(null) }
    val remaining = remember { Animatable(1f) }

    LaunchedEffect(draft) {
        val current = draft ?: return@LaunchedEffect
        shown = current
        remaining.snapTo(1f)
        // El plazo no depende de que las animaciones estén activas: lo marca la espera
        delay(DRAFT_MILLIS.toLong())
        viewModel.discardDraft()
    }
    LaunchedEffect(draft) {
        if (draft != null) remaining.animateTo(0f, tween(DRAFT_MILLIS, easing = LinearEasing))
    }

    AnimatedVisibility(
        visible = visible && draft != null,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        modifier = modifier
    ) {
        val state = shown ?: return@AnimatedVisibility
        val cents = (evaluateMathExpression(state.amountExpression) * 100.0).roundToLong()
        val detail = listOfNotNull(state.concept.trim().ifEmpty { null }, cents.takeIf { it > 0 }?.toCurrencyFormat())
            .joinToString(" • ")

        Surface(
            onClick = onResume,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            shadowElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(
                    progress = { remaining.value },
                    color = MaterialTheme.colorScheme.inversePrimary,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.tx_draft), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    if (detail.isNotEmpty()) {
                        Text(detail, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Text(
                    stringResource(R.string.tx_draft_resume),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.inversePrimary
                )
            }
        }
    }
}
