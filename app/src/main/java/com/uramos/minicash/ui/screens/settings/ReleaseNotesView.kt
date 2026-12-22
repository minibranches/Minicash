package com.uramos.minicash.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.uramos.minicash.data.update.NoteBlock
import com.uramos.minicash.data.update.NoteSection
import com.uramos.minicash.ui.theme.dialogSurface

/** Notas de una versión: títulos de sección, puntos con sangría y un desvanecido abajo mientras haya más texto. */
@Composable
internal fun ReleaseNotesView(sections: List<NoteSection>, modifier: Modifier = Modifier) {
    val scroll = rememberScrollState()
    val surface = MaterialTheme.colorScheme.dialogSurface
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 280.dp)
            .drawWithContent {
                drawContent()
                if (scroll.canScrollForward) {
                    val fade = 32.dp.toPx()
                    drawRect(Brush.verticalGradient(listOf(Color.Transparent, surface), startY = size.height - fade, endY = size.height))
                }
            }
            .verticalScroll(scroll),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        sections.forEach { section ->
            section.title?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            section.blocks.forEach { block -> NoteText(block) }
        }
    }
}

@Composable
private fun NoteText(block: NoteBlock) {
    val strong = SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    val text = buildAnnotatedString {
        block.spans.forEach { span ->
            if (span.bold) withStyle(strong) { append(span.text) } else append(span.text)
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (block.bullet) Text("•", style = MaterialTheme.typography.bodyMedium)
        Text(text = text, style = MaterialTheme.typography.bodyMedium)
    }
}
