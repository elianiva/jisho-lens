package com.elianiva.jisholens.ui.navigation

import com.elianiva.jisholens.ui.theme.Space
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import com.elianiva.jisholens.ui.components.LogoMark
import com.elianiva.jisholens.ui.components.stretchedMark
import com.elianiva.jisholens.ui.components.rememberStretchEnds
import com.elianiva.jisholens.ui.components.CandyGlyph
import com.elianiva.jisholens.ui.components.CandyIcon
import com.elianiva.jisholens.ui.components.LocalBarInset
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import com.elianiva.jisholens.ui.components.LocalDecorativeMotion
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import com.elianiva.jisholens.ui.theme.palette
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.elianiva.jisholens.data.AppContainer
import com.elianiva.jisholens.lens.LiveLensScreen
import com.elianiva.jisholens.lens.isLensAssistant
import com.elianiva.jisholens.ui.components.ComponentDownloadPill
import com.elianiva.jisholens.ui.screens.DictionariesScreen
import com.elianiva.jisholens.ui.screens.KanjiScreen
import com.elianiva.jisholens.ui.screens.LensSetupScreen
import com.elianiva.jisholens.ui.screens.OnboardingScreen
import com.elianiva.jisholens.ui.screens.ReaderScreen
import com.elianiva.jisholens.ui.screens.ScanHomeScreen
import com.elianiva.jisholens.ui.screens.ScanScreen
import com.elianiva.jisholens.ui.screens.SearchScreen
import com.elianiva.jisholens.ui.screens.SettingsScreen
import com.elianiva.jisholens.ui.theme.JishoLensTheme

/** The four tabs, each with its icon. The app opens on Scan, the home screen. */
enum class TopLevel(val label: String, val glyph: CandyGlyph, val route: Any) {
    Lookup("Look up", CandyGlyph.Lookup, SearchRoute()),
    Scan("Scan", CandyGlyph.Scan, ScanHomeRoute),
    Read("Read", CandyGlyph.Read, ReaderRoute),
    Settings("Settings", CandyGlyph.Settings, SettingsRoute),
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
    onScanConsumed: () -> Unit,
) {
    val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = null)
    val stored by container.dictionaries.collectAsStateWithLifecycle()
    val components by container.components.statuses.collectAsStateWithLifecycle()
    val headwordTypeface by container.headwordFont.typeface.collectAsStateWithLifecycle()

    // MainActivity keeps the splash screen up until both are read.
    val loaded = settings ?: return
    val dictionaries = stored ?: return

    JishoLensTheme(loaded, headwordTypeface) {
        val navController = rememberNavController()
        val context = LocalContext.current
        // Decided once: a new start destination resets the graph, which would close onboarding
        // when the first dictionary of the starter set arrives.
        val firstRun = rememberSaveable { !loaded.onboardingComplete && dictionaries.isEmpty() }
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
            // Tabs run on under the bar's arch and end their content above it.
            CompositionLocalProvider(LocalBarInset provides padding.calculateBottomPadding()) {
            Row(Modifier.fillMaxSize().consumeWindowInsets(padding)) {
                if (barVisible && wide) {
                    AppNavigationRail(current = current, onOpen = navController::openTopLevel)
                }
                Box(Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = if (firstRun) OnboardingRoute else ScanHomeRoute,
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
                                onOpenKanji = { kanji -> navController.navigate(KanjiRoute(kanji)) },
                            )
                        }
                        composable<ScanHomeRoute> {
                            ScanHomeScreen(
                                container = container,
                                onCamera = { navController.navigate(LiveLensRoute) { launchSingleTop = true } },
                                onScan = { path -> navController.navigate(ScanRoute(path)) },
                                onOpenDictionaries = { navController.navigate(DictionariesRoute) },
                                onSetUpLens = { navController.navigate(LensSetupRoute) { launchSingleTop = true } },
                                onOpenWord = { word -> navController.navigate(SearchRoute(word)) },
                            )
                        }
                        composable<LensSetupRoute> {
                            LensSetupScreen(onDone = { navController.popBackStack<LensSetupRoute>(inclusive = true) })
                        }
                        composable<ReaderRoute> {
                            ReaderScreen(
                                container = container,
                                onOpenKanji = { kanji -> navController.navigate(KanjiRoute(kanji)) },
                            )
                        }
                        composable<KanjiRoute> { entry ->
                            val route = entry.toRoute<KanjiRoute>()
                            KanjiScreen(
                                container = container,
                                character = route.character,
                                onBack = { navController.popBackStack() },
                                onOpenWord = { word -> navController.navigate(SearchRoute(word)) },
                                onOpenKanji = { kanji -> navController.navigate(KanjiRoute(kanji)) },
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
                                    navController.leaveOnboarding()
                                    if (!context.isLensAssistant()) navController.navigate(LensSetupRoute)
                                },
                                onSkip = navController::leaveOnboarding,
                            )
                        }
                        composable<LiveLensRoute> {
                            LiveLensScreen(container = container, onBack = { navController.popBackStack<LiveLensRoute>(inclusive = true) })
                        }
                        composable<ScanRoute> { entry ->
                            val route = entry.toRoute<ScanRoute>()
                            ScanScreen(
                                container = container,
                                imagePath = route.imagePath,
                                onBack = { navController.popBackStack() },
                                onOpenKanji = { kanji -> navController.navigate(KanjiRoute(kanji)) },
                            )
                        }
                    }
                    // The live camera, the scan reader, the file reader, the kanji detail, and the lens setup are full-screen
                    // views with their own bottom content, so they keep the downloads to themselves.
                    val fullScreen = backStackEntry?.destination?.let { destination ->
                        destination.hasRoute<ScanRoute>() ||
                            destination.hasRoute<LiveLensRoute>() ||
                            destination.hasRoute<ReaderRoute>() ||
                            destination.hasRoute<KanjiRoute>() ||
                            destination.hasRoute<LensSetupRoute>()
                    } == true
                    if (!fullScreen) {
                        ComponentDownloadPill(
                            statuses = components,
                            onRetry = container.components::retry,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .then(if (barVisible && !wide) Modifier.padding(bottom = LocalBarInset.current) else Modifier.navigationBarsPadding())
                                .padding(Space.lg),
                        )
                    }
                }
            }
            }
        }
        }
    }
}

private fun NavHostController.leaveOnboarding() = navigate(ScanHomeRoute) {
    popUpTo<OnboardingRoute> { inclusive = true }
    launchSingleTop = true
}

private fun NavHostController.openTopLevel(item: TopLevel) {
    navigate(item.route) {
        // The home screen is at the bottom of the stack, also after onboarding, which is the start then.
        popUpTo<ScanHomeRoute> { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/**
 * The bottom bar: a strip of color across the screen whose top edge arches up in the middle, with
 * the tabs set along the arch. The selected tab sits on a cat loaf in the sheet's color. When the
 * tab changes, the loaf's leading edge runs ahead with its ears back, its trailing edge catches
 * up, and the arch gives a little while the loaf is stretched.
 */
@Composable
internal fun AppNavigationBar(current: TopLevel?, onOpen: (TopLevel) -> Unit) {
    val tabs = TopLevel.entries
    val ends = rememberStretchEnds(current?.ordinal)
    val bar = MaterialTheme.palette.nav
    val loaf = MaterialTheme.colorScheme.surface
    Row(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                val drop = ARCH.toPx() * (1f + 0.3f * ends.stretch)
                drawPath(
                    Path().apply {
                        moveTo(0f, drop)
                        quadraticTo(size.width / 2, -drop, size.width, drop)
                        lineTo(size.width, size.height)
                        lineTo(0f, size.height)
                        close()
                    },
                    bar,
                )
                val mark = stretchedMark(ends, tabs.size, LOAF.toSize())
                val top = ARCH.toPx() * archDrop(mark.center.x / size.width) + Space.sm.toPx()
                translate(mark.left, top + mark.top) {
                    // A stretched loaf lays its ears back.
                    drawPath(loafPath(mark.size, density, ears = 1f - 0.7f * ends.stretch), loaf)
                }
            }
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets(bottom = Space.md)).only(WindowInsetsSides.Bottom))
            .selectableGroup(),
    ) {
        tabs.forEach { item ->
            val selected = current == item
            Column(
                Modifier
                    .weight(1f)
                    .tabSelectable(item, selected, onOpen)
                    .padding(top = ARCH * archDrop((item.ordinal + 0.5f) / tabs.size) + Space.sm),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Centred on the loaf's body, below its ears.
                Box(Modifier.height(LOAF.height).padding(top = LOAF_EARS), contentAlignment = Alignment.Center) {
                    CandyIcon(item.glyph, Modifier.tabHop(selected), size = TAB_ICON, tint = tabInk(selected))
                }
                TabName(item, selected, Modifier.padding(top = Space.xxs))
            }
        }
    }
}

/** How far the bar's top edge has dropped at [x], as a share of [ARCH]: 0 in the middle, 1 at either end. */
private fun archDrop(x: Float): Float = (2 * x - 1) * (2 * x - 1)

/** The color of what sits on the bar, or on the loaf when [onLoaf]. */
@Composable
private fun tabInk(onLoaf: Boolean): Color {
    val ink by animateColorAsState(if (onLoaf) MaterialTheme.colorScheme.onSurface else MaterialTheme.palette.onNav, label = "tab-ink")
    return ink
}

/** A tab's name, heavier when [selected]. On the rail it sits [onLoaf] too. */
@Composable
private fun TabName(item: TopLevel, selected: Boolean, modifier: Modifier = Modifier, onLoaf: Boolean = false) {
    Text(
        item.label,
        modifier,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = if (selected) FontWeight.ExtraBold else null,
        color = tabInk(onLoaf),
        maxLines = 1,
        softWrap = false,
    )
}

/** The wide-screen rail: the same tabs stacked down the left edge, with the logo on top. */
@Composable
internal fun AppNavigationRail(current: TopLevel?, onOpen: (TopLevel) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .background(MaterialTheme.palette.nav)
            .systemBarsPadding()
            .width(112.dp)
            .padding(top = Space.xxl)
            .selectableGroup(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        LogoMark(Modifier.padding(bottom = Space.md).size(48.dp), contentDescription = "Jisho Lens")
        TopLevel.entries.forEach { item -> RailTab(item, current == item, onOpen) }
    }
}

/** One tab on the rail: its icon over its name, on the bar's cat loaf when selected. */
@Composable
private fun RailTab(item: TopLevel, selected: Boolean, onOpen: (TopLevel) -> Unit) {
    val sheet = MaterialTheme.colorScheme.surface
    val loaf by animateColorAsState(if (selected) sheet else sheet.copy(alpha = 0f), label = "tab-loaf")
    Column(
        modifier = Modifier
            .tabSelectable(item, selected, onOpen)
            .drawBehind { drawPath(loafPath(size, density), loaf) }
            .width(92.dp)
            .padding(top = Space.xxl, bottom = Space.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.xs),
    ) {
        CandyIcon(item.glyph, Modifier.tabHop(selected), size = TAB_ICON, tint = tabInk(selected))
        TabName(item, selected, onLoaf = selected)
    }
}

/**
 * A cat loaf that fills [size]: a round body with an ear at each end of its flat back. The ears
 * keep their size however long the loaf is, and [ears] lays them back, from 1 for up to 0.
 */
private fun loafPath(size: Size, density: Float, ears: Float = 1f): Path = Path().apply {
    val u = density
    val w = size.width
    val h = size.height
    val back = LOAF_EARS.value * u
    val middle = back + (h - back) / 2
    // The tip of an ear, which drops toward the back as the ears go down.
    fun tip(y: Float) = back - (back - y * u) * ears
    moveTo(24 * u, h)
    cubicTo(9 * u, h, 0f, h - 9 * u, 0f, middle)
    cubicTo(0f, middle - 7 * u, 2 * u, 19 * u, 5 * u, 15 * u)
    lineTo(8 * u, tip(3f))
    cubicTo(9 * u, tip(0f), 12 * u, tip(-1f), 14 * u, tip(1f))
    lineTo(26 * u, back)
    lineTo(w - 26 * u, back)
    lineTo(w - 14 * u, tip(1f))
    cubicTo(w - 12 * u, tip(-1f), w - 9 * u, tip(0f), w - 8 * u, tip(3f))
    lineTo(w - 5 * u, 15 * u)
    cubicTo(w - 2 * u, 19 * u, w, middle - 7 * u, w, middle)
    cubicTo(w, h - 9 * u, w - 9 * u, h, w - 24 * u, h)
    close()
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

private val TAB_ICON = 26.dp

/** The selected tab's loaf, with its ears, which stand [LOAF_EARS] high. */
private val LOAF = DpSize(64.dp, 48.dp)
private val LOAF_EARS = 10.dp

/** How much lower the bar's top edge is at the sides than in the middle. */
private val ARCH = 18.dp
