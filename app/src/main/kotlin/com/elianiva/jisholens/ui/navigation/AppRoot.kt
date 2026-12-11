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
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.VerticalDivider
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.systemBarsPadding
import com.elianiva.jisholens.ui.theme.JapaneseLocale
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import com.elianiva.jisholens.ui.components.TabGlyph
import com.elianiva.jisholens.ui.components.TabIcon
import com.elianiva.jisholens.ui.components.pressScale
import com.elianiva.jisholens.ui.components.Gaze
import com.elianiva.jisholens.ui.components.LocalGaze
import com.elianiva.jisholens.ui.components.gazeSource
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import com.elianiva.jisholens.ui.components.LocalDecorativeMotion
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import com.elianiva.jisholens.ui.theme.palette
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

/** The four tabs, each with its drawn icon. The app opens on Scan, the home screen. */
enum class TopLevel(val label: String, val glyph: TabGlyph, val route: Any) {
    Lookup("Look up", TabGlyph.Lookup, SearchRoute()),
    Scan("Scan", TabGlyph.Scan, ScanHomeRoute),
    Read("Read", TabGlyph.Read, ReaderRoute),
    Settings("Settings", TabGlyph.Settings, SettingsRoute),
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
        val gaze = remember { Gaze() }
        CompositionLocalProvider(LocalGaze provides gaze) {
        Scaffold(
            modifier = Modifier.gazeSource(gaze),
            bottomBar = {
                if (barVisible && !wide) {
                    AppNavigationBar(current = current, onOpen = navController::openTopLevel)
                }
            },
            contentWindowInsets = WindowInsets(0),
        ) { padding ->
            Row(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
                if (barVisible && wide) {
                    AppNavigationRail(current = current, onOpen = navController::openTopLevel)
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
}

private fun NavHostController.openTopLevel(item: TopLevel) {
    navigate(item.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/**
 * The bottom bar: the tabs in a row over a hairline. A mint blob sits under the selected
 * icon. When the tab changes, its leading edge runs ahead and its trailing edge lags, so it
 * stretches thin like jelly on the way and wobbles when it lands.
 */
@Composable
internal fun AppNavigationBar(current: TopLevel?, onOpen: (TopLevel) -> Unit) {
    val centers = remember { mutableStateMapOf<TopLevel, Offset>() }
    val density = LocalDensity.current
    val half = with(density) { 30.dp.toPx() }
    val left = remember { Animatable(Float.NaN) }
    val right = remember { Animatable(Float.NaN) }
    val target = current?.let { centers[it] }
    LaunchedEffect(target) {
        if (target == null) return@LaunchedEffect
        if (left.value.isNaN()) {
            left.snapTo(target.x - half)
            right.snapTo(target.x + half)
            return@LaunchedEffect
        }
        val forward = target.x - half > left.value
        val lead = spring<Float>(dampingRatio = 0.58f, stiffness = 1000f)
        val lag = spring<Float>(dampingRatio = 0.82f, stiffness = 300f)
        coroutineScope {
            launch { left.animateTo(target.x - half, if (forward) lag else lead) }
            launch { right.animateTo(target.x + half, if (forward) lead else lag) }
        }
    }
    val blob = MaterialTheme.palette.mint.wash
    val y = target?.y ?: 0f
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
        HorizontalDivider(color = MaterialTheme.palette.faint)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(80.dp)
                .drawBehind {
                    val l = left.value
                    val r = right.value
                    if (l.isNaN() || r.isNaN() || target == null) return@drawBehind
                    // It never pinches thinner than the icon it carries.
                    val width = (r - l).coerceAtLeast(half * 1.4f)
                    val middle = (l + r) / 2f
                    // A stretched blob gets thinner, so it keeps about the same area.
                    val height = 36.dp.toPx() * kotlin.math.sqrt((2 * half) / width).coerceIn(0.6f, 1.15f)
                    drawRoundRect(
                        color = blob,
                        topLeft = Offset(middle - width / 2, y - height / 2),
                        size = Size(width, height),
                        cornerRadius = CornerRadius(height / 2),
                    )
                }
                .selectableGroup(),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TopLevel.entries.forEach { item ->
                NavigationTab(
                    item = item,
                    selected = current == item,
                    onOpen = onOpen,
                    onPill = true,
                    onIconPlaced = { center -> if (centers[item] != center) centers[item] = center },
                )
            }
        }
    }
}

/**
 * The wide-screen rail: the same tabs stacked down the left edge, beside a hairline,
 * with 辞書 from the logo on top.
 */
@Composable
internal fun AppNavigationRail(current: TopLevel?, onOpen: (TopLevel) -> Unit) {
    Row(Modifier.fillMaxHeight().background(MaterialTheme.colorScheme.surface)) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .systemBarsPadding()
                .width(104.dp)
                .padding(top = 28.dp)
                .selectableGroup(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text(
                "辞書",
                style = MaterialTheme.typography.titleMediumEmphasized.copy(localeList = JapaneseLocale),
                color = MaterialTheme.palette.berry.strong,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            TopLevel.entries.forEach { item -> NavigationTab(item, current == item, onOpen) }
        }
        VerticalDivider(color = MaterialTheme.palette.faint)
    }
}

/**
 * One tab: its icon over its name. The selected icon smiles and hops: it jumps, stretches
 * on the way up, and squashes when it lands. On the bar it sits on the mint blob, so it
 * turns white; on the rail it fills mint itself.
 */
@Composable
private fun NavigationTab(
    item: TopLevel,
    selected: Boolean,
    onOpen: (TopLevel) -> Unit,
    onPill: Boolean = false,
    /** Where the icon's center rests in the bar, before any hop or squash moves it. */
    onIconPlaced: (Offset) -> Unit = {},
) {
    val haptic = LocalHapticFeedback.current
    val source = remember { MutableInteractionSource() }
    val motion = LocalDecorativeMotion.current
    val ink by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "tab-ink",
    )
    val hop = remember { Animatable(0f) }
    val squash = remember { Animatable(0f) }
    val wasSelected = remember { booleanArrayOf(selected) }
    LaunchedEffect(selected) {
        val became = selected && !wasSelected[0]
        wasSelected[0] = selected
        if (!became || !motion) return@LaunchedEffect
        coroutineScope {
            launch {
                hop.animateTo(0f, keyframes {
                    durationMillis = 420
                    -8f at 130 using FastOutSlowInEasing
                    0f at 260
                    -2f at 330
                })
            }
            launch {
                squash.animateTo(0f, keyframes {
                    durationMillis = 420
                    -0.14f at 90
                    0f at 200
                    0.18f at 270
                    -0.04f at 350
                })
            }
        }
    }
    val density = LocalDensity.current
    Column(
        modifier = Modifier
            .onPlaced { coordinates ->
                val bounds = coordinates.boundsInParent()
                // The icon sits under the 6 dp padding, and is 30 dp tall.
                onIconPlaced(Offset(bounds.center.x, bounds.top + with(density) { 21.dp.toPx() }))
            }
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
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        TabIcon(
            glyph = item.glyph,
            selected = selected,
            selectedFill = if (onPill) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.palette.mint.wash,
            modifier = Modifier.graphicsLayer {
                translationY = hop.value.dp.toPx()
                val s = squash.value
                scaleY = 1f - s
                scaleX = 1f + s * 0.8f
                transformOrigin = TransformOrigin(0.5f, 1f)
            },
        )
        Text(item.label, style = MaterialTheme.typography.labelLargeEmphasized, color = ink, maxLines = 1)
    }
}
