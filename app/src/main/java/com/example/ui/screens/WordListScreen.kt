package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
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
import com.example.data.model.CefrLevel
import com.example.data.model.ExamplePair
import com.example.data.model.VocabCategory
import com.example.data.model.VocabItem
import com.example.data.model.WordSortOrder
import com.example.domain.LearningState
import com.example.domain.PersianSearchNormalizer
import com.example.domain.toFa
import com.example.ui.components.CategoryBadge
import com.example.ui.components.CefrBadge
import com.example.ui.components.LearningStateBadge
import com.example.ui.components.LtrTextBlock
import com.example.ui.components.PronunciationIconButton
import com.example.ui.theme.LocalExtendedTypography
import com.example.ui.theme.RoozDimens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WordListScreen(
    allWords: List<VocabItem>,
    onOpenWordDetail: (String) -> Unit,
    onPronounce: (String) -> Unit,
    onAddCustomWord: (String, String, String, String, String, String, List<ExamplePair>, (String) -> Unit, (String) -> Unit) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val ext = LocalExtendedTypography.current
    var query by remember { mutableStateOf("") }
    var selectedLevel by remember { mutableStateOf<CefrLevel?>(null) }
    var selectedState by remember { mutableStateOf<LearningState?>(null) }
    var selectedCategory by remember { mutableStateOf<VocabCategory?>(null) }
    var favoritesOnly by remember { mutableStateOf(false) }
    var sortOrder by remember { mutableStateOf(WordSortOrder.LEVEL_ASC) }
    var sortMenuOpen by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }

    val levelRank = mapOf("A1" to 0, "A2" to 1, "B1" to 2, "B2" to 3)
    val filtered by remember(allWords, query, selectedLevel, selectedState, selectedCategory, favoritesOnly, sortOrder) {
        derivedStateOf {
            val base = allWords.filter { item ->
                val matchesLevel = selectedLevel == null || item.level.equals(selectedLevel!!.code, true)
                val matchesState = selectedState == null || item.state == selectedState
                val matchesCategory = selectedCategory == null || item.category.equals(selectedCategory!!.code, true)
                val matchesFav = !favoritesOnly || item.isFavorite
                val matchesQuery = PersianSearchNormalizer.matches(
                    query,
                    item.word,
                    item.meaningFa,
                    item.posFa,
                    item.noteText
                )
                matchesLevel && matchesState && matchesCategory && matchesFav && matchesQuery
            }
            when (sortOrder) {
                WordSortOrder.LEVEL_ASC -> base.sortedWith(compareBy({ levelRank[it.level] ?: 9 }, { it.word.lowercase() }))
                WordSortOrder.ALPHA_ASC -> base.sortedBy { it.word.lowercase() }
                WordSortOrder.STATUS -> base.sortedWith(compareBy({ it.state.ordinal }, { it.word.lowercase() }))
                WordSortOrder.DIFFICULT -> base.sortedWith(compareByDescending<VocabItem> { it.totalWrong }.thenBy { it.totalCorrect })
            }
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                modifier = Modifier.testTag("add_word_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.cd_add_word))
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(RoozDimens.screenMargin),
            verticalArrangement = Arrangement.spacedBy(RoozDimens.cardGap),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    verticalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("واژه‌نامه (${filtered.size.toFa()})", style = ext.titleEmphasized)
                        Column {
                            TextButton(onClick = { sortMenuOpen = true }) {
                                Text(sortOrder.labelFa)
                            }
                            DropdownMenu(
                                expanded = sortMenuOpen,
                                onDismissRequest = { sortMenuOpen = false }
                            ) {
                                WordSortOrder.entries.forEach { order ->
                                    DropdownMenuItem(
                                        text = { Text(order.labelFa) },
                                        onClick = {
                                            sortOrder = order
                                            sortMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("جست‌وجو به فارسی، عربی یا انگلیسی...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.cd_search)) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_clear_search))
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vocab_search_input")
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(RoozDimens.xs),
                        verticalArrangement = Arrangement.spacedBy(RoozDimens.xs)
                    ) {
                        FilterChip(
                            selected = favoritesOnly,
                            onClick = { favoritesOnly = !favoritesOnly },
                            label = { Text("نشان‌شده‌ها") }
                        )
                        CefrLevel.entries.forEach { lvl ->
                            FilterChip(
                                selected = selectedLevel == lvl,
                                onClick = { selectedLevel = if (selectedLevel == lvl) null else lvl },
                                label = { Text(lvl.code) }
                            )
                        }
                        LearningState.entries.forEach { st ->
                            FilterChip(
                                selected = selectedState == st,
                                onClick = { selectedState = if (selectedState == st) null else st },
                                label = { Text(st.labelFa) }
                            )
                        }
                    }
                }
            }

            items(filtered, key = { it.id }) { item ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .clickable { onOpenWordDetail(item.id) }
                ) {
                    Column(
                        modifier = Modifier.padding(RoozDimens.md),
                        verticalArrangement = Arrangement.spacedBy(RoozDimens.xs)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                        ) {
                            PronunciationIconButton(onClick = { onPronounce(item.word) })
                            LtrTextBlock {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.word, style = ext.vocabWordCompact, color = MaterialTheme.colorScheme.primary)
                                    if (item.phonetic.isNotBlank()) {
                                        Text(item.phonetic, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            if (item.isFavorite) {
                                Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                            CefrBadge(level = item.level)
                        }
                        Text(item.meaningFa, style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(RoozDimens.xs)) {
                            LearningStateBadge(state = item.state)
                            CategoryBadge(categoryCode = item.category)
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        CustomWordFormDialog(
            title = "افزودن واژه جدید",
            initialWord = null,
            onDismiss = { showAddDialog = false },
            onSave = { en, fa, phonetic, pos, category, level, examples ->
                onAddCustomWord(
                    en, fa, phonetic, pos, category, level, examples,
                    {
                        showAddDialog = false
                        onShowMessage("واژه جدید با موفقیت اضافه شد.")
                    },
                    { err -> onShowMessage(err) }
                )
            }
        )
    }
}

/**
 * Clarified rule: Only English word and Persian meaning are required.
 * All other fields (phonetic, part of speech, category, level, examples) are optional.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomWordFormDialog(
    title: String,
    initialWord: VocabItem?,
    onDismiss: () -> Unit,
    onSave: (
        word: String,
        meaningFa: String,
        phonetic: String,
        posFa: String,
        category: String,
        level: String,
        examples: List<ExamplePair>
    ) -> Unit
) {
    var word by remember { mutableStateOf(initialWord?.word.orEmpty()) }
    var meaningFa by remember { mutableStateOf(initialWord?.meaningFa.orEmpty()) }
    var phonetic by remember { mutableStateOf(initialWord?.phonetic.orEmpty()) }
    var posFa by remember { mutableStateOf(initialWord?.posFa.orEmpty()) }
    var category by remember { mutableStateOf(initialWord?.category ?: VocabCategory.DAILY.code) }
    var level by remember { mutableStateOf(initialWord?.level ?: CefrLevel.A1.code) }
    var ex1En by remember { mutableStateOf(initialWord?.examples?.getOrNull(0)?.en.orEmpty()) }
    var ex1Fa by remember { mutableStateOf(initialWord?.examples?.getOrNull(0)?.fa.orEmpty()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(RoozDimens.sm)
            ) {
                OutlinedTextField(
                    value = word,
                    onValueChange = { word = it; errorMsg = null },
                    label = { Text("واژه انگلیسی *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = meaningFa,
                    onValueChange = { meaningFa = it; errorMsg = null },
                    label = { Text("معنی فارسی *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "فیلدهای زیر اختیاری هستند:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = phonetic,
                    onValueChange = { phonetic = it },
                    label = { Text("تلفظ آوانگاری (اختیاری)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = posFa,
                    onValueChange = { posFa = it },
                    label = { Text("نقش دستوری به فارسی (اختیاری)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(RoozDimens.xs)) {
                    CefrLevel.entries.forEach { lvl ->
                        FilterChip(
                            selected = level == lvl.code,
                            onClick = { level = lvl.code },
                            label = { Text(lvl.code) }
                        )
                    }
                }
                OutlinedTextField(
                    value = ex1En,
                    onValueChange = { ex1En = it },
                    label = { Text("مثال انگلیسی (اختیاری)") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = ex1Fa,
                    onValueChange = { ex1Fa = it },
                    label = { Text("ترجمه مثال (اختیاری)") },
                    modifier = Modifier.fillMaxWidth()
                )
                errorMsg?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (word.isBlank()) {
                        errorMsg = "وارد کردن واژه انگلیسی الزامی است."
                        return@TextButton
                    }
                    if (meaningFa.isBlank()) {
                        errorMsg = "وارد کردن معنی فارسی الزامی است."
                        return@TextButton
                    }
                    val examples = if (ex1En.isNotBlank() || ex1Fa.isNotBlank()) {
                        listOf(ExamplePair(ex1En.trim(), ex1Fa.trim()))
                    } else emptyList()
                    onSave(word.trim(), meaningFa.trim(), phonetic.trim(), posFa.trim(), category, level, examples)
                }
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}
