package app.moyalenta.core.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.moyalenta.R
import app.moyalenta.channels.ui.ChannelsRoute
import app.moyalenta.core.designsystem.AppIcon
import app.moyalenta.core.designsystem.Spacing
import app.moyalenta.feed.ui.FeedRoute
import app.moyalenta.history.ui.HistoryRoute
import app.moyalenta.onboarding.ui.ConnectRoute
import app.moyalenta.settings.ui.SettingsRoute
import kotlinx.serialization.Serializable

sealed interface Destination {
    @Serializable
    data object Feed : Destination

    @Serializable
    data object Channels : Destination

    @Serializable
    data object History : Destination

    @Serializable
    data object Settings : Destination

    @Serializable
    data object Account : Destination
}

private enum class Tab(val route: Destination, @param:StringRes val title: Int, @param:DrawableRes val icon: Int) {
    FEED(Destination.Feed, R.string.tab_feed, R.drawable.ic_feed),
    CHANNELS(Destination.Channels, R.string.tab_channels, R.drawable.ic_channels),
    HISTORY(Destination.History, R.string.tab_history, R.drawable.ic_history),
    SETTINGS(Destination.Settings, R.string.tab_settings, R.drawable.ic_settings),
}

@Composable
fun AppNavigation(navController: NavHostController = rememberNavController()) {
    val entry by navController.currentBackStackEntryAsState()
    val selected = Tab.entries.find { entry?.destination?.hasRoute(it.route::class) == true }
    Scaffold(bottomBar = { if (selected != null) TabBar(selected) { navController.openTab(it.route) } }) { insets ->
        NavHost(
            navController = navController,
            startDestination = Destination.Feed,
            modifier = Modifier.padding(insets).consumeWindowInsets(insets).imePadding(),
            enterTransition = { fadeIn(tween(FADE_MS)) },
            exitTransition = { fadeOut(tween(FADE_MS)) },
        ) {
            composable<Destination.Feed> { FeedRoute(onSettings = { navController.navigate(Destination.Account) }) }
            composable<Destination.Channels> { ChannelsRoute(onShowFeed = { navController.openTab(Destination.Feed) }) }
            composable<Destination.History> { HistoryRoute() }
            composable<Destination.Settings> {
                SettingsRoute(onAccount = { navController.navigate(Destination.Account) })
            }
            composable<Destination.Account> { ConnectRoute(onBack = { navController.popBackStack() }) }
        }
    }
}

private const val FADE_MS = 160

private fun NavHostController.openTab(route: Destination) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
private fun TabBar(selected: Tab, onSelect: (Tab) -> Unit) {
    Column(Modifier.background(MaterialTheme.colorScheme.background)) {
        HorizontalDivider()
        Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).selectableGroup()) {
            Tab.entries.forEach { tab -> TabItem(tab, tab == selected, { onSelect(tab) }, Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun TabItem(tab: Tab, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val tint by animateColorAsState(if (selected) colors.onSurface else colors.onSurfaceVariant, label = "tab")
    val marker by animateColorAsState(if (selected) colors.tertiary else colors.background, label = "marker")
    Column(
        modifier = modifier.selectable(selected = selected, role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Box(Modifier.fillMaxWidth().padding(horizontal = Spacing.l).height(3.dp).background(marker))
        AppIcon(tab.icon, Modifier.padding(top = Spacing.s), size = 24.dp, tint = tint)
        Text(
            stringResource(tab.title),
            style = MaterialTheme.typography.labelMedium,
            color = tint,
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 12.sp),
            modifier = Modifier.padding(bottom = Spacing.s),
        )
    }
}
