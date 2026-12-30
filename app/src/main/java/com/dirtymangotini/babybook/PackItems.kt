package com.dirtymangotini.babybook

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.dirtymangotini.babybook.core.packs.LocalizedText
import com.dirtymangotini.babybook.core.packs.PackSource
import com.dirtymangotini.babybook.core.packs.resolve
import java.util.Locale
import com.dirtymangotini.babybook.core.design.SproutCard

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
    SproutCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (sources.isNotEmpty()) {
                    val openLabel = stringResource(R.string.pack_link_open)
                    sources.forEach { source ->
                        val description = "$openLabel: ${source.title}"
                        IconButton(
                            onClick = { runCatching { uriHandler.openUri(source.url) } },
                            modifier = Modifier.semantics { contentDescription = description },
                        ) {
                            Icon(
                                imageVector = Icons.Filled.OpenInBrowser,
                                contentDescription = openLabel,
                            )
                        }
                    }
                }
            }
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
            val detailLines = buildList {
                if (disclaimer.isNotBlank()) add(disclaimer)
                if (sources.isNotEmpty()) {
                    add(
                        stringResource(
                            R.string.pack_source_label,
                            sources.joinToString("; ") { "${it.title} (${it.sourceDate})" },
                        ),
                    )
                }
                if (reviewDate.isNotBlank()) {
                    add(stringResource(R.string.pack_reviewed_label, formatIsoDate(reviewDate, locale)))
                }
            }
            if (detailLines.isNotEmpty()) {
                InfoToggle(text = detailLines.joinToString("\n\n"))
            }
        }
    }
}
