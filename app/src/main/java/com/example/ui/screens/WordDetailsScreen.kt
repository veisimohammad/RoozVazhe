package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ExamplePair
import com.example.data.model.VocabItem
import com.example.domain.LearningState
import com.example.domain.LearningStateMachine
import com.example.domain.TehranJalaliCalendar
import com.example.domain.toFa
import com.example.ui.components.CategoryBadge
import com.example.ui.components.CefrBadge
import com.example.ui.components.LearningStateBadge
import com.example.ui.components.LtrTextBlock
import com.example.ui.components.PronunciationIconButton
import com.example.ui.theme.LocalExtendedTypography
import com.example.ui.theme.RoozDimens

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WordDetailsScreen(
    word: VocabItem,
    onBack: () -> Unit,
    onPronounce: (String) -> Unit,
    onMarkLearned: (String) -> Unit,
    onMarkAlreadyKnown: (String) -> Unit,
    onSuspend: (String) -> Unit,
    onResume: (String) -> Unit,
    onUndo: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onSaveNote: (String, String) -> Unit,
    onUpdateCustomWord: (String, String, String, String, String, String, String, List<ExamplePair>, () -> Unit, (String) -> Unit) -> Unit,
    onDeleteCustomWord: (String, () -> Unit, (String) -> Unit) -> Unit,
    onShowMessage: (String) -> Unit
) {
    BackHandler { onBack() }
    val ext = LocalExtendedTypography.current
    var noteDraft by remember(word.id, word.noteText) { mutableStateOf(word.noteText) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("جزئیات واژه") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { onToggleFavorite(word.id) },
                        modifier = Modifier.testTag("favorite_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (word.isFavorite) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = "نشان‌شده"
                        )
                    }
                    // Bundled words are strictly immutable: Edit/Delete only for custom words
                    if (word.isCustom) {
                        IconButton(onClick = { showEditDialog = true }) {
                            Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.cd_edit_word))
                        }
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.cd_delete_word))
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(RoozDimens.screenMargin),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(RoozDimens.cardGap)
            ) {
                // Hero card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(RoozDimens.lg),
                        verticalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LtrTextBlock {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = word.word,
                                        style = ext.vocabWordDisplay,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (word.phonetic.isNotBlank()) {
                                        Text(
                                            text = word.phonetic,
                                            style = ext.phonetic,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            PronunciationIconButton(onClick = { onPronounce(word.word) })
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(RoozDimens.xs),
                            verticalArrangement = Arrangement.spacedBy(RoozDimens.xs)
                        ) {
                            CefrBadge(level = word.level)
                            LearningStateBadge(state = word.state)
                            CategoryBadge(categoryCode = word.category)
                            if (word.posFa.isNotBlank()) {
                                Text(
                                    text = word.posFa,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = RoozDimens.xs, vertical = RoozDimens.xs)
                                )
                            }
                            if (word.isCustom) {
                                Text(
                                    text = "• واژه شخصی",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.padding(vertical = RoozDimens.xs)
                                )
                            }
                        }

                        Text(
                            text = word.meaningFa,
                            style = ext.headlineEmphasized,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // State controls
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(RoozDimens.md),
                        verticalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                    ) {
                        Text("وضعیت یادگیری", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "مرحله: ${LearningStateMachine.stageLabelFa(word.srsStage, word.state)} • صحیح: ${word.totalCorrect.toFa()} • نادرست: ${word.totalWrong.toFa()}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        word.nextReviewEpochDay?.let { nextDay ->
                            Text(
                                "مرور بعدی: ${TehranJalaliCalendar.jalaliFromTehranEpochDay(nextDay).formatFa()}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                        ) {
                            if (word.state == LearningState.PENDING || word.state == LearningState.NEW) {
                                Button(
                                    onClick = { onMarkLearned(word.id) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.size(RoozDimens.xs))
                                    Text("یاد گرفتم")
                                }
                                FilledTonalButton(
                                    onClick = { onMarkAlreadyKnown(word.id) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("بلدم")
                                }
                            }
                            if (word.state == LearningState.SUSPENDED) {
                                Button(
                                    onClick = { onResume(word.id) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.size(RoozDimens.xs))
                                    Text("ازسرگیری")
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { onSuspend(word.id) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.PauseCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.size(RoozDimens.xs))
                                    Text("تعلیق")
                                }
                            }
                        }

                        if (word.hasUndo) {
                            TextButton(onClick = { onUndo(word.id) }) {
                                Icon(Icons.Rounded.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(RoozDimens.xs))
                                Text("واگردانی آخرین تغییر")
                            }
                        }
                    }
                }

                // Examples
                if (word.examples.isNotEmpty()) {
                    Text("مثال‌ها", style = MaterialTheme.typography.titleMedium)
                    word.examples.forEach { ex ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(RoozDimens.md),
                                verticalArrangement = Arrangement.spacedBy(RoozDimens.xs)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                                ) {
                                    PronunciationIconButton(
                                        onClick = { onPronounce(ex.en) },
                                        description = stringResource(R.string.cd_pronounce_example)
                                    )
                                    LtrTextBlock {
                                        Text(
                                            text = ex.en,
                                            style = ext.exampleEn,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                if (ex.fa.isNotBlank()) {
                                    Text(
                                        text = ex.fa,
                                        style = ext.exampleFa,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Personal note
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(RoozDimens.md),
                        verticalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                    ) {
                        Text("یادداشت شخصی", style = MaterialTheme.typography.titleSmall)
                        OutlinedTextField(
                            value = noteDraft,
                            onValueChange = { noteDraft = it },
                            label = { Text("نکته، رمز یادگیری یا مثال شخصی") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2
                        )
                        Button(
                            onClick = {
                                onSaveNote(word.id, noteDraft)
                                onShowMessage("یادداشت ذخیره شد.")
                            },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("ذخیره یادداشت")
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog && word.isCustom) {
        CustomWordFormDialog(
            title = "ویرایش واژه شخصی",
            initialWord = word,
            onDismiss = { showEditDialog = false },
            onSave = { en, fa, phonetic, pos, category, level, examples ->
                onUpdateCustomWord(
                    word.id, en, fa, phonetic, pos, category, level, examples,
                    {
                        showEditDialog = false
                        onShowMessage("واژه با موفقیت ویرایش شد.")
                    },
                    { err -> onShowMessage(err) }
                )
            }
        )
    }

    if (showDeleteDialog && word.isCustom) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("حذف واژه شخصی") },
            text = { Text("آیا از حذف دائمی واژه «${word.word}» مطمئن هستید؟") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteCustomWord(
                            word.id,
                            {
                                showDeleteDialog = false
                                onBack()
                            },
                            { err -> onShowMessage(err) }
                        )
                    }
                ) {
                    Text("حذف", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("انصراف") }
            }
        )
    }
}
