package com.elianiva.jisholens.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.elianiva.jisholens.ui.components.MonoLabel
import com.elianiva.jisholens.ui.components.pressScale
import com.elianiva.jisholens.ui.theme.palette
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.elianiva.jisholens.data.AppContainer
import com.elianiva.jisholens.ui.components.ComponentDownloadPill
import com.elianiva.jisholens.ui.screens.DictionariesScreen
import com.elianiva.jisholens.ui.screens.KanjiScreen
import com.elianiva.jisholens.ui.screens.OnboardingScreen
import com.elianiva.jisholens.ui.screens.ReaderScreen
import com.elianiva.jisholens.ui.screens.ScanHomeScreen
import com.elianiva.jisholens.ui.screens.ScanScreen
import com.elianiva.jisholens.ui.screens.SearchScreen
import com.elianiva.jisholens.ui.screens.SettingsScreen
import com.elianiva.jisholens.ui.theme.JishoLensTheme

/** The four tabs, numbered 01 to 04 in the bar. The app opens on Scan, the home screen. */
enum class TopLevel(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
    val route: Any,
) {
    Lookup("Look up", Icons.Outlined.Search, Icons.Rounded.Search, SearchRoute()),
    Scan("Scan", Icons.Outlined.CameraAlt, Icons.Rounded.CameraAlt, ScanHomeRoute),
    Read("Read", Icons.AutoMirrored.Outlined.MenuBook, Icons.AutoMirrored.Rounded.MenuBook, ReaderRoute),
    Settings("Settings", Icons.Outlined.Settings, Icons.Rounded.Settings, SettingsRoute),
}

private fun NavDestination?.topLevel(): TopLevel? = when {
    this == null -> null
    hasRoute<SearchRoute>() -> TopLevel.Lookup
    hasRoute<ScanHomeRoute>() -> TopLevel.Scan
    hasRoute<ReaderRoute>() -> TopLevel.Read
    hasRoute<SettingsRoute>() -> TopLevel.Settings
    else -> null
}

private const val EXPANDED_BREAKPOINT_DP = 840

@Composable
fun AppRoot(
    container: AppContainer,
    pendingScanPath: String?,
    onScanConsumed: () -> Unit = {},
) {
    val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)
    val dictionaries by container.dictionaries.collectAsStateWithLifecycle()
    val components by container.components.statuses.collectAsStateWithLifecycle()
    val headwordTypeface by container.headwordFont.typeface.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        container.refreshDictionaries()
    }

    val loaded = settings
    if (loaded == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            LoadingIndicator()
        }
        return
    }

    JishoLensTheme(
        darkTheme = loaded.theme.isDark(isSystemInDarkTheme()),
        dynamicColor = loaded.dynamicColor,
        headwordTypeface = headwordTypeface,
    ) {
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val current = backStackEntry?.destination.topLevel()
        val widthDp = LocalConfiguration.current.screenWidthDp
        val wide = widthDp >= EXPANDED_BREAKPOINT_DP

        LaunchedEffect(pendingScanPath) {
            pendingScanPath?.let {
                navController.navigate(ScanRoute(it))
                onScanConsumed()
            }
        }

        val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
        val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
        val slide = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()

        // Tabs cross-fade with a small scale, as siblings. Pushed screens slide over the top.
        fun AnimatedContentTransitionScope<NavBackStackEntry>.enter(): EnterTransition =
            if (targetState.destination.topLevel() != null) {
                fadeIn(effects) + scaleIn(spatial, initialScale = 0.94f)
            } else {
                slideInHorizontally(slide) { it / 4 } + fadeIn(effects)
            }

        fun AnimatedContentTransitionScope<NavBackStackEntry>.exit(): ExitTransition =
            if (targetState.destination.topLevel() != null && initialState.destination.topLevel() != null) {
                fadeOut(effects)
            } else {
                fadeOut(effects) + scaleOut(spatial, targetScale = 0.96f)
            }

        fun AnimatedContentTransitionScope<NavBackStackEntry>.popExit(): ExitTransition =
            slideOutHorizontally(slide) { it / 4 } + fadeOut(effects)

        val barVisible = current != null
        Scaffold(
            bottomBar = {
                if (barVisible && !wide) {
                    NumberedNavigationBar(current = current, onOpen = navController::openTopLevel)
                }
            },
            contentWindowInsets = WindowInsets(0),
        ) { padding ->
            Row(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
                if (barVisible && wide) {
                    WideNavigationRail {
                        TopLevel.entries.forEach { item ->
                            WideNavigationRailItem(
                                selected = current == item,
                                onClick = { navController.openTopLevel(item) },
                                icon = {
                                    Icon(
                                        imageVector = if (current == item) item.selectedIcon else item.icon,
                                        contentDescription = null,
                                    )
                                },
                                label = { Text(item.label) },
                                railExpanded = false,
                            )
                        }
                    }
                }
                Box(Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = if (!loaded.onboardingComplete && dictionaries.isEmpty()) {
                            OnboardingRoute
                        } else {
                            ScanHomeRoute
                        },
                        modifier = Modifier.fillMaxSize(),
                        enterTransition = { enter() },
                        exitTransition = { exit() },
                        popEnterTransition = { fadeIn(effects) + scaleIn(spatial, initialScale = 0.96f) },
                        popExitTransition = { popExit() },
                    ) {
                        composable<SearchRoute> { entry ->
                            val route = entry.toRoute<SearchRoute>()
                            SearchScreen(
                                container = container,
                                onOpenDictionaries = { navController.navigate(DictionariesRoute) },
                                initialQuery = route.query,
                                onOpenKanji = { kanji -> navController.navigate(KanjiRoute(kanji.toString())) },
                            )
                        }
                        composable<ScanHomeRoute> {
                            ScanHomeScreen(
                                container = container,
                                onScan = { path -> navController.navigate(ScanRoute(path)) },
                                onOpenDictionaries = { navController.navigate(DictionariesRoute) },
                                onOpenWord = { word -> navController.navigate(SearchRoute(word)) },
                            )
                        }
                        composable<ReaderRoute> {
                            ReaderScreen(
                                container = container,
                                onOpenKanji = { kanji -> navController.navigate(KanjiRoute(kanji.toString())) },
                            )
                        }
                        composable<KanjiRoute> { entry ->
                            val route = entry.toRoute<KanjiRoute>()
                            KanjiScreen(
                                container = container,
                                character = route.character,
                                onBack = { navController.popBackStack() },
                                onOpenWord = { word -> navController.navigate(SearchRoute(word)) },
                                onOpenKanji = { kanji -> navController.navigate(KanjiRoute(kanji.toString())) },
                            )
                        }
                        composable<SettingsRoute> {
                            SettingsScreen(
                                container = container,
                                onOpenDictionaries = { navController.navigate(DictionariesRoute) },
                            )
                        }
                        composable<DictionariesRoute> {
                            DictionariesScreen(
                                container = container,
                                onBack = { navController.popBackStack() },
                            )
                        }
                        composable<OnboardingRoute> {
                            OnboardingScreen(
                                container = container,
                                onDone = {
                                    navController.navigate(ScanHomeRoute) {
                                        popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
                                        launchSingleTop = true
                                    }
                                },
                            )
                        }
                        composable<ScanRoute> { entry ->
                            val route = entry.toRoute<ScanRoute>()
                            ScanScreen(
                                container = container,
                                imagePath = route.imagePath,
                                onBack = { navController.popBackStack() },
                                onOpenKanji = { kanji -> navController.navigate(KanjiRoute(kanji.toString())) },
                            )
                        }
                    }
                    // The scan reader, the file reader, and the kanji detail are full-screen
                    // views with their own bottom content, so they keep the downloads to themselves.
                    val fullScreen = backStackEntry?.destination?.let { destination ->
                        destination.hasRoute<ScanRoute>() ||
                            destination.hasRoute<ReaderRoute>() ||
                            destination.hasRoute<KanjiRoute>()
                    } == true
                    if (!fullScreen) {
                        ComponentDownloadPill(
                            statuses = components,
                            onRetry = container.components::retry,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .then(if (barVisible && !wide) Modifier else Modifier.navigationBarsPadding())
                                .padding(16.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun NavHostController.openTopLevel(item: TopLevel) {
    navigate(item.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/**
 * The bottom bar: each tab is a mono number over its name, and a berry underline springs
 * across to the selected one.
 */
@Composable
private fun NumberedNavigationBar(current: TopLevel?, onOpen: (TopLevel) -> Unit) {
    val haptic = LocalHapticFeedback.current
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
        HorizontalDivider(color = MaterialTheme.palette.faint)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(68.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TopLevel.entries.forEachIndexed { index, item ->
                val selected = current == item
                val source = remember { MutableInteractionSource() }
                val underline by animateFloatAsState(
                    targetValue = if (selected) 1f else 0f,
                    animationSpec = spring(dampingRatio = 0.55f, stiffness = 420f),
                    label = "tab-underline",
                )
                val ink by animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    label = "tab-ink",
                )
                Column(
                    modifier = Modifier
                        .pressScale(source)
                        .clip(RoundedCornerShape(14.dp))
                        .selectable(
                            selected = selected,
                            interactionSource = source,
                            indication = null,
                            role = Role.Tab,
                        ) {
                            if (!selected) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onOpen(item)
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .width(IntrinsicSize.Max),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    MonoLabel("%02d".format(index + 1), color = ink.copy(alpha = 0.7f), modifier = Modifier.clearAndSetSemantics { })
                    Text(item.label, style = MaterialTheme.typography.labelLargeEmphasized, color = ink, maxLines = 1)
                    Box(
                        Modifier
                            .fillMaxWidth(underline.coerceAtLeast(0f))
                            .height(2.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.palette.berry.strong),
                    )
                }
            }
        }
    }
}
