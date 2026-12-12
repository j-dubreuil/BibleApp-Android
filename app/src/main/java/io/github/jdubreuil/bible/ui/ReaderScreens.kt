@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package io.github.jdubreuil.bible.ui

import android.content.Intent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jdubreuil.bible.BibleViewModel
import io.github.jdubreuil.bible.data.Book
import io.github.jdubreuil.bible.data.Corpus
import io.github.jdubreuil.bible.data.Testament
import io.github.jdubreuil.bible.data.Verse
import java.text.Normalizer

/** Nombre d'éléments affichés avant le premier verset (titre, pastilles, note, aide). */
private const val HEADER_ITEMS = 4

@Composable
fun ReaderScreen(vm: BibleViewModel, nav: Navigator) {
    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current
    var menuOpen by remember { mutableStateOf(false) }

    LaunchedEffect(vm.scrollRequest) {
        val request = vm.scrollRequest ?: return@LaunchedEffect
        val index = vm.verses.indexOfFirst { it.number == request.verse }
        listState.scrollToItem(if (request.verse <= 1 || index < 0) 0 else index + HEADER_ITEMS)
    }

    AppScaffold(
        title = vm.title,
        actions = {
            IconButton(onClick = { nav.push(Route.Books) }) {
                Icon(Icons.AutoMirrored.Filled.List, contentDescription = "Livres")
            }
            Box {
                TextButton(onClick = { menuOpen = true }) { Text(vm.translationId, fontWeight = FontWeight.Bold) }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    vm.bibleTranslations.forEach { translation ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(translation.name)
                                    Text(
                                        translation.tradition,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                            leadingIcon = {
                                if (translation.id == vm.translationId) Icon(Icons.Filled.Check, contentDescription = null)
                            },
                            onClick = {
                                vm.selectTranslation(translation.id)
                                menuOpen = false
                            },
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(text = { Text("Agrandir le texte") }, onClick = { vm.changeFontSize(2f) })
                    DropdownMenuItem(text = { Text("Réduire le texte") }, onClick = { vm.changeFontSize(-2f) })
                }
            }
        },
        bottomBar = {
            val selection = vm.selection
            if (selection != null) {
                Surface(tonalElevation = 3.dp) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            vm.reference(selection, Corpus.BIBLE),
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                        )
                        IconButton(onClick = {
                            clipboard.setText(
                                AnnotatedString("« ${vm.selectionText} » — ${vm.reference(selection, Corpus.BIBLE)} (${vm.translationId})"),
                            )
                            vm.clearSelection()
                        }) { Icon(Icons.Filled.ContentCopy, contentDescription = "Copier") }
                        Button(onClick = {
                            vm.compareRequestForSelection()?.let { nav.push(Route.Compare(it)) }
                        }) { Text("Récits communs") }
                        IconButton(onClick = { vm.clearSelection() }) {
                            Icon(Icons.Filled.Close, contentDescription = "Annuler la sélection")
                        }
                    }
                }
            }
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            contentPadding = padding.withMargins(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(
                    vm.title,
                    style = MaterialTheme.typography.headlineLarge,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                )
            }
            item {
                val parallels = vm.parallelsInCurrentChapter
                if (parallels.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(parallels, key = { it.id }) { parallel ->
                            AssistChip(
                                onClick = { nav.push(Route.ParallelDetail(parallel)) },
                                label = { Text(parallel.theme) },
                                leadingIcon = { Icon(kindIcon(parallel.kind), contentDescription = null) },
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.height(0.dp))
                }
            }
            item {
                val note = vm.psalmNumberingNote
                if (note != null) {
                    Row(
                        Modifier.clickable { nav.push(Route.Canon) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Tag, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(6.dp))
                        Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    Spacer(Modifier.height(0.dp))
                }
            }
            item {
                if (vm.selectedVerses.isEmpty()) {
                    Text(
                        "Touchez des versets pour les sélectionner et voir les récits en commun avec la Torah et le Coran.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Spacer(Modifier.height(0.dp))
                }
            }
            items(vm.verses, key = { it.id }) { verse ->
                VerseRow(
                    verse = verse,
                    fontSize = vm.fontSize,
                    isHighlighted = verse.number == vm.highlightedVerse,
                    isSelected = verse.number in vm.selectedVerses,
                    reference = "${vm.title}:${verse.number} (${vm.translationId})",
                    onTap = { vm.toggleSelection(verse.number) },
                )
            }
            item {
                Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    OutlinedButton(onClick = { vm.goToPreviousChapter() }, enabled = vm.hasPreviousChapter) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null)
                        Text("Précédent")
                    }
                    OutlinedButton(onClick = { vm.goToNextChapter() }, enabled = vm.hasNextChapter) {
                        Text("Suivant")
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                    }
                }
            }
        }
    }
}

@Composable
private fun VerseRow(
    verse: Verse,
    fontSize: Float,
    isHighlighted: Boolean,
    isSelected: Boolean,
    reference: String,
    onTap: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    val quoted = "« ${verse.text} » — $reference"
    val background = when {
        isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        isHighlighted -> Color(0x40FFD54F)
        else -> Color.Transparent
    }

    Box {
        Text(
            text = verseText(listOf(verse), fontSize, MaterialTheme.colorScheme.onSurfaceVariant, serif = true),
            lineHeight = (fontSize * 1.5f).sp,
            modifier = Modifier
                .fillMaxWidth()
                .background(background, RoundedCornerShape(6.dp))
                .combinedClickable(onClick = onTap, onLongClick = { menuOpen = true })
                .padding(horizontal = 4.dp, vertical = 2.dp),
        )
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(text = { Text("Copier le verset") }, onClick = {
                clipboard.setText(AnnotatedString(quoted))
                menuOpen = false
            })
            DropdownMenuItem(text = { Text("Partager") }, onClick = {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, quoted)
                }
                context.startActivity(Intent.createChooser(intent, null))
                menuOpen = false
            })
        }
    }
}

/**
 * Versets mis bout à bout, numéros en exposant. Le numéro de chapitre est ajouté
 * quand le passage change de chapitre (ex. « 10:1 »).
 */
fun verseText(verses: List<Verse>, fontSize: Float, numberColor: Color, serif: Boolean): AnnotatedString =
    buildAnnotatedString {
        var previousChapter: Int? = null
        verses.forEachIndexed { index, verse ->
            val label = if (previousChapter == null || previousChapter == verse.chapter) {
                "${verse.number}"
            } else {
                "${verse.chapter}:${verse.number}"
            }
            previousChapter = verse.chapter
            withStyle(
                SpanStyle(
                    fontSize = (fontSize * 0.6f).sp,
                    fontWeight = FontWeight.SemiBold,
                    color = numberColor,
                    baselineShift = BaselineShift.Superscript,
                ),
            ) { append("$label ") }
            withStyle(
                SpanStyle(fontSize = fontSize.sp, fontFamily = if (serif) FontFamily.Serif else FontFamily.Default),
            ) { append(verse.text) }
            if (index < verses.lastIndex) append(" ")
        }
    }

// MARK: Livres et chapitres

@Composable
fun BooksScreen(vm: BibleViewModel, nav: Navigator) {
    var filter by remember { mutableStateOf("") }
    val folded = fold(filter.trim())
    val books = if (folded.isEmpty()) vm.books else vm.books.filter { fold(it.name).contains(folded) }

    AppScaffold(title = "Livres", onBack = { nav.pop() }) { padding ->
        LazyColumn(contentPadding = padding.withMargins(horizontal = 0)) {
            item {
                OutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    label = { Text("Filtrer les livres") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                )
            }
            item {
                ListItem(
                    headlineContent = { Text("Pourquoi certaines Bibles ont plus de livres ?") },
                    leadingContent = { Icon(Icons.AutoMirrored.Filled.LibraryBooks, contentDescription = null) },
                    modifier = Modifier.clickable { nav.push(Route.Canon) },
                )
            }
            Testament.entries.forEach { testament ->
                val group = books.filter { it.testament == testament }
                if (group.isNotEmpty()) {
                    item(key = testament.name) { SectionHeader(testament.title) }
                    items(group, key = { it.code }) { book ->
                        ListItem(
                            headlineContent = { Text(book.name) },
                            supportingContent = if (book.isDeuterocanonical) {
                                { Text("Deutérocanonique", style = MaterialTheme.typography.labelSmall) }
                            } else {
                                null
                            },
                            trailingContent = if (book.code == vm.position.bookCode) {
                                { Icon(Icons.Filled.Bookmark, contentDescription = "Livre en cours", tint = MaterialTheme.colorScheme.primary) }
                            } else {
                                null
                            },
                            modifier = Modifier.clickable { nav.push(Route.Chapters(book)) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ChaptersScreen(vm: BibleViewModel, nav: Navigator, book: Book) {
    AppScaffold(title = book.name, onBack = { nav.pop() }) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(64.dp),
            contentPadding = padding.withMargins(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items((1..maxOf(1, book.chapterCount)).toList()) { chapter ->
                val isCurrent = book.code == vm.position.bookCode && chapter == vm.position.chapter
                val onClick = {
                    vm.goTo(book.code, chapter)
                    nav.popToRoot()
                }
                if (isCurrent) {
                    Button(onClick = onClick, modifier = Modifier.heightIn(min = 48.dp)) { Text("$chapter") }
                } else {
                    FilledTonalButton(onClick = onClick, modifier = Modifier.heightIn(min = 48.dp)) { Text("$chapter") }
                }
            }
        }
    }
}

@Composable
fun SectionHeader(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}

/** Minuscules, sans accents (pour filtrer les listes). */
fun fold(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()
