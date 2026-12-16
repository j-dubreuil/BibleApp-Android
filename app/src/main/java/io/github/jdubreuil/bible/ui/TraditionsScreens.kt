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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.automirrored.filled.CallMerge
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.jdubreuil.bible.BibleViewModel
import io.github.jdubreuil.bible.data.TimelineEvent
import androidx.compose.foundation.background
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import io.github.jdubreuil.bible.data.TimelineFilter
import io.github.jdubreuil.bible.data.filter
import io.github.jdubreuil.bible.data.Tradition
import io.github.jdubreuil.bible.data.TraditionDebate

// MARK: Onglet « Traditions »

@Composable
fun TraditionsScreen(vm: BibleViewModel, nav: Navigator) {
    val data = vm.traditions
    AppScaffold(title = "Traditions chrétiennes") { padding ->
        if (data == null) {
            CenterMessage("Fiches indisponibles", "Le fichier traditions.json est absent de l'app.")
            return@AppScaffold
        }
        LazyColumn(contentPadding = padding.withMargins(horizontal = 0)) {
            item {
                SectionHeader("Repères")
                ListItem(
                    headlineContent = { Text("Frise chronologique") },
                    leadingContent = { Icon(Icons.Filled.DateRange, contentDescription = null) },
                    modifier = Modifier.clickable { nav.push(Route.Timeline) },
                )
                ListItem(
                    headlineContent = { Text("Pourquoi certaines Bibles ont plus de livres ?") },
                    leadingContent = { Icon(Icons.AutoMirrored.Filled.LibraryBooks, contentDescription = null) },
                    modifier = Modifier.clickable { nav.push(Route.Canon) },
                )
            }
            data.categories.forEach { category ->
                item(key = category.id) {
                    SectionHeader(category.title)
                    Text(
                        category.intro,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
                items(data.traditionsIn(category), key = { it.id }) { tradition ->
                    ListItem(
                        headlineContent = { Text(tradition.name) },
                        supportingContent = { Text(tradition.presence.figure) },
                        modifier = Modifier.clickable { nav.push(Route.TraditionDetail(tradition.id)) },
                    )
                }
            }
            item {
                HorizontalDivider(Modifier.padding(top = 8.dp))
                Text(
                    "Chaque courant est décrit comme il se présente lui-même, sur le même modèle et sans classement. Les chiffres sont ceux des sources indiquées, à la date indiquée.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
    }
}

// MARK: Fiche

@Composable
fun TraditionDetailScreen(vm: BibleViewModel, nav: Navigator, actions: AppActions, id: String) {
    val tradition: Tradition? = vm.traditions?.tradition(id)
    AppScaffold(title = tradition?.name.orEmpty(), onBack = { nav.pop() }) { padding ->
        if (tradition == null) {
            CenterMessage("Fiche introuvable", id)
            return@AppScaffold
        }
        val linked = tradition.translationIds.mapNotNull { tid -> vm.bibleTranslations.firstOrNull { it.id == tid } }

        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text(tradition.short, style = MaterialTheme.typography.titleMedium)
            tradition.debate?.let { DebateBox(it) }

            InfoBlock("Origine", Icons.Filled.History) { Text(tradition.origin) }
            InfoBlock("Organisation", Icons.Filled.Groups) { Text(tradition.organization) }
            InfoBlock("La Bible", Icons.Filled.Book) {
                Text(tradition.bible.books, fontWeight = FontWeight.Bold)
                Text(tradition.bible.canon)
                Bullets(tradition.bible.translations)
            }
            InfoBlock("Pratiques", Icons.Filled.VolunteerActivism) { Bullets(tradition.practices) }
            InfoBlock("Points distinctifs", Icons.Filled.Star) { Bullets(tradition.distinctives) }

            if (tradition.inApp.isNotEmpty() || linked.isNotEmpty()) {
                InfoBlock("Dans l'app", Icons.Filled.PhoneAndroid) {
                    if (tradition.inApp.isNotEmpty()) Text(tradition.inApp)
                    linked.forEach { translation ->
                        TextButton(onClick = {
                            vm.selectTranslation(translation.id)
                            actions.openReader()
                        }) { Text("Lire dans : ${translation.name}") }
                    }
                }
            }

            InfoBlock("Présence aujourd'hui", Icons.Filled.Public) {
                Text(tradition.presence.figure)
                Text(
                    "Source : ${tradition.presence.source} (${tradition.presence.year})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Les deux points de vue, pour les groupes dont l'appartenance au christianisme est débattue. */
@Composable
private fun DebateBox(debate: TraditionDebate) {
    Surface(color = Color(0x1AFF9800), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Info, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Appartenance au christianisme débattue", style = MaterialTheme.typography.titleSmall)
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Comment ils se présentent", style = MaterialTheme.typography.labelLarge)
                Text(debate.selfDescription, style = MaterialTheme.typography.bodyMedium)
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Pourquoi la plupart des Églises ne les reconnaissent pas comme chrétiens", style = MaterialTheme.typography.labelLarge)
                Text(debate.others, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun InfoBlock(title: String, icon: ImageVector, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        content()
    }
}

@Composable
private fun Bullets(items: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items.forEach { item ->
            Row {
                Text("•  ")
                Text(item)
            }
        }
    }
}

// MARK: Frise

@Composable
fun TimelineScreen(vm: BibleViewModel, nav: Navigator) {
    val data = vm.traditions
    AppScaffold(title = "Frise chronologique", onBack = { nav.pop() }) { padding ->
        if (data == null) return@AppScaffold
        var filter by rememberSaveable { mutableStateOf(TimelineFilter.ALL) }
        val events = if (filter == TimelineFilter.ALL) data.timeline else data.timeline.filter { it.filter == filter }
        LazyColumn(contentPadding = padding.withMargins(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            item(key = "filtre") {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    TimelineFilter.entries.forEachIndexed { index, option ->
                        SegmentedButton(
                            selected = filter == option,
                            onClick = { filter = option },
                            shape = SegmentedButtonDefaults.itemShape(index, TimelineFilter.entries.size),
                            icon = {},
                        ) { Text(option.label, maxLines = 1, style = MaterialTheme.typography.labelSmall) }
                    }
                }
            }
            items(events, key = { "${it.year}-${it.title}" }) { event ->
                Row(verticalAlignment = Alignment.Top) {
                    Text(
                        // « J.-C. » ne doit pas être coupé au trait d'union
                        event.label.replace("J.-C.", "J.\u2011C."),
                        style = MaterialTheme.typography.titleSmall,
                        color = BibleTheme.colors.rubric,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(86.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Icon(eventIcon(event), contentDescription = null, tint = BibleTheme.colors.gold, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (event.filter != TimelineFilter.CHRISTIANITY) {
                            Text(
                                event.filter.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(BibleTheme.colors.mist)
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                        Text(event.title, style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold)
                        Text(event.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (event.traditions.isNotEmpty()) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                event.traditions.forEach { tid ->
                                    data.tradition(tid)?.let { tradition ->
                                        AssistChip(
                                            onClick = { nav.push(Route.TraditionDetail(tid)) },
                                            label = { Text(tradition.name) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun eventIcon(event: TimelineEvent): ImageVector = when (event.kind) {
    "separation" -> Icons.AutoMirrored.Filled.CallSplit
    "concile" -> Icons.Filled.Groups
    "rapprochement" -> Icons.AutoMirrored.Filled.CallMerge
    "texte" -> Icons.AutoMirrored.Filled.MenuBook
    "evenement" -> Icons.Filled.Flag
    else -> Icons.Filled.AutoAwesome
}

// MARK: Canons

/** Pourquoi les Bibles n'ont pas toutes le même nombre de livres, ni la même numérotation des Psaumes. */
@Composable
fun CanonScreen(nav: Navigator) {
    AppScaffold(title = "Les canons de la Bible", onBack = { nav.pop() }) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Les chrétiens s'accordent sur les 27 livres du Nouveau Testament. Ils diffèrent sur l'Ancien Testament, selon qu'ils suivent la Bible hébraïque ou la Bible grecque (la Septante), qui contient quelques livres de plus.")

            SectionTitle("Le nombre de livres")
            CanonRow("Protestants : 66 livres", "L'Ancien Testament reprend le contenu de la Bible hébraïque. Les livres en plus de la Bible grecque sont appelés « apocryphes » : Luther les plaçait à part, et les anglicans les lisent pour l'exemple de vie, sans en tirer de doctrine.")
            CanonRow("Catholiques : 73 livres", "S'y ajoutent les livres « deutérocanoniques » : Tobie, Judith, 1 et 2 Maccabées, Sagesse, Siracide, Baruch, et des passages grecs d'Esther et de Daniel. Liste fixée au concile de Trente en 1546.")
            CanonRow("Orthodoxes : un peu plus", "En plus des livres catholiques : 3 Esdras, 3 Maccabées, la Prière de Manassé et le Psaume 151, selon les Églises.")
            CanonRow("Église éthiopienne : 81 livres", "Le canon le plus large, avec notamment le Livre d'Hénoch et le Livre des Jubilés.")

            SectionTitle("Dans l'app")
            Text("La Vulgate contient les livres deutérocanoniques, et en appendice la Prière de Manassé et deux livres d'Esdras. La Louis Segond n'en contient aucun. Selon l'édition téléchargée, la World English Bible peut les inclure. Dans la liste des livres, ils portent la mention « Deutérocanonique ».")

            SectionTitle("La numérotation des Psaumes")
            Text("La Bible grecque, la Vulgate et la liturgie orthodoxe regroupent certains psaumes autrement que la Bible hébraïque. Du Psaume 10 au Psaume 147, le numéro grec est en général inférieur d'un au numéro hébreu.")
            CanonRow("Exemple", "« Le Seigneur est mon berger » : Psaume 22 dans la Vulgate, Psaume 23 dans la Louis Segond.")
            CanonRow("Regroupements", "Le Psaume 9 grec réunit les Psaumes 9 et 10 hébreux, et le Psaume 113 grec les Psaumes 114 et 115. À l'inverse, le Psaume 116 hébreu est partagé en deux (114 et 115 grecs), comme le Psaume 147 (146 et 147 grecs).")
            Muted("Dans le lecteur, chaque psaume concerné indique son numéro dans l'autre numérotation.")
        }
    }
}

@Composable
private fun CanonRow(title: String, text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}
