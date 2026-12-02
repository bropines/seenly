package io.github.bropines.lens.app.ui.viewer

import io.github.bropines.lens.app.resources.*
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import io.github.bropines.lens.app.ui.components.CopyIcon
import io.github.bropines.lens.app.ui.components.rememberCopyFlash
import androidx.compose.material.icons.rounded.GTranslate
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.bropines.lens.app.ui.components.languageName
import io.github.bropines.lens.app.platform.PlatformServices
import io.github.bropines.lens.protocol.Paragraph

/** A tapped paragraph: its original next to its translation, both copyable. */
@Composable
fun ParagraphSheet(
    paragraph: Paragraph,
    services: PlatformServices,
    onDismiss: () -> Unit,
    onTranslateWithGoogle: (String) -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val translation = paragraph.translation
            Text(
                (paragraph.language ?: translation?.sourceLanguage)
                    ?.let { stringResource(Res.string.paragraph_original_language, languageName(it)) }
                    ?: stringResource(Res.string.original),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            SelectionContainer { Text(paragraph.readableText(), style = MaterialTheme.typography.bodyLarge) }
            if (translation != null) {
                HorizontalDivider()
                Text(
                    stringResource(Res.string.paragraph_translation_language, languageName(translation.targetLanguage)),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                SelectionContainer { Text(translation.text, style = MaterialTheme.typography.titleMedium) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                val compact = PaddingValues(horizontal = 10.dp)
                val copyOriginal = rememberCopyFlash()
                FilledTonalButton(onClick = { services.copyText(paragraph.readableText()); copyOriginal.flash() }, contentPadding = compact, modifier = Modifier.weight(1f)) {
                    CopyIcon(copyOriginal.on, null, Modifier.padding(end = 6.dp))
                    Text(stringResource(Res.string.original), maxLines = 1)
                }
                if (translation != null) {
                    val copyTranslation = rememberCopyFlash()
                    FilledTonalButton(onClick = { services.copyText(translation.text); copyTranslation.flash() }, contentPadding = compact, modifier = Modifier.weight(1f)) {
                        CopyIcon(copyTranslation.on, null, Modifier.padding(end = 6.dp))
                        Text(stringResource(Res.string.translation), maxLines = 1)
                    }
                }
                OutlinedButton(onClick = { onTranslateWithGoogle(paragraph.readableText()) }, contentPadding = compact, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.GTranslate, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                    Text("Google", maxLines = 1)
                }
            }
        }
    }
}
