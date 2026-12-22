package com.elianiva.jisholens.ui.navigation

import com.elianiva.jisholens.ui.theme.Space
import com.elianiva.jisholens.ui.theme.Radius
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import com.elianiva.jisholens.ui.theme.Sizes
import androidx.compose.material3.VerticalDivider
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.remember
import androidx.compose.runtime.State
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import com.elianiva.jisholens.ui.components.LogoMark
import com.elianiva.jisholens.ui.components.TabGlyph
import com.elianiva.jisholens.ui.components.TabIcon
import com.elianiva.jisholens.ui.components.pressScale
import com.elianiva.jisholens.ui.components.Gaze
import com.elianiva.jisholens.ui.components.LocalGaze
import com.elianiva.jisholens.ui.components.LocalWordStudy
import com.elianiva.jisholens.ui.components.rememberWordStudy
import com.elianiva.jisholens.ui.components.gazeSource
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt
import com.elianiva.jisholens.ui.components.sheetCard
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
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
    val stored by container.dictionaries.collectAsStateWithLifecycle()
    val components by container.components.statuses.collectAsStateWithLifecycle()
    val headwordTypeface by container.headwordFont.typeface.collectAsStateWithLifecycle()

    // MainActivity keeps the splash screen up until both are read.
    val loaded = settings ?: return
    val dictionaries = stored ?: return

    JishoLensTheme(
        darkTheme = loaded.theme.isDark(isSystemInDarkTheme()),
        dynamicColor = loaded.dynamicColor,
        unitColor = loaded.unitColor,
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
        CompositionLocalProvider(LocalGaze provides gaze, LocalWordStudy provides rememberWordStudy(container)) {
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
                                onOpenDictionaries = { navController.navigate(DictionariesRoute) },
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
                                .padding(Space.lg),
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
 * The bottom bar: a card of tabs that floats over the page. The selected tab sits on a mint
 * pill and widens to unroll its name, so the other tabs squeeze in. When the tab changes, the
 * pill's leading edge runs ahead and its trailing edge lags, and the card squashes while the
 * pill is stretched.
 */
@Composable
internal fun AppNavigationBar(current: TopLevel?, onOpen: (TopLevel) -> Unit) {
    val tabs = TopLevel.entries
    val start = (current ?: TopLevel.Scan).ordinal.toFloat()
    // The pill's edges, counted in tabs: it covers from [left] to [right] + 1.
    val left = remember { Animatable(start) }
    val right = remember { Animatable(start) }
    val motion = LocalDecorativeMotion.current
    LaunchedEffect(current) {
        val target = current?.ordinal?.toFloat() ?: return@LaunchedEffect
        if (!motion) {
            left.snapTo(target)
            right.snapTo(target)
            return@LaunchedEffect
        }
        val forward = target > left.value
        val lead = spring<Float>(dampingRatio = 0.55f, stiffness = 900f)
        val lag = spring<Float>(dampingRatio = 0.8f, stiffness = 260f)
        coroutineScope {
            launch { left.animateTo(target, if (forward) lag else lead) }
            launch { right.animateTo(target, if (forward) lead else lag) }
        }
    }
    // How far each tab's name has stretched out, from 0 to 1. Tab widths follow it, so a
    // name always has room. Read it only in layout or draw.
    val nameSpec = if (motion) spring<Float>(dampingRatio = 0.8f, stiffness = 500f) else snap()
    val open = tabs.map { item ->
        animateFloatAsState(if (current == item) 1f else 0f, nameSpec, label = "tab-name")
    }
    // Every tab gets the same cell, and a tab grows by as much of its name and the pill's
    // padding as shows. The pill sits half a gap inside its cell, so the space between any two
    // icons, or an icon and the pill, is the same whichever tab is selected.
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelLargeEmphasized
    val density = LocalDensity.current
    val iconWidth = with(density) { TAB_ICON.toPx() }
    val labelWidths = remember(measurer, labelStyle, density) {
        val grow = with(density) { (Space.sm + Space.lg * 2).toPx() }
        FloatArray(tabs.size) { i -> measurer.measure(tabs[i].label, labelStyle, maxLines = 1, softWrap = false).size.width + grow }
    }
    fun widths(total: Float): FloatArray {
        val extra = FloatArray(tabs.size) { labelWidths[it] * open[it].value.coerceIn(0f, 1f) }
        val unit = (total - extra.sum()) / tabs.size
        return FloatArray(tabs.size) { unit + extra[it] }
    }
    // Where a point counted in tabs lands, in pixels.
    fun x(at: Float, widths: FloatArray): Float {
        val clamped = at.coerceIn(0f, tabs.size.toFloat())
        val whole = clamped.toInt()
        var sum = 0f
        for (i in 0 until whole) sum += widths[i]
        if (whole < tabs.size) sum += (clamped - whole) * widths[whole]
        return sum
    }

    val pill = MaterialTheme.palette.mint.wash
    Box(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = Space.screen, vertical = Space.md),
    ) {
        Layout(
            content = {
                tabs.forEach { item ->
                    DockTab(item, selected = current == item, onOpen = onOpen, open = open[item.ordinal])
                }
            },
            modifier = Modifier
                .graphicsLayer {
                    val stretch = (right.value - left.value).coerceAtLeast(0f)
                    scaleX = 1f + 0.012f * stretch
                    scaleY = 1f - 0.05f * stretch
                    transformOrigin = TransformOrigin(0.5f, 1f)
                }
                .sheetCard(MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(Radius.lg))
                .height(64.dp)
                .fillMaxWidth()
                .drawBehind {
                    val widths = widths(size.width)
                    val inset = 6.dp.toPx()
                    // Half the gap between two icons, so the pill keeps one gap from its neighbours.
                    val side = (widths.min() - iconWidth) / 2
                    val l = x(left.value, widths) + side
                    val r = x(right.value + 1f, widths) - side
                    // A stretched pill gets thinner, as if pulled.
                    val stretch = (right.value - left.value).coerceIn(0f, 1f)
                    val height = (size.height - 2 * inset) * (1f - 0.18f * stretch)
                    drawRoundRect(
                        color = pill,
                        topLeft = Offset(l, (size.height - height) / 2),
                        size = Size(r - l, height),
                        cornerRadius = CornerRadius(height / 2),
                    )
                }
                .selectableGroup(),
        ) { measurables, constraints ->
            val widths = widths(constraints.maxWidth.toFloat())
            var edge = 0f
            val placeables = measurables.mapIndexed { i, measurable ->
                val from = edge.roundToInt()
                edge += widths[i]
                measurable.measure(Constraints.fixed(edge.roundToInt() - from, constraints.maxHeight)) to from
            }
            layout(constraints.maxWidth, constraints.maxHeight) {
                placeables.forEach { (placeable, x) -> placeable.placeRelative(x, 0) }
            }
        }
    }
}

/** One tab in the bar: its icon, and its name, which stretches out beside the icon as far as [open]. */
@Composable
private fun DockTab(item: TopLevel, selected: Boolean, onOpen: (TopLevel) -> Unit, open: State<Float>) {
    Row(
        modifier = Modifier
            .tabSelectable(item, selected, onOpen)
            // A closed tab's name has no width, so a screen reader cannot find it there.
            .semantics { contentDescription = item.label }
            .clipToBounds(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TabIcon(
            glyph = item.glyph,
            selected = selected,
            selectedFill = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.tabHop(selected),
            size = TAB_ICON,
        )
        Text(
            item.label,
            style = MaterialTheme.typography.labelLargeEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .layout { measurable, _ ->
                    val placeable = measurable.measure(Constraints())
                    // Matches the width the bar gives this tab, so the icon and name stay centred in it.
                    layout((placeable.width * open.value.coerceIn(0f, 1f)).roundToInt(), placeable.height) {
                        placeable.placeRelative(0, 0)
                    }
                }
                .graphicsLayer {
                    // The name stretches out of the icon like taffy: squeezed thin and tall
                    // while it opens, and never cut off.
                    val o = open.value.coerceAtLeast(0f)
                    scaleX = o
                    scaleY = 1f + 0.3f * (1f - o).coerceAtLeast(0f)
                    alpha = o.coerceAtMost(1f)
                    transformOrigin = TransformOrigin(0f, 0.5f)
                }
                .padding(start = Space.sm),
        )
    }
}

/**
 * The wide-screen rail: the same tabs stacked down the left edge, beside a hairline,
 * with the logo on top.
 */
@Composable
internal fun AppNavigationRail(current: TopLevel?, onOpen: (TopLevel) -> Unit) {
    Row(Modifier.fillMaxHeight().background(MaterialTheme.colorScheme.surface)) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .systemBarsPadding()
                .width(104.dp)
                .padding(top = Space.xxxl)
                .selectableGroup(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Space.xxl),
        ) {
            LogoMark(Modifier.padding(bottom = Space.md).size(48.dp), contentDescription = "Jisho Lens")
            TopLevel.entries.forEach { item -> RailTab(item, current == item, onOpen) }
        }
        VerticalDivider(color = MaterialTheme.palette.faint)
    }
}

/** One tab on the rail: its icon over its name, on the bar's mint pill when selected. */
@Composable
private fun RailTab(item: TopLevel, selected: Boolean, onOpen: (TopLevel) -> Unit) {
    val ink by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "tab-ink",
    )
    val pill by animateColorAsState(
        if (selected) MaterialTheme.palette.mint.wash else MaterialTheme.colorScheme.surface.copy(alpha = 0f),
        label = "tab-pill",
    )
    Column(
        modifier = Modifier
            .clip(CircleShape)
            .background(pill)
            .tabSelectable(item, selected, onOpen)
            .padding(horizontal = Space.lg, vertical = Space.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.iconGap),
    ) {
        TabIcon(
            glyph = item.glyph,
            selected = selected,
            size = Sizes.iconLg,
            selectedFill = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.tabHop(selected),
        )
        Text(item.label, style = MaterialTheme.typography.labelLargeEmphasized, color = ink, maxLines = 1)
    }
}

/** A tab that squashes when pressed and ticks when it opens another tab. */
@Composable
private fun Modifier.tabSelectable(item: TopLevel, selected: Boolean, onOpen: (TopLevel) -> Unit): Modifier {
    val haptic = LocalHapticFeedback.current
    val source = remember { MutableInteractionSource() }
    return pressScale(source).selectable(
        selected = selected,
        interactionSource = source,
        indication = null,
        role = Role.Tab,
    ) {
        if (!selected) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
        onOpen(item)
    }
}

/** The selected icon hops: it jumps, stretches on the way up, and squashes when it lands. */
@Composable
private fun Modifier.tabHop(selected: Boolean): Modifier {
    val motion = LocalDecorativeMotion.current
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
    return graphicsLayer {
        translationY = hop.value.dp.toPx()
        val s = squash.value
        scaleY = 1f - s
        scaleX = 1f + s * 0.8f
        transformOrigin = TransformOrigin(0.5f, 1f)
    }
}

/** The tab bar's icon size, which its gaps are measured from. */
private val TAB_ICON = 30.dp
