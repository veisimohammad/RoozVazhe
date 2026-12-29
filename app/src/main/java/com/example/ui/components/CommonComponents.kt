package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.VocabCategory
import com.example.domain.LearningState
import com.example.ui.theme.LocalExtendedTypography
import com.example.ui.theme.RoozDimens

/**
 * Forces strict Left-To-Right layout for English vocabulary, IPA phonetics, and English examples
 * embedded inside the Persian RTL interface.
 */
@Composable
fun LtrTextBlock(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        content()
    }
}

@Composable
fun CefrBadge(
    level: String,
    modifier: Modifier = Modifier
) {
    val containerColor = when (level.uppercase()) {
        "A1" -> MaterialTheme.colorScheme.secondaryContainer
        "A2" -> MaterialTheme.colorScheme.primaryContainer
        "B1" -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.errorContainer
    }
    val contentColor = when (level.uppercase()) {
        "A1" -> MaterialTheme.colorScheme.onSecondaryContainer
        "A2" -> MaterialTheme.colorScheme.onPrimaryContainer
        "B1" -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onErrorContainer
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = containerColor,
        contentColor = contentColor
    ) {
        LtrTextBlock {
            Text(
                text = level.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = RoozDimens.sm, vertical = RoozDimens.xs)
            )
        }
    }
}

@Composable
fun LearningStateBadge(
    state: LearningState,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (state) {
        LearningState.NEW -> MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurfaceVariant
        LearningState.PENDING -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        LearningState.LEARNED -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        LearningState.MASTERED -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        LearningState.SUSPENDED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = bg,
        contentColor = fg
    ) {
        Text(
            text = state.labelFa,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = RoozDimens.sm, vertical = RoozDimens.xs)
        )
    }
}

@Composable
fun CategoryBadge(categoryCode: String, modifier: Modifier = Modifier) {
    val label = VocabCategory.fromCode(categoryCode).labelFa
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = RoozDimens.sm, vertical = RoozDimens.xs)
        )
    }
}

@Composable
fun PronunciationIconButton(
    onClick: () -> Unit,
    description: String = stringResource(R.string.cd_pronounce_word),
    modifier: Modifier = Modifier
) {
    FilledTonalIconButton(
        onClick = onClick,
        modifier = modifier
            .defaultMinSize(minWidth = RoozDimens.minTouch, minHeight = RoozDimens.minTouch)
            .semantics { contentDescription = description }
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
            contentDescription = description,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
fun VocabWordHeader(
    word: String,
    phonetic: String,
    level: String,
    posFa: String,
    onPronounce: () -> Unit,
    isCustom: Boolean = false,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedTypography.current
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(RoozDimens.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PronunciationIconButton(onClick = onPronounce)
        LtrTextBlock {
            androidx.compose.foundation.layout.Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = word,
                    style = ext.vocabWordCard,
                    color = MaterialTheme.colorScheme.primary
                )
                if (phonetic.isNotBlank()) {
                    Text(
                        text = phonetic,
                        style = ext.phonetic,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        CefrBadge(level = level)
        if (isCustom) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
            ) {
                Text(
                    text = "شخصی",
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = RoozDimens.sm, vertical = RoozDimens.xs)
                )
            }
        }
        if (posFa.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
            ) {
                Text(
                    text = posFa,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = RoozDimens.sm, vertical = RoozDimens.xs)
                )
            }
        }
    }
}
