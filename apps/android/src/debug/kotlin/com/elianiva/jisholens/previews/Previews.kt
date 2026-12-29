package com.elianiva.jisholens.previews

import android.graphics.Bitmap
import android.graphics.Rect
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.elianiva.jisholens.data.ComponentState
import com.elianiva.jisholens.data.ComponentStatus
import com.elianiva.jisholens.data.ImportState
import com.elianiva.jisholens.data.Settings
import com.elianiva.jisholens.core.DictionaryRecord
import com.elianiva.jisholens.core.ImportSummary
import com.elianiva.jisholens.ui.components.ComponentDownloadPill
import com.elianiva.jisholens.ui.components.CompactEntryCard
import com.elianiva.jisholens.ui.components.EntryCard
import com.elianiva.jisholens.ui.components.LocalDecorativeMotion
import com.elianiva.jisholens.ui.screens.DictionariesContent
import com.elianiva.jisholens.ui.screens.DictionaryStatus
import com.elianiva.jisholens.ui.screens.LensSetupContent
import com.elianiva.jisholens.ui.screens.LensSetupStep
import com.elianiva.jisholens.ui.screens.OnboardingContent
import com.elianiva.jisholens.domain.Entry
import com.elianiva.jisholens.domain.ScanWord
import com.elianiva.jisholens.lens.Homography
import com.elianiva.jisholens.lens.LensLine
import com.elianiva.jisholens.lens.LensMessage
import com.elianiva.jisholens.lens.LensUiState
import com.elianiva.jisholens.ui.screens.KanjiContent
import com.elianiva.jisholens.ui.screens.KanjiUiState
import com.elianiva.jisholens.lens.LensOverlayContent
import com.elianiva.jisholens.lens.LiveFrame
import com.elianiva.jisholens.lens.LiveLensContent
import com.elianiva.jisholens.lens.LivePage
import com.elianiva.jisholens.lens.PlaneTracker
import com.elianiva.jisholens.ui.screens.ReaderContent
import com.elianiva.jisholens.ui.screens.ReaderUiState
import com.elianiva.jisholens.ui.screens.ScanContent
import com.elianiva.jisholens.ui.screens.ScanHomeContent
import com.elianiva.jisholens.data.AnkiAccess
import com.elianiva.jisholens.data.AnkiDeck
import com.elianiva.jisholens.domain.EarlierMeeting
import com.elianiva.jisholens.domain.WordContext
import com.elianiva.jisholens.domain.WordMemory
import com.elianiva.jisholens.ui.components.AnkiStatus
import com.elianiva.jisholens.ui.components.EntryActions
import com.elianiva.jisholens.ui.components.LocalWordStudy
import com.elianiva.jisholens.ui.components.WordStudy
import androidx.compose.runtime.CompositionLocalProvider
import com.elianiva.jisholens.ui.screens.ScanUiState
import com.elianiva.jisholens.ui.screens.SearchContent
import com.elianiva.jisholens.ui.screens.SearchUiState
import com.elianiva.jisholens.ui.screens.SettingsContent
import com.elianiva.jisholens.data.UnitColor
import com.elianiva.jisholens.ui.components.LogoMark
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import com.elianiva.jisholens.ui.theme.JishoLensTheme
import com.elianiva.jisholens.ui.navigation.AppNavigationRail
import com.elianiva.jisholens.ui.navigation.TopLevel
import com.elianiva.jisholens.ui.navigation.AppNavigationBar
import com.elianiva.jisholens.ui.components.CandyGlyph
import com.elianiva.jisholens.ui.components.CandyIcon
import com.elianiva.jisholens.ui.components.ExpandedEntrySheet
import kotlin.math.roundToInt

private const val W = 411
private const val H = 891

private val noMedia: suspend (Long, String) -> ByteArray? = { _, _ -> null }

/** Static palette and still decoration, so previews and screenshots are repeatable. */
@Composable
private fun Frame(dark: Boolean, unit: UnitColor = UnitColor.VIRTUAL_SINGER, content: @Composable () -> Unit) {
    JishoLensTheme(darkTheme = dark, dynamicColor = false, unitColor = unit) {
        CompositionLocalProvider(LocalDecorativeMotion provides false, LocalWordStudy provides SampleStudy) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) { content() }
        }
    }
}

/** 見る is in Anki, and 食べる was looked up before in another sentence. */
private object SampleStudy : WordStudy {
    override fun anki(entry: Entry) = if (entry.expression == "見る") AnkiStatus.Added else AnkiStatus.Absent
    override suspend fun checkAnki(entry: Entry) = Unit
    override fun addToAnki(entry: Entry, context: WordContext?) = Unit
    override fun isKnown(expression: String) = expression == "見る"
    override fun setKnown(expression: String, known: Boolean) = Unit
    override fun earlier(entry: Entry, context: WordContext?): EarlierMeeting? =
        if (entry.expression == "食べる") EarlierMeeting(3, WordContext("朝ごはんを食べる時間がない。", 5, 8)) else null
}

@Composable
private fun Search(
    state: SearchUiState,
    recents: List<String> = emptyList(),
    status: DictionaryStatus = DictionaryStatus.Ready,
    notes: Map<String, String> = emptyMap(),
    onSpeak: ((String) -> Unit)? = null,
    common: List<Entry> = emptyList(),
) {
    SearchContent(
        state = state,
        recents = recents,
        status = status,
        loadMedia = noMedia,
        onQueryChange = {},
        onSubmit = {},
        onClear = {},
        onPickQuery = {},
        onClearRecents = {},
        onOpenDictionaries = {},
        notes = notes,
        onSaveNote = { _, _ -> },
        onSpeak = onSpeak,
        onSearchDefinitions = {},
        common = common,
    )
}

private val results = SearchUiState(
    query = "食べる",
    results = listOf(Samples.taberu, Samples.miru),
    hasSearched = true,
)

@Preview(name = "Onboarding", widthDp = W, heightDp = H)
@Composable
fun OnboardingLight() = Frame(false) { OnboardingContent(onImport = {}, onSkip = {}) }

@Preview(name = "Onboarding dark", widthDp = W, heightDp = H)
@Composable
fun OnboardingDark() = Frame(true) { OnboardingContent(onImport = {}, onSkip = {}) }

@Preview(name = "Onboarding downloading", widthDp = W, heightDp = H)
@Composable
fun OnboardingDownloading() = Frame(false) {
    OnboardingContent(
        onImport = {},
        onSkip = {},
        importState = ImportState.Downloading("Jitendex (1 of 4)", 12L * 1024 * 1024, 38L * 1024 * 1024),
    )
}

@Preview(name = "Catalogue", widthDp = W, heightDp = 4200)
@Composable
fun Catalogue() = Dictionaries(false, ImportState.Idle, emptyList())

@Preview(name = "Search recents", widthDp = W, heightDp = H)
@Composable
fun SearchRecents() = Frame(false) {
    Search(SearchUiState(), recents = listOf("食べる", "日本語", "見る", "ありがとう", "お疲れ様"), common = Samples.common)
}

@Preview(name = "Search recents dark", widthDp = W, heightDp = H)
@Composable
fun SearchRecentsDark() = Frame(true) {
    Search(SearchUiState(), recents = listOf("食べる", "日本語", "見る", "ありがとう", "お疲れ様"), common = Samples.common)
}

@Preview(name = "Search first time", widthDp = W, heightDp = H)
@Composable
fun SearchFirstTime() = Frame(false) { Search(SearchUiState(), common = Samples.common) }

@Preview(name = "Search results", widthDp = W, heightDp = H)
@Composable
fun SearchResultsLight() = Frame(false) { Search(results) }

@Preview(name = "Search results dark", widthDp = W, heightDp = H)
@Composable
fun SearchResultsDark() = Frame(true) { Search(results) }

@Preview(name = "Search results Leo/need", widthDp = W, heightDp = H)
@Composable
fun SearchResultsLeoNeed() = Frame(false, UnitColor.LEO_NEED) { Search(results) }

@Preview(name = "Search results Nightcord dark", widthDp = W, heightDp = H)
@Composable
fun SearchResultsNightcordDark() = Frame(true, UnitColor.NIGHTCORD) { Search(results) }

@Preview(name = "Search deinflected", widthDp = W, heightDp = H)
@Composable
fun SearchDeinflected() = Frame(false) {
    Search(SearchUiState(query = "食べさせられた", results = listOf(Samples.taberareta), hasSearched = true))
}

@Preview(name = "Search note and audio", widthDp = W, heightDp = H)
@Composable
fun SearchNoteAndAudio() = Frame(false) {
    Search(
        SearchUiState(query = "食べる", results = listOf(Samples.taberu), hasSearched = true),
        notes = mapOf("食べる" to "Ichidan. 食べない, 食べます, 食べれば."),
        onSpeak = {},
    )
}

@Preview(name = "Search no matches", widthDp = W, heightDp = H)
@Composable
fun SearchNoMatches() = Frame(false) { Search(SearchUiState(query = "zzzz", hasSearched = true)) }

@Preview(name = "Search no dictionary", widthDp = W, heightDp = H)
@Composable
fun SearchNoDictionary() = Frame(false) { Search(SearchUiState(), status = DictionaryStatus.None) }

@Preview(name = "Entry card", widthDp = W, heightDp = 560)
@Composable
fun EntryCardLight() = Frame(false) {
    Box(Modifier.padding(16.dp)) { EntryCard(Samples.taberu, noMedia, onQuery = {}, onSaveNote = {}) }
}

@Preview(name = "Entry card dark", widthDp = W, heightDp = 560)
@Composable
fun EntryCardDark() = Frame(true) {
    Box(Modifier.padding(16.dp)) { EntryCard(Samples.taberu, noMedia, onQuery = {}, onSaveNote = {}) }
}

@Preview(name = "Compact entry deinflected", widthDp = W, heightDp = 860)
@Composable
fun CompactEntryDeinflected() = Frame(false) {
    Box(Modifier.padding(16.dp)) { CompactEntryCard(Samples.taberareta, onExpand = {}, actions = { EntryActions(Samples.taberareta, onEditNote = {}, onSpeak = {}) }) }
}

@Preview(name = "Compact entry deinflected dark", widthDp = W, heightDp = 860)
@Composable
fun CompactEntryDeinflectedDark() = Frame(true) {
    Box(Modifier.padding(16.dp)) { CompactEntryCard(Samples.taberareta, onExpand = {}, actions = { EntryActions(Samples.taberareta, onEditNote = {}, onSpeak = {}) }) }
}

@Preview(name = "Compact entry suru noun", widthDp = W, heightDp = 520)
@Composable
fun CompactEntrySuruNoun() = Frame(false) {
    Box(Modifier.padding(16.dp)) { CompactEntryCard(Samples.gousei, onExpand = {}, actions = { EntryActions(Samples.gousei, onEditNote = {}, onSpeak = {}) }) }
}

@Preview(name = "Full entry Jitendex", widthDp = W, heightDp = 2100)
@Composable
fun FullEntryJitendex() = Frame(dark = false) {
    ExpandedEntrySheet(entries = listOf(Samples.kubaru), loadMedia = noMedia, lookUp = { emptyList() }, onBack = {}, onSaveNote = { _, _ -> }, onSpeak = {})
}

@Preview(name = "Scan home", widthDp = W, heightDp = H)
@Composable
fun ScanHomeReady() = Frame(false) { Home() }

@Preview(name = "Scan home dark", widthDp = W, heightDp = H)
@Composable
fun ScanHomeDark() = Frame(true) { Home() }

/** The whole page, tall enough not to scroll. */
@Preview(name = "Scan home whole", widthDp = W, heightDp = 1500)
@Composable
fun ScanHomeWhole() = Frame(false) { Home() }

/** Noon on 10 December 2026 in Tokyo, after a week of reading. */
@Composable
private fun Home(words: List<WordMemory> = Samples.memories, known: Int = 1284) {
    ScanHomeContent(
        hasDictionary = true,
        onOpenDictionaries = {},
        onCamera = {},
        onGallery = {},
        assistant = true,
        known = remember { List(known) { "known$it" }.toSet() },
        words = words,
        common = Samples.common,
        now = Samples.noon,
        zone = Samples.tokyo,
    )
}

@Preview(name = "Scan home first day", widthDp = W, heightDp = H)
@Composable
fun ScanHomeFirstDay() = Frame(false) { Home(words = emptyList(), known = 0) }

@Preview(name = "Scan home no dictionary", widthDp = W, heightDp = H)
@Composable
fun ScanHomeNoDictionary() = Frame(false) {
    ScanHomeContent(hasDictionary = false, onOpenDictionaries = {}, onCamera = {}, onGallery = {})
}

@Preview(name = "Scan home not assistant", widthDp = W, heightDp = H)
@Composable
fun ScanHomeNotAssistant() = Frame(false) {
    ScanHomeContent(hasDictionary = true, onOpenDictionaries = {}, onCamera = {}, onGallery = {})
}

@Preview(name = "Scan home not assistant dark", widthDp = 360, heightDp = 640)
@Composable
fun ScanHomeNotAssistantDarkSmall() = Frame(true) {
    ScanHomeContent(hasDictionary = true, onOpenDictionaries = {}, onCamera = {}, onGallery = {})
}

@Composable
private fun LensSetup(step: LensSetupStep, dark: Boolean = false, homeButton: Boolean = false, sideButton: Boolean = false) = Frame(dark) {
    LensSetupContent(step, onTapWord = {}, onUseAnywhere = {}, onOpenSettings = {}, onSkip = {}, homeButton = homeButton, sideButton = sideButton)
}

@Preview(name = "Lens setup try", widthDp = W, heightDp = H)
@Composable
fun LensSetupTry() = LensSetup(LensSetupStep.Try)

@Preview(name = "Lens setup word", widthDp = W, heightDp = H)
@Composable
fun LensSetupWord() = LensSetup(LensSetupStep.Word)

@Preview(name = "Lens setup word dark small", widthDp = 360, heightDp = 640)
@Composable
fun LensSetupWordDarkSmall() = LensSetup(LensSetupStep.Word, dark = true)

@Preview(name = "Lens setup choose", widthDp = W, heightDp = H)
@Composable
fun LensSetupChoose() = LensSetup(LensSetupStep.Choose)

/** A small phone, less its button bar. */
@Preview(name = "Lens setup missed dark small", widthDp = 360, heightDp = 592)
@Composable
fun LensSetupMissedDarkSmall() = LensSetup(LensSetupStep.Missed, dark = true)

@Preview(name = "Lens setup practice", widthDp = W, heightDp = H)
@Composable
fun LensSetupPractice() = LensSetup(LensSetupStep.Practice)

@Preview(name = "Lens setup practice home button", widthDp = 360, heightDp = 640)
@Composable
fun LensSetupPracticeHomeButton() = LensSetup(LensSetupStep.Practice, dark = true, homeButton = true)

/** A Samsung phone, whose Side button has its own setting. */
@Preview(name = "Lens setup practice side button", widthDp = 360, heightDp = 640)
@Composable
fun LensSetupPracticeSideButton() = LensSetup(LensSetupStep.Practice, sideButton = true)

@Composable
private fun Scan(withEntry: Boolean) = Frame(false) {
    val (bitmap, lines) = remember { Samples.scanPage() }
    ScanContent(
        state = ScanUiState(
            bitmap = bitmap,
            lines = lines,
            selectedLine = if (withEntry) 1 else -1,
            words = if (withEntry) Samples.scanWords else emptyList(),
            selectedWord = if (withEntry) 2 else -1,
            entries = if (withEntry) Samples.scanWords[2].entries else emptyList(),
            loading = false,
        ),
        loadMedia = noMedia,
        onTap = { _, _ -> },
        onSelectWord = {},
        onQuery = {},
        onBack = {},
        onSaveNote = { _, _ -> },
    )
}

@Preview(name = "Scan", widthDp = W, heightDp = H)
@Composable
fun ScanIdle() = Scan(withEntry = false)

@Preview(name = "Scan with entry", widthDp = W, heightDp = H)
@Composable
fun ScanWithEntry() = Scan(withEntry = true)

@Composable
private fun Dictionaries(dark: Boolean, state: ImportState, list: List<DictionaryRecord>) = Frame(dark) {
    DictionariesContent(
        dictionaries = list,
        importState = state,
        storedBytes = 412L * 1024 * 1024,
        snackbar = remember { SnackbarHostState() },
        onBack = {},
        onImport = {},
        onDownloadSource = {},
        onOpenSource = {},
        onCancelImport = {},
        onEnabled = { _, _ -> },
        onMove = { _, _ -> },
        onDelete = {},
    )
}

@Preview(name = "Dictionaries", widthDp = W, heightDp = H)
@Composable
fun DictionariesList() = Dictionaries(false, ImportState.Idle, Samples.dictionaries)

@Preview(name = "Dictionaries dark", widthDp = W, heightDp = H)
@Composable
fun DictionariesListDark() = Dictionaries(true, ImportState.Idle, Samples.dictionaries)

@Preview(name = "Dictionaries importing", widthDp = W, heightDp = H)
@Composable
fun DictionariesImporting() = Dictionaries(
    false,
    ImportState.Importing("Jitendex_2026.zip", "Imported 118000 terms"),
    Samples.dictionaries.take(1),
)

@Preview(name = "Dictionaries copying", widthDp = W, heightDp = H)
@Composable
fun DictionariesCopying() = Dictionaries(
    false,
    ImportState.Copying("Jitendex_2026.zip", 36L * 1024 * 1024, 140L * 1024 * 1024),
    emptyList(),
)

@Preview(name = "Dictionaries done", widthDp = W, heightDp = H)
@Composable
fun DictionariesDone() = Dictionaries(
    false,
    ImportState.Done(ImportSummary("Jitendex", mapOf("terms" to 295_132), 48_000)),
    Samples.dictionaries.take(1),
)

@Composable
private fun SettingsPreview(dark: Boolean, unit: UnitColor = UnitColor.VIRTUAL_SINGER) = Frame(dark, unit) {
    SettingsContent(
        settings = Settings(unitColor = unit),
        dictionarySummary = "2 of 3 on",
        versionName = "2.0.0",
        dynamicColorAvailable = true,
        onTheme = {},
        onDynamicColor = {},
        onFullText = {},
        onOpenDictionaries = {},
        onOpenLink = {},
        anki = AnkiAccess.Granted,
        decks = listOf(AnkiDeck(1, "Default"), AnkiDeck(2, "Jisho Lens")),
    )
}

@Preview(name = "Settings", widthDp = W, heightDp = H)
@Composable
fun SettingsLight() = SettingsPreview(false)

@Preview(name = "Settings all", widthDp = W, heightDp = 1700)
@Composable
fun SettingsAll() = SettingsPreview(false)

@Preview(name = "Settings dark", widthDp = W, heightDp = H)
@Composable
fun SettingsDark() = SettingsPreview(true)

@Preview(name = "Settings Leo/need", widthDp = W, heightDp = H)
@Composable
fun SettingsLeoNeed() = SettingsPreview(false, UnitColor.LEO_NEED)

@Preview(name = "Settings Nightcord dark", widthDp = W, heightDp = H)
@Composable
fun SettingsNightcordDark() = SettingsPreview(true, UnitColor.NIGHTCORD)

@Preview(name = "Scan home Wonderlands", widthDp = W, heightDp = H)
@Composable
fun ScanHomeWonderlands() = Frame(false, UnitColor.WONDERLANDS_SHOWTIME) { Home() }

@Preview(name = "Scan home Vivid BAD SQUAD dark", widthDp = W, heightDp = H)
@Composable
fun ScanHomeVividDark() = Frame(true, UnitColor.VIVID_BAD_SQUAD) { Home() }

@Preview(name = "Scan home Leo/need", widthDp = W, heightDp = H)
@Composable
fun ScanHomeLeoNeed() = Frame(false, UnitColor.LEO_NEED) { Home() }

@Preview(name = "Scan home Nightcord", widthDp = W, heightDp = H)
@Composable
fun ScanHomeNightcord() = Frame(false, UnitColor.NIGHTCORD) { Home() }

@Preview(name = "Scan home MORE MORE JUMP!", widthDp = W, heightDp = H)
@Composable
fun ScanHomeMoreMoreJump() = Frame(false, UnitColor.MORE_MORE_JUMP) { Home() }

/** The README logo: the mark beside the name, on the theme's paper. */
@Composable
private fun LogoLockup(dark: Boolean) = Frame(dark) {
    Row(
        Modifier.fillMaxSize().padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        LogoMark(Modifier.size(96.dp))
        Text("Jisho Lens", style = MaterialTheme.typography.displayMediumEmphasized.copy(fontWeight = FontWeight.ExtraBold))
    }
}

@Preview(name = "Logo", widthDp = 440, heightDp = 144)
@Composable
fun LogoLight() = LogoLockup(false)

@Preview(name = "Logo dark", widthDp = 440, heightDp = 144)
@Composable
fun LogoDark() = LogoLockup(true)

@Preview(name = "Logo per unit", widthDp = 440, heightDp = 88)
@Composable
fun LogoUnits() = Frame(false) {
    Row(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        UnitColor.entries.forEach { unit ->
            JishoLensTheme(dynamicColor = false, unitColor = unit) { LogoMark(Modifier.size(56.dp)) }
        }
    }
}

@Preview(name = "Cat per unit", widthDp = 440, heightDp = 96)
@Composable
fun MascotUnits() = Frame(false) {
    Row(
        Modifier.fillMaxSize().padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        UnitColor.entries.forEach { unit ->
            JishoLensTheme(dynamicColor = false, unitColor = unit) {
                com.elianiva.jisholens.ui.components.Mascot(
                    com.elianiva.jisholens.ui.components.MascotMood.Idle,
                    Modifier.size(60.dp, 50.dp),
                )
            }
        }
    }
}

@Preview(name = "App icon", widthDp = 216, heightDp = 216)
@Composable
fun AppIcon() {
    Box(Modifier.fillMaxSize()) {
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(com.elianiva.jisholens.R.drawable.ic_launcher_background),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
        )
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(com.elianiva.jisholens.R.drawable.ic_launcher_foreground),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Preview(name = "App icon themed", widthDp = 216, heightDp = 216)
@Composable
fun AppIconThemed() {
    Box(Modifier.fillMaxSize().background(Color(0xFF2E3A59))) {
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(com.elianiva.jisholens.R.drawable.ic_launcher_monochrome),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(Color(0xFFD6E0FF)),
        )
    }
}

@Composable
private fun Lens(state: LensUiState, dark: Boolean = false, showPage: Boolean = true) = Frame(dark) {
    val (bitmap, _) = if (dark) Samples.darkScreenPage else Samples.screenPage
    Box(Modifier.fillMaxSize().background(PageColor)) {
        LensOverlayContent(
            state = state,
            screenSize = IntSize(bitmap.width, bitmap.height),
            loadMedia = noMedia,
            lookUp = { emptyList() },
            onTap = { _, _ -> },
            onSelectCandidate = {},
            onExpand = {},
            onCollapse = {},
            onClearSelection = {},
            onCopy = {},
            onToggleStudy = {},
            onClose = {},
            onSaveNote = { _, _ -> },
            onSpeak = {},
            // Without a screenshot, the lens opens on a blank page.
            frozen = if (showPage) bitmap.asImageBitmap() else ImageBitmap(1, 1),
        )
    }
}

private val PageColor = Color(0xFFF6F0E2)

/** The sample page's lines with one box per character, as the text layer would provide. */
private val lensLines: List<LensLine> by lazy {
    Samples.screenPage.second.map { box ->
        val width = box.rect.width().toFloat() / box.text.length
        val characters = box.text.indices.map { index ->
            Rect(
                box.rect.left + (width * index).roundToInt(),
                box.rect.top,
                box.rect.left + (width * (index + 1)).roundToInt(),
                box.rect.bottom,
            )
        }
        LensLine(box.text, box.rect, characters)
    }
}

/** The sample page once it is read, with nothing selected. */
private val lensPage by lazy { LensUiState(lines = lensLines, scanning = false) }

/** The words of each sample line, so study mode has the same rectangles the lens would find. */
private val studyWords: Map<Int, List<ScanWord>> by lazy {
    fun at(line: Int, surface: String, vararg entries: Entry): ScanWord {
        val text = lensLines[line].text
        val start = text.indexOf(surface)
        return ScanWord(surface, start, start + surface.length, entries.toList())
    }
    mapOf(
        0 to listOf(at(0, "昨日", Samples.yesterday), at(0, "友達", Samples.friend)),
        1 to listOf(at(1, "ラーメン", Samples.ramen), at(1, "食べた", Samples.tabeta)),
        2 to listOf(at(2, "美味しかった", Samples.oishikatta)),
    )
}

private val selectedTabeta = ScanWord("食べた", 5, 8, listOf(Samples.tabeta))

private val studyPage by lazy { lensPage.copy(study = true, lineWords = studyWords, knownWords = setOf("ラーメン")) }

private val alternatives by lazy {
    lensPage.copy(
        candidates = listOf(
            ScanWord("食べ", 5, 7, listOf(Samples.taberu)),
            selectedTabeta,
            ScanWord("食べさせられた", 5, 8, listOf(Samples.taberareta)),
        ),
        selectedLine = 1,
    )
}

/** The sample page in front of a camera that leans, comes close, and looks at it from the side. */
@Composable
private fun LiveLens(state: LensUiState, dark: Boolean = false, torch: Boolean? = false) = Frame(dark) {
    val (bitmap, _) = Samples.screenPage
    val (page, frame) = remember {
        val toFrame = Homography(doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0001, 0.0, 1.0)) *
            Homography.turned(0.1, 1.05, 500.0, 1000.0, 560.0, 900.0)
        val shot = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(shot).apply {
            drawColor(android.graphics.Color.rgb(110, 92, 74))
            val matrix = android.graphics.Matrix().apply { setValues(FloatArray(9) { toFrame[it].toFloat() }) }
            drawBitmap(bitmap, matrix, android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
        }
        val page = LivePage(bitmap.asImageBitmap(), PlaneTracker(8, 8).anchor(), toFrame)
        page to LiveFrame(shot.asImageBitmap(), shot.width, shot.height, mapOf(page to toFrame))
    }
    LiveLensContent(
        state = state,
        page = page,
        frame = { frame.takeIf { state.message == null } },
        loadMedia = noMedia,
        lookUp = { emptyList() },
        onTap = { _, _ -> },
        onScrub = { _, _ -> },
        onScrubEnd = {},
        onSelectCandidate = {},
        onExpand = {},
        onCollapse = {},
        onClearSelection = {},
        onCopy = {},
        onClose = {},
        onSaveNote = { _, _ -> },
        onSpeak = {},
        onToggleStudy = {},
        onAllow = {},
        torch = torch,
        onToggleTorch = {},
        onZoom = {},
        onSize = {},
    )
}

@Preview(name = "Live lens", widthDp = W, heightDp = H)
@Composable
fun LiveLensLines() = LiveLens(lensPage)

@Preview(name = "Live lens word", widthDp = W, heightDp = H)
@Composable
fun LiveLensWord() = LiveLens(lensPage.copy(candidates = listOf(selectedTabeta), selectedLine = 1))

@Preview(name = "Live lens study dark small", widthDp = 360, heightDp = 640)
@Composable
fun LiveLensStudyDarkSmall() = LiveLens(studyPage, dark = true, torch = true)

@Preview(name = "Live lens camera off", widthDp = W, heightDp = H)
@Composable
fun LiveLensCameraOff() = LiveLens(LensUiState(scanning = false, message = LensMessage.CameraOff), torch = null)

@Preview(name = "Lens highlights", widthDp = W, heightDp = H)
@Composable
fun LensHighlights() = Lens(lensPage)

@Preview(name = "Lens reading", widthDp = W, heightDp = H)
@Composable
fun LensReading() = Lens(lensPage.copy(lines = lensLines.take(1), reading = true, boxes = lensLines.map { it.rect }))

@Preview(name = "Lens study", widthDp = W, heightDp = H)
@Composable
fun LensStudy() = Lens(studyPage)

@Preview(name = "Lens study dark", widthDp = W, heightDp = H)
@Composable
fun LensStudyDark() = Lens(studyPage, dark = true)

@Preview(name = "Lens study word", widthDp = W, heightDp = H)
@Composable
fun LensStudyWord() = Lens(studyPage.copy(candidates = listOf(selectedTabeta), selectedLine = 1))

@Preview(name = "Lens word", widthDp = W, heightDp = H)
@Composable
fun LensWord() = Lens(lensPage.copy(candidates = listOf(selectedTabeta), selectedLine = 1))

@Preview(name = "Lens word dark", widthDp = W, heightDp = H)
@Composable
fun LensWordDark() = Lens(lensPage.copy(candidates = listOf(selectedTabeta), selectedLine = 1), dark = true)

@Preview(name = "Lens alternatives", widthDp = W, heightDp = H)
@Composable
fun LensAlternatives() = Lens(alternatives)

@Preview(name = "Lens alternatives short screen", widthDp = 360, heightDp = 592)
@Composable
fun LensAlternativesShortScreen() = Lens(alternatives)

@Preview(name = "Lens no entry", widthDp = W, heightDp = H)
@Composable
fun LensNoEntry() = Lens(lensPage.copy(selectedLine = 2))

@Preview(name = "Lens loading", widthDp = W, heightDp = H)
@Composable
fun LensLoading() = Lens(lensPage.copy(lines = emptyList(), scanning = true))

@Preview(name = "Lens no text", widthDp = W, heightDp = H)
@Composable
fun LensNoText() = Lens(lensPage.copy(lines = emptyList(), message = LensMessage.NoText), showPage = false)

@Preview(name = "Lens protected", widthDp = W, heightDp = H)
@Composable
fun LensProtected() = Lens(lensPage.copy(lines = emptyList(), message = LensMessage.Protected), showPage = false)

@Preview(name = "Lens no access", widthDp = W, heightDp = H)
@Composable
fun LensNoAccess() = Lens(lensPage.copy(lines = emptyList(), message = LensMessage.NoAccess), showPage = false)

@Preview(name = "Lens full entry", widthDp = W, heightDp = H)
@Composable
fun LensExpanded() = Lens(
    lensPage.copy(candidates = listOf(selectedTabeta), selectedLine = 1, expanded = true),
)

private val kanjiDetail = KanjiUiState(detail = Samples.kanji, words = Samples.kanjiWords, loading = false)

@Composable
private fun Kanji(state: KanjiUiState, dark: Boolean = false) = Frame(dark) {
    KanjiContent(
        state = state,
        onBack = {},
        onOpenWord = {},
        onSpeak = {},
        onSaveNote = { _, _ -> },
        onOpenDictionaries = {},
    )
}

@Preview(name = "Kanji detail", widthDp = W, heightDp = 1500)
@Composable
fun KanjiDetailLight() = Kanji(kanjiDetail)

@Preview(name = "Kanji detail dark", widthDp = W, heightDp = 1500)
@Composable
fun KanjiDetailDark() = Kanji(kanjiDetail, dark = true)

@Preview(name = "Kanji missing", widthDp = W, heightDp = H)
@Composable
fun KanjiMissing() = Kanji(KanjiUiState(loading = false))

@Composable
private fun Reader(state: ReaderUiState) = Frame(false) { ReaderPage(state) }

@Composable
private fun ReaderPage(state: ReaderUiState, modifier: Modifier = Modifier) {
    ReaderContent(
        state = state,
        notes = emptyMap(),
        loadMedia = noMedia,
        lookUp = { emptyList() },
        onOpenFile = {},
        onTap = { _, _ -> },
        onSelectCandidate = {},
        onExpand = {},
        onCollapse = {},
        onClearSelection = {},
        onCopy = {},
        onSaveNote = { _, _ -> },
        modifier = modifier,
        onSpeak = {},
    )
}

@Preview(name = "Reader empty", widthDp = W, heightDp = H)
@Composable
fun ReaderEmpty() = Reader(ReaderUiState())

@Preview(name = "Reader lines", widthDp = W, heightDp = H)
@Composable
fun ReaderLines() = Reader(ReaderUiState(fileName = "chapter-01.txt", lines = Samples.readerLines))

@Preview(name = "Reader word", widthDp = W, heightDp = H)
@Composable
fun ReaderWord() = Reader(
    ReaderUiState(
        fileName = "chapter-01.txt",
        lines = Samples.readerLines,
        selectedLine = 0,
        candidates = listOf(ScanWord("食べた", 11, 14, listOf(Samples.tabeta))),
    ),
)

@Preview(name = "Reader unsupported file", widthDp = W, heightDp = H)
@Composable
fun ReaderUnsupported() = Reader(
    ReaderUiState(error = "Choose a .txt, .srt, or .vtt file."),
)

@Preview(name = "Wide rail", widthDp = 960, heightDp = 600)
@Composable
fun WideRail() = Frame(false) {
    Row {
        AppNavigationRail(current = TopLevel.Read, onOpen = {})
        ReaderPage(
            ReaderUiState(fileName = "chapter-01.txt", lines = Samples.readerLines, selectedLine = 1),
            Modifier.weight(1f),
        )
    }
}

@Composable
private fun TabIcons(dark: Boolean) = Frame(dark) {
    Row(Modifier.padding(20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CandyGlyph.entries.forEach { glyph -> CandyIcon(glyph, size = 52.dp) }
    }
}

@Preview(name = "Tab icons", widthDp = W, heightDp = 92)
@Composable
fun TabIconsLight() = TabIcons(false)

@Preview(name = "Tab icons dark", widthDp = W, heightDp = 92)
@Composable
fun TabIconsDark() = TabIcons(true)

@Preview(name = "Tab bar", widthDp = W, heightDp = 120)
@Composable
fun TabBarLight() = Frame(false) {
    Box(contentAlignment = Alignment.BottomCenter) { AppNavigationBar(current = TopLevel.Scan, onOpen = {}) }
}

@Preview(name = "Tab bar dark", widthDp = W, heightDp = 120)
@Composable
fun TabBarDark() = Frame(true) {
    Box(contentAlignment = Alignment.BottomCenter) { AppNavigationBar(current = TopLevel.Read, onOpen = {}) }
}

@Composable
private fun ComponentPill(state: ComponentState) = Frame(false) {
    Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.BottomCenter) {
        ComponentDownloadPill(
            statuses = listOf(
                ComponentStatus(
                    id = "ocr-japanese",
                    title = "Japanese text recognition",
                    state = state,
                ),
            ),
            onRetry = {},
        )
    }
}

@Preview(name = "Component downloading", widthDp = W, heightDp = 240)
@Composable
fun ComponentDownloading() = ComponentPill(ComponentState.Downloading(45))

@Preview(name = "Component download failed", widthDp = W, heightDp = 240)
@Composable
fun ComponentDownloadFailed() = ComponentPill(ComponentState.Failed)
