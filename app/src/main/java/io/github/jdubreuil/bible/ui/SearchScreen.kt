package io.github.jdubreuil.bible.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.jdubreuil.bible.BibleViewModel
import io.github.jdubreuil.bible.data.SearchQuery
import io.github.jdubreuil.bible.data.SearchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun SearchScreen(vm: BibleViewModel, actions: AppActions) {
    var query by remember { mutableStateOf("") }
    var result by remember { mutableStateOf(SearchResult.EMPTY) }

    // Recherche lancée depuis l'accueil.
    LaunchedEffect(vm.pendingSearch) {
        vm.pendingSearch?.let {
            query = it
            vm.pendingSearch = null
        }
    }

    // Recherche au fil de la frappe, avec un léger délai.
    LaunchedEffect(query, vm.translationId) {
        delay(250)
        result = withContext(Dispatchers.IO) { vm.search(query) }
    }
    val terms = SearchQuery.terms(query)

    AppScaffold(title = "Rechercher") { padding ->
        LazyColumn(
            contentPadding = padding.withMargins(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Mot, ou \"expression exacte\"") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                val message = when {
                    query.isBlank() -> "Les accents et majuscules sont ignorés. Mettez des guillemets pour une expression exacte."
                    result.hits.isEmpty() -> "Aucun résultat."
                    result.total > result.hits.size ->
                        "${result.hits.size} premiers résultats sur ${result.total} — ${vm.currentTranslation?.name.orEmpty()}"
                    else -> "${result.total} résultat${if (result.total > 1) "s" else ""} — ${vm.currentTranslation?.name.orEmpty()}"
                }
                Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(result.hits, key = { it.id }) { hit ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clickable {
                            vm.goTo(hit.bookCode, hit.chapter, hit.verse)
                            actions.openReader()
                        }
                        .padding(vertical = 4.dp),
                ) {
                    Text(hit.reference, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Text(highlighted(hit.text, terms), fontFamily = FontFamily.Serif, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

/** Texte avec les mots recherchés en gras et surlignés (sans tenir compte des accents ni de la casse). */
fun highlighted(text: String, terms: List<String>): AnnotatedString {
    val folded = SearchQuery.fold(text)
    return buildAnnotatedString {
        append(text)
        for (term in terms) {
            val needle = SearchQuery.fold(term)
            if (needle.isEmpty()) continue
            var start = folded.indexOf(needle)
            while (start >= 0) {
                addStyle(
                    SpanStyle(fontWeight = FontWeight.Bold, background = Color(0x59FFD54F)),
                    start,
                    start + needle.length,
                )
                start = folded.indexOf(needle, start + needle.length)
            }
        }
    }
}
