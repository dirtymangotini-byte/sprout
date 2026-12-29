package com.dirtymangotini.babybook

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.dirtymangotini.babybook.core.design.MinTouchTarget
import com.dirtymangotini.babybook.core.packs.LocalizedText
import com.dirtymangotini.babybook.core.packs.PackSource
import com.dirtymangotini.babybook.core.packs.resolve
import java.util.Locale

@Composable
fun PackItemCard(
    title: String,
    ageRange: LocalizedText?,
    body: String,
    questions: List<LocalizedText> = emptyList(),
    disclaimer: String = "",
    sources: List<PackSource> = emptyList(),
    reviewDate: String = "",
    langTag: String,
    locale: Locale,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    val ageLabel = ageRange?.resolve(langTag).orEmpty()
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (ageLabel.isNotBlank()) {
                Text(
                    text = ageLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (body.isNotBlank()) {
                Text(body, style = MaterialTheme.typography.bodyMedium)
            }
            val shownQuestions = questions.map { it.resolve(langTag) }.filter { it.isNotBlank() }
            if (shownQuestions.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.pack_questions),
                    style = MaterialTheme.typography.labelLarge,
                )
                shownQuestions.forEach { question ->
                    Text(
                        text = stringResource(R.string.pack_question_item, question),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            if (disclaimer.isNotBlank()) {
                Text(
                    text = disclaimer,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (sources.isNotEmpty()) {
                Text(
                    text = stringResource(
                        R.string.pack_source_label,
                        sources.joinToString("; ") { "${it.title} (${it.sourceDate})" },
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                sources.forEach { source ->
                    val openLabel = stringResource(R.string.pack_link_open)
                    val description = "$openLabel: ${source.title}"
                    TextButton(
                        onClick = { runCatching { uriHandler.openUri(source.url) } },
                        modifier = Modifier
                            .heightIn(min = MinTouchTarget)
                            .semantics { contentDescription = description },
                    ) {
                        Text(openLabel)
                    }
                }
            }
            if (reviewDate.isNotBlank()) {
                Text(
                    text = stringResource(R.string.pack_reviewed_label, formatIsoDate(reviewDate, locale)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
