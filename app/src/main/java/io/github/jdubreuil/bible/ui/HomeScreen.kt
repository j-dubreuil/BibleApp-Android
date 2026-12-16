package io.github.jdubreuil.bible.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jdubreuil.bible.AppTab
import io.github.jdubreuil.bible.BibleViewModel
import io.github.jdubreuil.bible.parallelOfDay
import io.github.jdubreuil.bible.verseOfDay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Page d'accueil : verset du jour, reprise de la lecture, recherche, récit commun du jour, découvertes. */
@Composable
fun HomeScreen(vm: BibleViewModel, nav: Navigator, actions: AppActions) {
    AppScaffold(title = "Bible") { padding ->
        Column(
            Modifier
                .padding(top = padding.calculateTopPadding())
                .verticalScroll(rememberScrollState()),
        ) {
            DailyVerseBand(vm, actions)
            Column(
                Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                ResumeCard(vm, actions, Modifier.offset(y = (-16).dp))
                HomeSearch(vm)
                SharedStoryOfDay(vm, nav)
                Discover(vm, nav)
                TextButton(
                    onClick = { nav.push(Route.Sources) },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) { Text("Sources et licences des textes", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}

@Composable
private fun DailyVerseBand(vm: BibleViewModel, actions: AppActions) {
    val colors = BibleTheme.colors
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val verse = vm.verseOfDay()
    val today = LocalDate.now()
        .format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH))
        .replaceFirstChar { it.uppercase() }

    Column(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(colors.lapis, colors.lapisDeep)))
            .padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            today, color = colors.goldLight, fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontSize = 19.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        if (verse == null) {
            Text("Aucun verset disponible dans cette traduction.", color = colors.onLapis)
            return@Column
        }
        Text(
            textWithInitial(verse.text, 23f, colors.goldLight),
            color = colors.onLapis, fontFamily = FontFamily.Serif, lineHeight = 33.sp,
        )
        Row(verticalAlignment = Alignment.Bottom) {
            Text(verse.reference, color = colors.goldLight, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
            Spacer(Modifier.width(6.dp))
            Text(vm.currentTranslation?.name.orEmpty(), color = colors.onLapis.copy(alpha = 0.7f), fontSize = 13.sp)
        }
        val quote = "« ${verse.text} » — ${verse.reference} (${vm.translationId})"
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = {
                    vm.goTo(verse.bookCode, verse.chapter, verse.verse)
                    actions.openReader()
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.gold, contentColor = Color(0xFF1B1608)),
            ) { Text("Lire le chapitre", fontWeight = FontWeight.SemiBold) }
            IconButton(onClick = { clipboard.setText(AnnotatedString(quote)) }) {
                Icon(Icons.Filled.ContentCopy, contentDescription = "Copier le verset", tint = colors.goldLight)
            }
            IconButton(onClick = {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, quote)
                }
                context.startActivity(Intent.createChooser(intent, null))
            }) {
                Icon(Icons.Filled.Share, contentDescription = "Partager le verset", tint = colors.goldLight)
            }
        }
    }
}

@Composable
private fun ResumeCard(vm: BibleViewModel, actions: AppActions, modifier: Modifier) {
    val colors = BibleTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .shadow(10.dp, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .background(colors.vellum)
            .clickable { actions.openReader() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(colors.lapis),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, tint = colors.goldLight) }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text("Reprendre la lecture", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(vm.title, color = colors.accent, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, fontSize = 21.sp)
            Text(vm.currentTranslation?.name.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
    }
}

@Composable
private fun HomeSearch(vm: BibleViewModel) {
    val colors = BibleTheme.colors
    var query by rememberSaveable { mutableStateOf("") }
    val submit = {
        if (query.isNotBlank()) {
            vm.pendingSearch = query.trim()
            vm.selectedTab = AppTab.SEARCH
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeading("Chercher dans la Bible")
        TextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Un mot, ou \"une expression\"") },
            singleLine = true,
            trailingIcon = {
                IconButton(onClick = submit) { Icon(Icons.Filled.Search, contentDescription = "Rechercher", tint = colors.accent) }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { submit() }),
            shape = RoundedCornerShape(28.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = colors.vellum, unfocusedContainerColor = colors.vellum,
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(28.dp)),
        )
    }
}

@Composable
private fun SharedStoryOfDay(vm: BibleViewModel, nav: Navigator) {
    val colors = BibleTheme.colors
    val parallel = vm.parallelOfDay() ?: return
    val kindColor = colors.kind(parallel.kind)
    val sources = buildList {
        if (parallel.bible.isNotEmpty()) add("Bible")
        if (parallel.torahPassages.isNotEmpty()) add("Torah")
        if (parallel.quran.isNotEmpty()) add("Coran")
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeading("Récit commun du jour")
        Row(
            Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.vellum)
                .clickable { nav.push(Route.ParallelDetail(parallel)) },
        ) {
            Box(Modifier.width(4.dp).fillMaxHeight().background(kindColor))
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(parallel.theme, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, fontSize = 22.sp)
                if (parallel.period.isNotEmpty()) {
                    Text(
                        parallel.period, fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(parallel.kind.label, color = kindColor, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    sources.forEach {
                        Text(
                            it, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.clip(CircleShape).background(colors.mist).padding(horizontal = 7.dp),
                        )
                    }
                }
            }
        }
        TextButton(onClick = { vm.selectedTab = AppTab.SHARED }) {
            Text("Voir les ${vm.parallels.size} récits communs", color = colors.accent)
        }
    }
}

@Composable
private fun Discover(vm: BibleViewModel, nav: Navigator) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeading("Découvrir")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
            DiscoverCard(
                Icons.Filled.AccountBalance, "Traditions chrétiennes",
                "${vm.traditions?.traditions?.size ?: 0} courants présentés de la même façon",
                Modifier.weight(1f),
            ) { vm.selectedTab = AppTab.TRADITIONS }
            DiscoverCard(
                Icons.Filled.DateRange, "Frise chronologique", "Christianisme, judaïsme et islam : textes et séparations",
                Modifier.weight(1f),
            ) { nav.push(Route.Timeline) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
            DiscoverCard(
                Icons.AutoMirrored.Filled.LibraryBooks, "66, 73 ou 81 livres ?", "Pourquoi les Bibles diffèrent",
                Modifier.weight(1f),
            ) { nav.push(Route.Canon) }
            DiscoverCard(
                Icons.Filled.Info, "Bible, Torah et Coran", "Ce que l'app rapproche, et ce qu'elle ne prétend pas faire",
                Modifier.weight(1f),
            ) { nav.push(Route.Intro) }
        }
    }
}

@Composable
private fun DiscoverCard(icon: ImageVector, title: String, detail: String, modifier: Modifier, onClick: () -> Unit) {
    val colors = BibleTheme.colors
    Column(
        modifier
            .fillMaxHeight()
            .heightIn(min = 132.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.vellum)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, contentDescription = null, tint = colors.gold, modifier = Modifier.padding(bottom = 4.dp))
        Text(title, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
        Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun SectionHeading(text: String) {
    Text(
        text, color = BibleTheme.colors.rubric, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp, modifier = Modifier.padding(horizontal = 4.dp),
    )
}
