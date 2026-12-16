@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.jdubreuil.bible.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jdubreuil.bible.BibleViewModel
import io.github.jdubreuil.bible.data.CompareRequest
import io.github.jdubreuil.bible.data.Corpus
import io.github.jdubreuil.bible.data.Parallel
import io.github.jdubreuil.bible.data.ParallelKind
import io.github.jdubreuil.bible.data.Passage
import io.github.jdubreuil.bible.data.SearchQuery
import io.github.jdubreuil.bible.data.SearchResult
import io.github.jdubreuil.bible.data.TextContext
import io.github.jdubreuil.bible.data.Translation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

fun kindIcon(kind: ParallelKind): ImageVector = when (kind) {
    ParallelKind.PARALLEL -> Icons.Filled.SwapHoriz
    ParallelKind.QUOTE -> Icons.Filled.FormatQuote
    ParallelKind.DIVERGENCE -> Icons.AutoMirrored.Filled.CallSplit
}

private fun kindColor(kind: ParallelKind): Color = when (kind) {
    ParallelKind.PARALLEL -> Color(0xFF1D5FB4)
    ParallelKind.QUOTE -> Color(0xFF2E7D32)
    ParallelKind.DIVERGENCE -> Color(0xFFB25000)
}

// MARK: Écran « Récits en commun » (à partir d'une sélection)

@Composable
fun CompareScreen(vm: BibleViewModel, nav: Navigator, request: CompareRequest) {
    // Torah par défaut pour Genèse–Deutéronome, Coran sinon.
    var corpus by remember { mutableStateOf(if (request.passage.isInTorah) Corpus.TORAH else Corpus.QURAN) }
    val matching = vm.parallelsMatching(request.passage)

    LaunchedEffect(Unit) {
        // L'explication s'affiche d'elle-même la première fois.
        if (!vm.introSeen) {
            vm.markIntroSeen()
            nav.push(Route.Intro)
        }
    }

    AppScaffold(
        title = "Récits en commun",
        onBack = { nav.pop() },
        actions = { InfoButton { nav.push(Route.Intro) } },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            vm.currentTranslation?.let { PassageCard(vm, request.passage, Corpus.BIBLE, listOf(it)) }

            TabRow(selectedTabIndex = if (corpus == Corpus.TORAH) 0 else 1) {
                Tab(selected = corpus == Corpus.TORAH, onClick = { corpus = Corpus.TORAH }, text = { Text("Torah") })
                Tab(selected = corpus == Corpus.QURAN, onClick = { corpus = Corpus.QURAN }, text = { Text("Coran") })
            }

            ContextBox(
                writings = listOf(
                    TextContext.writing(Corpus.BIBLE, request.passage.bookCode),
                    if (corpus == Corpus.TORAH) TextContext.TORAH else TextContext.QURAN,
                ).distinct(),
            )

            if (corpus == Corpus.TORAH) {
                TorahContent(vm, request, matching)
            } else {
                QuranContent(vm, request, matching)
            }
        }
    }
}

@Composable
private fun TorahContent(vm: BibleViewModel, request: CompareRequest, matching: List<Parallel>) {
    val translations = vm.translationsOf(Corpus.TORAH)
    if (translations.isEmpty()) {
        Muted("Aucun texte de la Torah n'est installé dans la base.")
        return
    }
    if (request.passage.isInTorah) {
        SectionTitle("Même passage dans la Torah")
        PassageCard(vm, request.passage, Corpus.TORAH, translations)
    }
    val linked = matching.filter { it.torahPassages.isNotEmpty() }
    linked.forEach { parallel ->
        val passages = parallel.torahPassages.filterNot { it.overlaps(request.passage) }
        if (passages.isNotEmpty()) {
            ParallelHeader(parallel)
            passages.forEach { PassageCard(vm, it, Corpus.TORAH, translations) }
        }
    }
    if (!request.passage.isInTorah && linked.isEmpty()) {
        Muted("Aucun passage de la Torah n'est répertorié pour cette sélection.")
    }
    key(Corpus.TORAH) { KeywordSearchSection(vm, Corpus.TORAH, request.text) }
}

@Composable
private fun QuranContent(vm: BibleViewModel, request: CompareRequest, matching: List<Parallel>) {
    val translations = vm.translationsOf(Corpus.QURAN)
    if (translations.isEmpty()) {
        Muted("Aucun texte du Coran n'est installé dans la base.")
        return
    }
    val linked = matching.filter { it.quran.isNotEmpty() }
    if (linked.isEmpty()) {
        Muted("Aucun passage n'est répertorié pour cette sélection. Vous pouvez chercher des mots ci-dessous.")
    }
    linked.forEach { parallel ->
        ParallelHeader(parallel)
        parallel.quran.forEach { PassageCard(vm, it, Corpus.QURAN, translations) }
    }
    key(Corpus.QURAN) { KeywordSearchSection(vm, Corpus.QURAN, request.text) }
}

// MARK: Recherche par mots

/**
 * Les noms propres repérés dans la sélection (Moïse, Noé, Marie…) sont proposés
 * et cherchés sous leur forme anglaise (Pickthall, JPS 1917). On peut aussi saisir ses mots.
 */
@Composable
private fun KeywordSearchSection(vm: BibleViewModel, corpus: Corpus, sourceText: String) {
    val translations = vm.translationsOf(corpus)
    val detected = remember(sourceText) { vm.detectNames(sourceText) }
    var activeNames by remember(sourceText) { mutableStateOf(detected.toSet()) }
    var freeText by remember { mutableStateOf("") }
    var targetId by remember {
        mutableStateOf((translations.firstOrNull { it.language == "en" } ?: translations.firstOrNull())?.id.orEmpty())
    }
    var result by remember { mutableStateOf(SearchResult.EMPTY) }
    var terms by remember { mutableStateOf(emptyList<String>()) }

    val target = translations.firstOrNull { it.id == targetId }
    val companion = translations.firstOrNull { it.id != targetId }
    val supportsNames = target != null && detected.any { vm.nameForms(it, target).isNotEmpty() }

    LaunchedEffect(targetId, freeText, activeNames) {
        delay(250)
        val t = target ?: return@LaunchedEffect
        val fts: String?
        if (freeText.isNotBlank()) {
            fts = SearchQuery.fts(freeText)
            terms = SearchQuery.terms(freeText)
        } else {
            val forms = detected.filter { it in activeNames }.flatMap { vm.nameForms(it, t) }
            fts = SearchQuery.anyOf(forms)
            terms = forms
        }
        result = if (fts == null) SearchResult.EMPTY else withContext(Dispatchers.IO) { vm.search(fts, t.id, 50) }
    }

    SectionTitle("Recherche par mots")
    if (translations.size > 1) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            translations.forEach { t ->
                FilterChip(selected = t.id == targetId, onClick = { targetId = t.id }, label = { Text(t.name) })
            }
        }
    }
    if (detected.isNotEmpty()) {
        if (supportsNames) {
            Muted("Noms repérés dans la sélection :")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                detected.forEach { name ->
                    FilterChip(
                        selected = name in activeNames,
                        onClick = { activeNames = if (name in activeNames) activeNames - name else activeNames + name },
                        label = { Text(vm.nameLabel(name)) },
                    )
                }
            }
        } else {
            Muted("Les noms propres sont cherchés dans la traduction anglaise.")
        }
    }
    OutlinedTextField(
        value = freeText,
        onValueChange = { freeText = it },
        label = {
            Text(
                when (target?.language) {
                    "ar" -> "Mots en arabe…"
                    "he" -> "Mots en hébreu…"
                    else -> "Autres mots (en anglais)…"
                },
            )
        },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )

    val hasQuery = freeText.isNotBlank() || (supportsNames && activeNames.isNotEmpty())
    when {
        result.hits.isEmpty() && hasQuery -> Muted("Aucun résultat.")
        result.hits.isEmpty() && detected.isEmpty() -> Muted("Aucun nom propre reconnu dans la sélection. Saisissez des mots à chercher.")
        result.hits.isEmpty() -> Muted("Activez un nom ou saisissez des mots à chercher.")
        else -> {
            Muted(
                if (result.total > result.hits.size) "${result.hits.size} premiers résultats sur ${result.total}"
                else "${result.total} résultat${if (result.total > 1) "s" else ""}",
            )
            result.hits.forEach { hit ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        vm.reference(Passage(hit.bookCode, hit.chapter, hit.verse, hit.chapter, hit.verse), corpus),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    DirectionalText(target?.isRightToLeft == true) {
                        Text(highlighted(hit.text, terms), fontFamily = if (target?.isRightToLeft == true) FontFamily.Default else FontFamily.Serif, modifier = Modifier.fillMaxWidth())
                    }
                    if (companion != null) {
                        vm.verse(hit.chapter, hit.verse, hit.bookCode, companion)?.let { other ->
                            DirectionalText(companion.isRightToLeft) {
                                Text(other.text, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            }
        }
    }
}

// MARK: Onglet « Récits communs »

@Composable
fun ParallelsScreen(vm: BibleViewModel, nav: Navigator) {
    var filter by remember { mutableStateOf("") }
    val folded = fold(filter.trim())
    val list = if (folded.isEmpty()) vm.parallels else vm.parallels.filter { fold(it.theme).contains(folded) }

    AppScaffold(title = "Récits communs", actions = { InfoButton { nav.push(Route.Intro) } }) { padding ->
        LazyColumn(contentPadding = padding.withMargins(horizontal = 0)) {
            item {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Muted("Des textes d'époques différentes qui partagent des personnages et des récits.")
                    OutlinedTextField(
                        value = filter,
                        onValueChange = { filter = it },
                        label = { Text("Filtrer les thèmes") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            items(list, key = { it.id }) { parallel ->
                ListItem(
                    headlineContent = { Text(parallel.theme) },
                    supportingContent = { Text(summary(vm, parallel)) },
                    leadingContent = { Icon(kindIcon(parallel.kind), contentDescription = parallel.kind.label) },
                    modifier = Modifier.clickable { nav.push(Route.ParallelDetail(parallel)) },
                )
            }
            item {
                Column(Modifier.padding(16.dp)) {
                    Muted("Rapprochements proposés à titre d'étude. Chaque tradition lit et interprète ces textes à sa manière.")
                }
                HorizontalDivider()
                ListItem(
                    headlineContent = { Text("Sources et licences des textes") },
                    modifier = Modifier.clickable { nav.push(Route.Sources) },
                )
            }
        }
    }
}

private fun summary(vm: BibleViewModel, parallel: Parallel): String = listOfNotNull(
    parallel.bible.firstOrNull()?.let { vm.reference(it, Corpus.BIBLE) },
    parallel.quran.firstOrNull()?.let { "Coran ${it.numbers}" },
).joinToString(" · ")

@Composable
fun ParallelDetailScreen(vm: BibleViewModel, nav: Navigator, actions: AppActions, parallel: Parallel) {
    val torah = vm.translationsOf(Corpus.TORAH)
    val quran = vm.translationsOf(Corpus.QURAN)

    AppScaffold(title = parallel.theme, onBack = { nav.pop() }) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ParallelHeader(parallel)
            ContextBox(writings = TextContext.writings(parallel, torah.isNotEmpty(), quran.isNotEmpty()))

            vm.currentTranslation?.let { current ->
                SectionTitle("Bible")
                parallel.bible.forEach { passage ->
                    PassageCard(vm, passage, Corpus.BIBLE, listOf(current))
                    TextButton(onClick = {
                        vm.goTo(passage.bookCode, passage.c1, passage.v1)
                        actions.openReader()
                    }) { Text("Lire dans la Bible") }
                }
            }
            if (torah.isNotEmpty() && parallel.torahPassages.isNotEmpty()) {
                SectionTitle("Torah")
                parallel.torahPassages.forEach { PassageCard(vm, it, Corpus.TORAH, torah) }
            }
            if (quran.isNotEmpty() && parallel.quran.isNotEmpty()) {
                SectionTitle("Coran")
                parallel.quran.forEach { PassageCard(vm, it, Corpus.QURAN, quran) }
            }
        }
    }
}

@Composable
fun IntroScreen(nav: Navigator) {
    AppScaffold(
        title = "Récits en commun",
        onBack = { nav.pop() },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Button(onClick = { nav.pop() }, modifier = Modifier.fillMaxWidth().padding(16.dp)) { Text("J'ai compris") }
            }
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("La Bible, la Torah et le Coran sont des textes d'origines et d'époques différentes. Ils partagent pourtant de nombreux personnages et récits : Adam, Noé, Abraham, Joseph, Moïse, Marie, Jésus…")
            IntroSection(
                "Ce que fait l'app", Icons.Filled.CheckCircle, Color(0xFF1D5FB4),
                listOf(
                    "Elle rapproche des passages qui parlent du même personnage ou du même récit.",
                    "La Torah correspond aux cinq premiers livres de la Bible (Genèse à Deutéronome) : pour ces livres, l'app montre le même passage en hébreu et dans sa traduction anglaise de référence pour les lecteurs juifs (JPS 1917).",
                    "Chaque thème indique l'époque racontée et l'époque où chaque texte a été mis par écrit.",
                ),
            )
            IntroSection(
                "Ce qu'elle ne prétend pas faire", Icons.Filled.Cancel, Color(0xFFB25000),
                listOf(
                    "Affirmer que ces textes disent la même chose : les récits diffèrent souvent, et l'app le signale (« Divergence »).",
                    "Établir une chronologie commune : le Coran ne suit pas l'ordre des récits bibliques, et les textes ont été écrits à des siècles d'écart.",
                    "Trancher entre les traditions : chacune lit et interprète ces textes à sa manière.",
                ),
            )
            Muted("Les dates de rédaction sont des estimations d'historiens ; la tradition de chaque religion est indiquée quand elle diffère.")
        }
    }
}

@Composable
private fun IntroSection(title: String, icon: ImageVector, tint: Color, points: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        points.forEach { point ->
            Row(verticalAlignment = Alignment.Top) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(point, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** Mentions des sources, requises notamment par la licence du texte coranique Tanzil. */
@Composable
fun SourcesScreen(vm: BibleViewModel, nav: Navigator) {
    val uriHandler = LocalUriHandler.current
    AppScaffold(title = "Sources et licences", onBack = { nav.pop() }) { padding ->
        LazyColumn(contentPadding = padding.withMargins(horizontal = 0)) {
            Corpus.entries.forEach { corpus ->
                val list = vm.translationsOf(corpus)
                if (list.isNotEmpty()) {
                    item(key = corpus.name) { SectionHeader(corpus.title) }
                    items(list, key = { it.id }) { t ->
                        ListItem(
                            headlineContent = { Text(t.name, fontWeight = FontWeight.Bold) },
                            supportingContent = {
                                Column {
                                    if (t.tradition.isNotEmpty()) Text(t.tradition)
                                    Text(t.license, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            },
                        )
                    }
                }
            }
            item {
                SectionHeader("Liens")
                ListItem(headlineContent = { Text("eBible.org") }, modifier = Modifier.clickable { uriHandler.openUri("https://ebible.org") })
                ListItem(headlineContent = { Text("Tanzil Project — tanzil.net") }, modifier = Modifier.clickable { uriHandler.openUri("https://tanzil.net") })
            }
        }
    }
}

// MARK: Composants

/** Un passage affiché dans une ou plusieurs traductions (ex. Coran en arabe + anglais). */
@Composable
fun PassageCard(vm: BibleViewModel, passage: Passage, corpus: Corpus, translations: List<Translation>, collapseAfter: Int = 8) {
    var expanded by remember(passage) { mutableStateOf(false) }
    val blocks = remember(passage, translations, vm.translationId) { translations.map { it to vm.textOf(passage, it) } }
    val isLong = blocks.any { it.second.size > collapseAfter }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(vm.reference(passage, corpus), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            blocks.forEach { (translation, verses) ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (translations.size > 1) {
                        Text(translation.name, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (verses.isEmpty()) {
                        Muted("Texte non disponible dans cette traduction.")
                    } else {
                        val shown = if (expanded || !isLong) verses else verses.take(3)
                        val size = vm.fontSize * 0.9f
                        DirectionalText(translation.isRightToLeft) {
                            Text(
                                verseText(shown, if (translation.isRightToLeft) size * 1.15f else size, MaterialTheme.colorScheme.onSurfaceVariant, serif = !translation.isRightToLeft),
                                lineHeight = (size * 1.6f).sp,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
            if (isLong) {
                TextButton(onClick = { expanded = !expanded }) {
                    Text(if (expanded) "Réduire" else "Afficher tout le passage")
                }
            }
        }
    }
}

/** Affiche son contenu de droite à gauche pour l'hébreu et l'arabe. */
@Composable
fun DirectionalText(rightToLeft: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalLayoutDirection provides if (rightToLeft) LayoutDirection.Rtl else LayoutDirection.Ltr,
        content = content,
    )
}

/** En-tête d'un thème : titre, nature du rapprochement, note, époque racontée. */
@Composable
fun ParallelHeader(parallel: Parallel) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(parallel.theme, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Surface(color = kindColor(parallel.kind).copy(alpha = 0.14f), shape = RoundedCornerShape(50)) {
            Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(kindIcon(parallel.kind), contentDescription = null, tint = kindColor(parallel.kind), modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(parallel.kind.label, style = MaterialTheme.typography.labelMedium, color = kindColor(parallel.kind))
            }
        }
        if (parallel.note.isNotEmpty()) {
            Text(parallel.note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (parallel.period.isNotEmpty()) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(Icons.Filled.HourglassEmpty, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(6.dp))
                Text(parallel.period, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Encadré « Contexte » : époque(s) de mise par écrit des textes affichés. */
@Composable
fun ContextBox(writings: List<String>) {
    if (writings.isEmpty()) return
    Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Contexte · Mise par écrit", style = MaterialTheme.typography.labelLarge)
            }
            writings.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
fun InfoButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(Icons.Outlined.Info, contentDescription = "À propos des récits en commun") }
}

@Composable
fun SectionTitle(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
}

@Composable
fun Muted(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
