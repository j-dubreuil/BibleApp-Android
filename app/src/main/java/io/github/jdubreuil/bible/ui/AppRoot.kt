@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.jdubreuil.bible.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.jdubreuil.bible.AppTab
import io.github.jdubreuil.bible.BibleViewModel
import io.github.jdubreuil.bible.data.Book
import io.github.jdubreuil.bible.data.CompareRequest
import io.github.jdubreuil.bible.data.Parallel

// MARK: Navigation (une pile d'écrans par onglet)

sealed interface Route {
    data object Home : Route
    data object Reader : Route
    data object Books : Route
    data class Chapters(val book: Book) : Route
    data class Compare(val request: CompareRequest) : Route
    data class ParallelDetail(val parallel: Parallel) : Route
    data object Intro : Route
    data object Canon : Route
    data object Search : Route
    data object Parallels : Route
    data object Sources : Route
    data object Traditions : Route
    data class TraditionDetail(val id: String) : Route
    data object Timeline : Route
}

class Navigator(root: Route) {
    private val stack = mutableStateListOf(root)
    val current: Route get() = stack.last()
    val canPop: Boolean get() = stack.size > 1

    fun push(route: Route) {
        stack.add(route)
    }

    fun pop() {
        if (canPop) stack.removeAt(stack.lastIndex)
    }

    fun popToRoot() {
        while (canPop) stack.removeAt(stack.lastIndex)
    }
}

private fun rootRoute(tab: AppTab): Route = when (tab) {
    AppTab.HOME -> Route.Home
    AppTab.READ -> Route.Reader
    AppTab.SEARCH -> Route.Search
    AppTab.SHARED -> Route.Parallels
    AppTab.TRADITIONS -> Route.Traditions
}

private fun AppTab.icon(): ImageVector = when (this) {
    AppTab.HOME -> Icons.Filled.Home
    AppTab.READ -> Icons.AutoMirrored.Filled.MenuBook
    AppTab.SEARCH -> Icons.Filled.Search
    AppTab.SHARED -> Icons.Filled.SwapHoriz
    AppTab.TRADITIONS -> Icons.Filled.AccountBalance
}

/** Actions communes aux écrans : ouvrir le lecteur depuis n'importe quel onglet. */
class AppActions(val openReader: () -> Unit)

@Composable
fun AppRoot(vm: BibleViewModel) {
    val error = vm.loadError
    if (error != null) {
        CenterMessage(title = "Bible indisponible", message = error)
        return
    }

    val navigators = remember { AppTab.entries.associateWith { Navigator(rootRoute(it)) } }
    val navigator = navigators.getValue(vm.selectedTab)
    val actions = remember {
        AppActions(openReader = {
            navigators.getValue(AppTab.READ).popToRoot()
            vm.selectedTab = AppTab.READ
        })
    }

    BackHandler(enabled = navigator.canPop) { navigator.pop() }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            RouteContent(navigator.current, navigator, vm, actions)
        }
        NavigationBar {
            AppTab.entries.forEach { tab ->
                NavigationBarItem(
                    selected = vm.selectedTab == tab,
                    onClick = {
                        if (vm.selectedTab == tab) navigators.getValue(tab).popToRoot() else vm.selectedTab = tab
                    },
                    icon = { Icon(tab.icon(), contentDescription = null) },
                    label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
            }
        }
    }
}

@Composable
private fun RouteContent(route: Route, nav: Navigator, vm: BibleViewModel, actions: AppActions) {
    when (route) {
        Route.Home -> HomeScreen(vm, nav, actions)
        Route.Reader -> ReaderScreen(vm, nav)
        Route.Books -> BooksScreen(vm, nav)
        is Route.Chapters -> ChaptersScreen(vm, nav, route.book)
        is Route.Compare -> CompareScreen(vm, nav, route.request)
        is Route.ParallelDetail -> ParallelDetailScreen(vm, nav, actions, route.parallel)
        Route.Intro -> IntroScreen(nav)
        Route.Canon -> CanonScreen(nav)
        Route.Search -> SearchScreen(vm, actions)
        Route.Parallels -> ParallelsScreen(vm, nav)
        Route.Sources -> SourcesScreen(vm, nav)
        Route.Traditions -> TraditionsScreen(vm, nav)
        is Route.TraditionDetail -> TraditionDetailScreen(vm, nav, actions, route.id)
        Route.Timeline -> TimelineScreen(vm, nav)
    }
}

// MARK: Composants communs

@Composable
fun AppScaffold(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BibleTheme.colors.lapis,
                    titleContentColor = BibleTheme.colors.onLapis,
                    navigationIconContentColor = BibleTheme.colors.goldLight,
                    actionIconContentColor = BibleTheme.colors.goldLight,
                ),
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                        }
                    }
                },
                actions = actions,
            )
        },
        bottomBar = bottomBar,
        // La barre d'onglets, en dessous, gère déjà le bas de l'écran.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        content = content,
    )
}

@Composable
fun CenterMessage(title: String, message: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 12.dp))
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

/** Marges d'une liste sous une barre de titre. */
fun PaddingValues.withMargins(horizontal: Int = 16, vertical: Int = 12): PaddingValues = PaddingValues(
    start = horizontal.dp,
    end = horizontal.dp,
    top = calculateTopPadding() + vertical.dp,
    bottom = calculateBottomPadding() + vertical.dp,
)
