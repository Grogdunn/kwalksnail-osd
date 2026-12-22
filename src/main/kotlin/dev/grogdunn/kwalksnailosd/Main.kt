package dev.grogdunn.kwalksnailosd

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.material.Button
import androidx.compose.material.LocalMinimumInteractiveComponentEnforcement
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.launch
import androidx.compose.foundation.Image
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.Checkbox
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.Divider
import androidx.compose.material.LinearProgressIndicator
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedButton
import androidx.compose.material.Slider
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.awtTransferable
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DefaultWindowExceptionHandlerFactory
import androidx.compose.ui.window.LocalWindowExceptionHandlerFactory
import androidx.compose.ui.window.MenuBar
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowExceptionHandler
import androidx.compose.ui.window.WindowExceptionHandlerFactory
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import dev.grogdunn.kwalksnailosd.generated.resources.*
import dev.grogdunn.kwalksnailosd.osd.osdPlaybackSpeedFactor
import dev.grogdunn.kwalksnailosd.osd.font.library.BundledFonts
import dev.grogdunn.kwalksnailosd.settings.SettingsStore
import dev.grogdunn.kwalksnailosd.video.OutputResolution
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.window.ApplicationScope
import androidx.compose.ui.window.FrameWindowScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.withContext
import java.util.Locale
import dev.grogdunn.kwalksnailosd.video.BurnEncoderPreference
import dev.grogdunn.kwalksnailosd.video.OsdExportMode
import dev.grogdunn.kwalksnailosd.video.VideoCodec
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.time.Duration
import javax.swing.SwingUtilities
import kotlin.math.roundToInt

private val systemLocale: Locale = Locale.getDefault()

/** Language tags offered in Settings → Language, shown in their own language. */
internal val SUPPORTED_LANGUAGES = listOf(
    "en" to "English",
    "it" to "Italiano",
    "es" to "Español",
    "de" to "Deutsch",
    "fr" to "Français",
    "zh-CN" to "简体中文",
)

internal fun applyLanguage(tag: String?) {
    Locale.setDefault(tag?.let(Locale::forLanguageTag) ?: systemLocale)
}

@OptIn(ExperimentalComposeUiApi::class, FlowPreview::class)
fun main() {
    LogLocation.install()
    useNativeLookAndFeel()
    val settingsStore = SettingsStore()
    application {
        val stateHolder = remember {
            AppStateHolder(
                settingsStore = settingsStore,
                bundledFonts = { BundledFonts.load(settingsStore.directory.resolve("bundled-fonts")) },
            )
        }
        val language = stateHolder.state.language
        remember(language) { applyLanguage(language) }

        LaunchedEffect(stateHolder) {
            snapshotFlow { stateHolder.currentSettings() }
                .distinctUntilChanged()
                .drop(1)
                .debounce(400)
                .collect { settings -> withContext(Dispatchers.IO) { stateHolder.saveSettings(settings) } }
        }
        // Fit small laptop screens: maximumWindowBounds excludes the taskbar and is in the same units as dp.
        val bounds = remember { java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds }
        val windowState = rememberWindowState(width = minOf(1280, bounds.width).dp, height = minOf(800, bounds.height).dp)

        DisposableEffect(stateHolder) {
            onDispose {
                stateHolder.close()
            }
        }

        var windowGeneration by remember { mutableStateOf(0) }
        val exceptionHandler = remember(stateHolder) {
            recoveringExceptionHandler(stateHolder, CrashLoopGuard()) { windowGeneration += 1 }
        }

        CompositionLocalProvider(LocalWindowExceptionHandlerFactory provides exceptionHandler) {
            key(windowGeneration, language) {
                val quitTitle = stringResource(Res.string.quit_while_burning_title)
                val quitMessage = stringResource(Res.string.quit_while_burning_message)
                val quit = {
                    val confirmed = !stateHolder.state.isBurning || javax.swing.JOptionPane.showConfirmDialog(
                        null,
                        quitMessage,
                        quitTitle,
                        javax.swing.JOptionPane.YES_NO_OPTION,
                        javax.swing.JOptionPane.WARNING_MESSAGE,
                    ) == javax.swing.JOptionPane.YES_OPTION
                    if (confirmed) {
                        stateHolder.saveSettings()
                        stateHolder.close()
                        exitApplication()
                    }
                }
                Window(
                    onCloseRequest = quit,
                    title = stringResource(Res.string.window_title),
                    state = windowState,
                    icon = painterResource(Res.drawable.app_icon),
                    onKeyEvent = { event -> pasteShortcut(event, stateHolder) },
                ) {
                    val openVideoTitle = stringResource(Res.string.dialog_open_video)
                    val openOsdTitle = stringResource(Res.string.dialog_open_osd)
                    val openSrtTitle = stringResource(Res.string.dialog_open_srt)
                    val openFontTitle = stringResource(Res.string.dialog_open_font)
                    MenuBar {
                        Menu(
                            stringResource(Res.string.menu_file),
                            mnemonic = stringResource(Res.string.menu_file_mnemonic).single(),
                        ) {
                            val pickersEnabled = !stateHolder.state.isBurning
                            val lastFolder = stateHolder.state.lastFolder
                            Item(stringResource(Res.string.menu_open_video), enabled = pickersEnabled, onClick = {
                                desktopFileDialog(openVideoTitle, allowedExtensions = listOf("mp4"), initialDirectory = lastFolder, onCloseRequest = stateHolder::onFilePickerClosed)
                            })
                            Item(stringResource(Res.string.menu_open_osd), enabled = pickersEnabled, onClick = {
                                desktopFileDialog(openOsdTitle, allowedExtensions = listOf("osd"), initialDirectory = lastFolder, onCloseRequest = stateHolder::onFilePickerClosed)
                            })
                            Item(stringResource(Res.string.menu_open_srt), enabled = pickersEnabled, onClick = {
                                desktopFileDialog(openSrtTitle, allowedExtensions = listOf("srt"), initialDirectory = lastFolder, onCloseRequest = stateHolder::onFilePickerClosed)
                            })
                            Item(stringResource(Res.string.menu_open_font), enabled = pickersEnabled, onClick = {
                                desktopFileDialog(openFontTitle, allowedExtensions = listOf("png"), initialDirectory = stateHolder.state.lastFontFolder, onCloseRequest = stateHolder::onFontFilePickerClosed)
                            })
                            Separator()
                            Item(stringResource(Res.string.menu_show_logs), onClick = {
                                openSupportFile(LogLocation.file(), stateHolder)
                            })
                            Item(stringResource(Res.string.menu_show_config), onClick = {
                                if (!java.nio.file.Files.isRegularFile(settingsStore.file)) {
                                    stateHolder.saveSettings()
                                }
                                openSupportFile(settingsStore.file, stateHolder)
                            })
                            Separator()
                            Item(stringResource(Res.string.menu_exit), onClick = quit)
                        }
                        SettingsMenu(stateHolder)
                    }

                    App(stateHolder = stateHolder, windowHeight = windowState.size.height)
                }
            }
        }
    }
}


private fun openSupportFile(path: java.nio.file.Path, stateHolder: AppStateHolder) {
    when (val result = openInSystemEditor(path)) {
        OpenFileResult.Opened -> Unit
        is OpenFileResult.Missing -> stateHolder.reportUiError(uiText(Res.string.open_file_missing, path.toString()))
        is OpenFileResult.Failed -> stateHolder.reportUiError(uiText(Res.string.open_file_failed, path.toString()))
    }
}

/** Opens with the default viewer; openSupportFile prefers "edit", which suits logs but not videos. */
private fun openWithSystem(path: java.nio.file.Path, stateHolder: AppStateHolder) {
    val opened = try {
        java.awt.Desktop.getDesktop().open(path.toFile())
        true
    } catch (_: Exception) {
        false
    }
    if (!opened) openSupportFile(path, stateHolder)
}

@Composable
private fun androidx.compose.ui.window.MenuBarScope.SettingsMenu(stateHolder: AppStateHolder) {
    val state = stateHolder.state
    Menu(stringResource(Res.string.menu_settings)) {
        Menu(stringResource(Res.string.menu_language)) {
            RadioButtonItem(
                stringResource(Res.string.language_system),
                selected = state.language == null,
                onClick = { stateHolder.setLanguage(null) },
            )
            SUPPORTED_LANGUAGES.forEach { (tag, label) ->
                RadioButtonItem(label, selected = state.language == tag, onClick = { stateHolder.setLanguage(tag) })
            }
        }
        CheckboxItem(
            stringResource(Res.string.menu_advanced_mode),
            checked = state.advancedMode,
            onCheckedChange = stateHolder::setAdvancedMode,
        )
    }
}

/**
 * A composition that threw cannot recover, so the window is rebuilt on a clean state
 * and the error goes to the status bar. A crash loop falls back to Compose's dialog.
 */
@OptIn(ExperimentalComposeUiApi::class)
private fun recoveringExceptionHandler(
    stateHolder: AppStateHolder,
    guard: CrashLoopGuard,
    rebuildWindow: () -> Unit,
) = WindowExceptionHandlerFactory { window ->
    WindowExceptionHandler { throwable ->
        if (guard.allowRecovery(System.currentTimeMillis())) {
            SwingUtilities.invokeLater {
                stateHolder.onUiException(throwable)
                rebuildWindow()
            }
        } else {
            DefaultWindowExceptionHandlerFactory.exceptionHandler(window).onException(throwable)
        }
    }
}

private fun pasteShortcut(event: KeyEvent, stateHolder: AppStateHolder): Boolean {
    // Left/Right step the preview one frame (Shift: 10). Focused text fields and sliders consume arrows first.
    if (event.type == KeyEventType.KeyDown && (event.key == Key.DirectionLeft || event.key == Key.DirectionRight) &&
        !event.isCtrlPressed && !event.isMetaPressed
    ) {
        val s = stateHolder.state
        val info = s.videoInfo ?: return false
        if (s.isBurning || s.osd == null || s.font == null) return false
        val step = (if (event.isShiftPressed) 10f else 1f) * (if (event.key == Key.DirectionLeft) -1 else 1)
        stateHolder.onFrameSelected((s.selectedFrame + step).coerceIn(0f, info.frameNumber.toFloat().coerceAtLeast(1f)))
        return true
    }
    if (event.type != KeyEventType.KeyDown || event.key != Key.V) return false
    if (!event.isCtrlPressed && !event.isMetaPressed) return false
    if (stateHolder.state.isBurning) return false
    val paths = try {
        pathsFromTransferable(Toolkit.getDefaultToolkit().systemClipboard.getContents(null) ?: return false)
    } catch (_: Exception) {
        return false
    }
    if (paths.isEmpty()) return false
    stateHolder.openPaths(paths)
    return true
}

@OptIn(ExperimentalMaterialApi::class)
@Composable
fun App(stateHolder: AppStateHolder = remember { AppStateHolder() }, windowHeight: Dp = 800.dp) {
    val state = stateHolder.state

    LaunchedEffect(state.selectedOsd) {
        state.selectedOsd?.let { stateHolder.parseSelectedOsd() }
    }

    LaunchedEffect(state.selectedMp4) {
        state.selectedMp4?.let { stateHolder.parseSelectedMp4() }
    }

    LaunchedEffect(state.fontLoadKey) {
        state.fontLoadKey?.let { stateHolder.parseSelectedFont() }
    }

    LaunchedEffect(state.selectedSrt) {
        state.selectedSrt?.let { stateHolder.parseSelectedSrt() }
    }

    // Probed even while the advanced area is closed: the summary and Automatic encoder rely on it.
    val probeEncoders = state.videoInfo != null || state.clipList != null
    LaunchedEffect(state.burnCodec, probeEncoders) {
        if (probeEncoders) stateHolder.refreshBurnEncoders()
    }

    // Mouse-driven desktop UI: 48 dp touch targets would only add empty space around every control.
    var availableUpdate by remember { mutableStateOf<AvailableUpdate?>(null) }
    var updateBannerDismissed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        availableUpdate = withContext(Dispatchers.IO) { UpdateChecker.checkForUpdate() }
    }

    MaterialTheme {
        CompositionLocalProvider(LocalMinimumInteractiveComponentEnforcement provides false) {
        FileDropArea(stateHolder) {
            Column(modifier = Modifier.fillMaxSize().background(PAGE_BACKGROUND)) {
                val update = availableUpdate
                if (update != null && !updateBannerDismissed) {
                    UpdateBanner(
                        update = update,
                        onOpenRelease = { openReleasePage(update.releaseUrl) },
                        onDismiss = { updateBannerDismissed = true },
                    )
                }
                BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
                    val viewportHeight = maxHeight
                    val density = LocalDensity.current
                    val scrollState = rememberScrollState()
                    val scope = rememberCoroutineScope()
                    var advancedTop by remember { mutableStateOf(0) }
                    var sourceHeight by remember { mutableStateOf(0.dp) }
                    val loaded = state.bitmap != null || state.videoInfo != null || state.clipList != null
                    val columnWidth = if (maxWidth < 1100.dp) maxWidth else 1100.dp
                    val contentWidth = (columnWidth - 40.dp).coerceAtLeast(1.dp)
                    val previewHeight = constrainedPreviewHeight(viewportHeight, sourceHeight, loaded, contentWidth)
                    Box(
                        modifier = Modifier.fillMaxSize().verticalScroll(scrollState),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 1100.dp)
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 20.dp, top = PreviewColumnTopPadding, bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(PreviewSectionGap),
                        ) {
                            SourceSection(
                                stateHolder,
                                windowHeight,
                                Modifier.onSizeChanged { size ->
                                    sourceHeight = with(density) { size.height.toDp() }
                                },
                            )
                            PreviewSection(stateHolder, previewHeight)
                            Row(
                                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                FontLibraryCard(stateHolder, Modifier.weight(1f).fillMaxHeight())
                                OutputSummaryCard(
                                    stateHolder = stateHolder,
                                    onChange = {
                                        stateHolder.setAdvancedMode(true)
                                        scope.launch {
                                            withFrameNanos { }
                                            scrollState.animateScrollTo(advancedTop)
                                        }
                                    },
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                )
                            }
                            AdvancedSection(
                                stateHolder = stateHolder,
                                modifier = Modifier.onPlaced { advancedTop = it.positionInParent().y.roundToInt() },
                            )
                        }
                    }
                    VerticalScrollbar(
                        adapter = rememberScrollbarAdapter(scrollState),
                        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(vertical = 2.dp),
                    )
                }

                // Pinned outside the scroll so the one main action stays visible on short windows.
                // A flat divider instead of elevation: the shadow painted over the last line of the scroll.
                Divider(modifier = Modifier.fillMaxWidth().height(1.dp))
                Surface(modifier = Modifier.fillMaxWidth(), color = PAGE_BACKGROUND, elevation = 0.dp) {
                    Box(contentAlignment = Alignment.TopCenter) {
                        Box(
                            Modifier.widthIn(max = 1100.dp).fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                        ) {
                            ExportSection(stateHolder)
                        }
                    }
                }

                Divider(modifier = Modifier.fillMaxWidth().height(1.dp))

                StatusBar(
                    stateHolder = stateHolder,
                    modifier = Modifier.fillMaxWidth().height(26.dp)
                )
            }
        }
        }
    }
}

private val PAGE_BACKGROUND = Color(0xFFF4F5F7)
private val CARD_BORDER = Color(0xFFDDE0E5)

@Composable
private fun SectionCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, CARD_BORDER),
        color = MaterialTheme.colors.surface,
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.subtitle1,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Composable
private fun Hint(text: String, color: Color = Color.Gray, maxLines: Int = Int.MAX_VALUE) {
    Text(text, style = MaterialTheme.typography.caption, color = color, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

/** Shows [text] on hover; without text it is just a box around [content]. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Tip(text: String?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    if (text.isNullOrBlank()) {
        Box(modifier) { content() }
        return
    }
    TooltipArea(
        tooltip = {
            Surface(shape = RoundedCornerShape(4.dp), elevation = 4.dp, color = Color(0xFF303030)) {
                Text(
                    text,
                    color = Color.White,
                    style = MaterialTheme.typography.caption,
                    modifier = Modifier.widthIn(max = 380.dp).padding(8.dp),
                )
            }
        },
        delayMillis = 400,
        modifier = modifier,
    ) { content() }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SourceSection(stateHolder: AppStateHolder, windowHeight: Dp, modifier: Modifier = Modifier) {
    val state = stateHolder.state
    var pathEntryOpen by remember { mutableStateOf(false) }
    val sourcesEnabled = !state.isBurning && !state.isScanningClips
    val empty = state.clipList == null && state.selectedMp4 == null && state.selectedOsd == null &&
        state.selectedSrt == null && !state.isScanningClips
    val pathEntry: @Composable () -> Unit = {
        if (pathEntryOpen) {
            PathEntry(
                enabled = sourcesEnabled,
                onOpen = { text ->
                    stateHolder.openTypedPath(text)
                    if (stateHolder.state.uiError == null) pathEntryOpen = false
                },
                onCancel = { pathEntryOpen = false },
            )
        }
    }

    if (empty) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(2.dp, MaterialTheme.colors.primary.copy(alpha = 0.45f)),
            color = MaterialTheme.colors.primary.copy(alpha = 0.04f),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    stringResource(Res.string.source_drop_title),
                    style = MaterialTheme.typography.h6,
                    textAlign = TextAlign.Center,
                )
                Text(
                    stringResource(Res.string.drop_overlay) + "\n" + stringResource(Res.string.source_drop_hint),
                    style = MaterialTheme.typography.body2,
                    color = Color.Gray,
                    textAlign = TextAlign.Center,
                )
                SourceActions(stateHolder, sourcesEnabled, prominent = true, onPathClick = { pathEntryOpen = !pathEntryOpen })
                Box(Modifier.widthIn(max = 640.dp)) { pathEntry() }
            }
        }
        return
    }

    SectionCard(modifier.fillMaxWidth()) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            SectionTitle(stringResource(Res.string.step_source), Modifier.padding(end = 12.dp))
            SourceActions(stateHolder, sourcesEnabled, prominent = false, onPathClick = { pathEntryOpen = !pathEntryOpen })
        }
        pathEntry()
        when {
            state.isScanningClips -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                Text(stringResource(Res.string.status_scanning_clips), style = MaterialTheme.typography.body2)
            }
            state.clipList != null -> ClipListSummary(stateHolder, windowHeight)
            else -> SingleClipChips(stateHolder)
        }
        state.clipFolderError?.let { Hint(stringResource(Res.string.file_error, it), MaterialTheme.colors.error) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SourceActions(stateHolder: AppStateHolder, enabled: Boolean, prominent: Boolean, onPathClick: () -> Unit) {
    val state = stateHolder.state
    val openVideoTitle = stringResource(Res.string.dialog_open_video)
    val openFolderTitle = stringResource(Res.string.dialog_open_folder)
    val openVideosTitle = stringResource(Res.string.dialog_open_videos)
    val videoListing = FolderVideoListing(
        title = stringResource(Res.string.folder_chooser_videos),
        emptyLabel = stringResource(Res.string.folder_chooser_no_videos),
    )
    val openVideo = {
        desktopFileDialog(openVideoTitle, allowedExtensions = listOf("mp4"), initialDirectory = state.lastFolder, onCloseRequest = stateHolder::onFilePickerClosed)
    }
    val openFolder = {
        desktopFolderDialog(openFolderTitle, initialDirectory = state.lastFolder, videoListing = videoListing) { stateHolder.onFolderPicked(it) }
    }
    val openSeveral = {
        desktopMultiFileDialog(title = openVideosTitle, allowedExtensions = listOf("mp4"), initialDirectory = state.lastFolder) {
            stateHolder.onFilesPicked(it)
        }
    }
    val openVideoLabel = stringResource(Res.string.source_open_video)
    val folderLabel = stringResource(Res.string.clips_open_folder)
    val severalLabel = stringResource(Res.string.clips_open_files)
    val pathLabel = stringResource(Res.string.clips_open_path)

    if (prominent) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = openVideo,
                enabled = enabled,
                modifier = Modifier.heightIn(min = 44.dp),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
            ) {
                Text(openVideoLabel, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
            OutlinedButton(onClick = openFolder, enabled = enabled, modifier = Modifier.heightIn(min = 44.dp)) {
                Text(folderLabel, fontSize = 13.sp, maxLines = 1)
            }
            OutlinedButton(onClick = openSeveral, enabled = enabled, modifier = Modifier.heightIn(min = 44.dp)) {
                Text(severalLabel, fontSize = 13.sp, maxLines = 1)
            }
            TextButton(onClick = onPathClick, enabled = enabled) {
                Text(pathLabel, fontSize = 13.sp, maxLines = 1)
            }
        }
    } else {
        listOf(
            openVideoLabel to openVideo,
            folderLabel to openFolder,
            severalLabel to openSeveral,
            pathLabel to onPathClick,
        ).forEach { (label, action) ->
            TextButton(onClick = action, enabled = enabled, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                Text(label, fontSize = 12.sp, maxLines = 1)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SingleClipChips(stateHolder: AppStateHolder) {
    val state = stateHolder.state
    val openOsdTitle = stringResource(Res.string.dialog_open_osd)
    val openSrtTitle = stringResource(Res.string.dialog_open_srt)
    val openVideoTitle = stringResource(Res.string.dialog_open_video)
    val enabled = !state.isBurning
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FileChip(
            title = stringResource(Res.string.file_video_mp4),
            fileName = state.selectedMp4?.fileName?.toString(),
            isLoading = state.selectedMp4 != null && state.videoInfo == null && state.videoError == null,
            hasError = state.videoError != null,
            enabled = enabled,
        ) {
            desktopFileDialog(openVideoTitle, allowedExtensions = listOf("mp4"), initialDirectory = state.lastFolder, onCloseRequest = stateHolder::onFilePickerClosed)
        }
        FileChip(
            title = stringResource(Res.string.file_osd_data),
            fileName = state.selectedOsd?.fileName?.toString(),
            isLoading = state.isParsingOsd,
            hasError = state.osdError != null,
            enabled = enabled,
        ) {
            desktopFileDialog(openOsdTitle, allowedExtensions = listOf("osd"), initialDirectory = state.lastFolder, onCloseRequest = stateHolder::onFilePickerClosed)
        }
        FileChip(
            title = stringResource(Res.string.file_srt),
            fileName = state.selectedSrt?.fileName?.toString(),
            isLoading = state.isParsingSrt,
            hasError = state.srtError != null,
            enabled = enabled,
            optional = true,
        ) {
            desktopFileDialog(openSrtTitle, allowedExtensions = listOf("srt"), initialDirectory = state.lastFolder, onCloseRequest = stateHolder::onFilePickerClosed)
        }
    }
    listOfNotNull(state.videoError, state.osdError, state.srtError).forEach { error ->
        Hint(stringResource(Res.string.file_error, error), MaterialTheme.colors.error, maxLines = 3)
    }
}

@Composable
private fun FileChip(
    title: String,
    fileName: String?,
    isLoading: Boolean,
    hasError: Boolean,
    enabled: Boolean,
    optional: Boolean = false,
    onChange: () -> Unit,
) {
    val accent = when {
        hasError -> MaterialTheme.colors.error
        fileName != null && !isLoading -> Color(0xFF2E7D32)
        optional -> Color.Gray
        else -> Color(0xFFB26A00)
    }
    Surface(
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
        color = accent.copy(alpha = 0.06f),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp).heightIn(min = 32.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp)
            } else {
                Text(
                    when {
                        hasError -> "!"
                        fileName != null -> "✓"
                        else -> "–"
                    },
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
            }
            Text(title, style = MaterialTheme.typography.caption, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Tip(fileName, Modifier.widthIn(max = 240.dp)) {
                Text(
                    fileName ?: stringResource(Res.string.file_none_selected),
                    style = MaterialTheme.typography.body2,
                    color = if (fileName != null) MaterialTheme.colors.onSurface else Color.Gray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                stringResource(Res.string.file_select),
                fontSize = 12.sp,
                maxLines = 1,
                color = if (enabled) MaterialTheme.colors.primary else Color.Gray,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = enabled, onClick = onChange)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClipListSummary(stateHolder: AppStateHolder, windowHeight: Dp) {
    // Null until the user toggles. The choice then sticks for this composition, including a resize.
    var chosenExpanded by remember { mutableStateOf<Boolean?>(null) }
    val list = stateHolder.state.clipList ?: return
    val expanded = chosenExpanded ?: clipListStartsExpanded(windowHeight)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(Res.string.status_folder_loaded, list.folder.displayName(), list.included().size, list.entries.size),
                style = MaterialTheme.typography.body2,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(Res.string.clips_total_duration, formatDuration(list.totalDuration())),
                style = MaterialTheme.typography.caption,
                color = Color.Gray,
                maxLines = 1,
            )
            ClipModeOptions(stateHolder, showHint = false)
            TextButton(
                onClick = { chosenExpanded = !expanded },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    (if (expanded) "▾ " else "▸ ") + stringResource(if (expanded) Res.string.clips_hide_list else Res.string.clips_show_list),
                    fontSize = 12.sp,
                    maxLines = 1,
                )
            }
        }
        if (expanded) ClipListPanel(stateHolder, clipListMaxHeight())
    }
}

internal val PreviewColumnTopPadding = 16.dp
internal val PreviewSectionGap = 14.dp
internal val PreviewFrameControlsReserve = 56.dp
internal val PreviewMinHeight = 200.dp
internal const val PreviewPreferredEmptyFraction = 0.30f
internal val CompactWindowHeight = 800.dp
internal val ClipRowHeight = 32.dp
/** About two and a half compact rows, so the next row peeks and the list scrolls. */
internal val ClipListRowCap = 74.dp

/** Windows shorter than [CompactWindowHeight] open the clip list collapsed. */
internal fun clipListStartsExpanded(windowHeight: Dp): Boolean = windowHeight >= CompactWindowHeight

/**
 * Preview height for the scroll viewport above the pinned export bar.
 * Loaded content takes the space left after the source card and the frame row, and never grows past 16:9.
 */
internal fun constrainedPreviewHeight(viewport: Dp, sourceHeight: Dp, loaded: Boolean, contentWidth: Dp): Dp {
    if (!loaded || sourceHeight <= 0.dp) return viewport * PreviewPreferredEmptyFraction
    val available = viewport - PreviewColumnTopPadding - sourceHeight - PreviewSectionGap - PreviewFrameControlsReserve
    val sixteenNine = contentWidth * (9f / 16f)
    return available.coerceIn(PreviewMinHeight, maxOf(sixteenNine, PreviewMinHeight))
}

/** The expanded clip list scrolls inside this cap instead of growing with the window. */
internal fun clipListMaxHeight(): Dp = ClipListRowCap

@Composable
private fun PreviewSection(stateHolder: AppStateHolder, previewHeight: Dp) {
    val state = stateHolder.state
    val maxFrames = (state.videoInfo?.frameNumber?.toFloat() ?: 1.0f).coerceAtLeast(1.0f)
    val isControlsEnabled = state.videoInfo != null && state.osd != null && state.font != null
    // While burning the slider follows the burn and cannot be dragged.
    val canSeek = isControlsEnabled && !state.isBurning

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
        val sixteenNineWidth = previewHeight * (16f / 9f)
        val frameWidth = if (maxWidth < sixteenNineWidth) maxWidth else sixteenNineWidth
        Box(Modifier.fillMaxWidth().height(previewHeight), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .width(frameWidth)
                .height(previewHeight)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF1A1A1A)),
            contentAlignment = Alignment.Center
        ) {
            if (state.bitmap != null) {
                Image(
                    bitmap = state.bitmap,
                    contentDescription = stringResource(Res.string.preview_content_description),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Text(
                        text = stringResource(Res.string.preview_no_frame),
                        style = MaterialTheme.typography.h6,
                        color = Color.LightGray,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (!isControlsEnabled) {
                            stringResource(Res.string.preview_need_files)
                        } else {
                            stringResource(Res.string.preview_move_slider)
                        },
                        style = MaterialTheme.typography.body2,
                        color = Color.Gray,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        }
        }

        if (state.videoInfo == null || (state.clipList != null && state.previewClipId == null)) return@Column
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FrameStepButton("-10", canSeek && state.selectedFrame > 0) {
                stateHolder.onFrameSelected((state.selectedFrame - 10f).coerceAtLeast(0f))
            }
            FrameStepButton("-1", canSeek && state.selectedFrame > 0) {
                stateHolder.onFrameSelected((state.selectedFrame - 1f).coerceAtLeast(0f))
            }
            Slider(
                value = state.selectedFrame.coerceIn(0f, maxFrames),
                onValueChange = { stateHolder.onFrameSelected(it) },
                valueRange = 0.0f..maxFrames,
                enabled = canSeek,
                modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
            )
            FrameStepButton("+1", canSeek && state.selectedFrame < maxFrames) {
                stateHolder.onFrameSelected((state.selectedFrame + 1f).coerceAtMost(maxFrames))
            }
            FrameStepButton("+10", canSeek && state.selectedFrame < maxFrames) {
                stateHolder.onFrameSelected((state.selectedFrame + 10f).coerceAtMost(maxFrames))
            }
            val currentFrameInt = state.selectedFrame.roundToInt()
            Column(modifier = Modifier.padding(start = 8.dp), horizontalAlignment = Alignment.End) {
                Text(
                    stringResource(Res.string.preview_frame, currentFrameInt, state.videoInfo?.frameNumber ?: 0),
                    style = MaterialTheme.typography.caption,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Text(
                    stringResource(Res.string.preview_time, formatTimestamp(currentFrameInt / (state.videoInfo?.frameRate ?: 30.0))),
                    style = MaterialTheme.typography.caption,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun FrameStepButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.width(52.dp).height(32.dp),
        contentPadding = PaddingValues(0.dp),
    ) {
        Text(label, fontSize = 12.sp)
    }
}

@Composable
private fun OutputSummaryCard(stateHolder: AppStateHolder, onChange: () -> Unit, modifier: Modifier = Modifier) {
    val state = stateHolder.state
    val batch = state.clipList != null && state.batchMode
    val output = stateHolder.outputSize()
    val resolutionChoice = if (state.outputResolution == OutputResolution.Original) {
        stringResource(Res.string.export_resolution_original)
    } else {
        state.outputResolution.label
    }
    SectionCard(modifier) {
        SectionTitle(stringResource(Res.string.output_summary_title))
        Text(
            listOfNotNull(output?.let { stringResource(Res.string.clips_resolution, it.width, it.height) }, resolutionChoice).joinToString(" · "),
            style = MaterialTheme.typography.body1,
            fontWeight = FontWeight.SemiBold,
        )
        Hint(
            stringResource(Res.string.export_simple_summary, state.burnCodec.label, encoderLabel(state.burnEncoder), bitrateLabel(stateHolder)),
            MaterialTheme.colors.onSurface.copy(alpha = 0.7f),
        )
        if (state.clipList != null) {
            Hint(stringResource(if (state.batchMode) Res.string.clips_mode_batch else Res.string.clips_mode_join))
        }
        val modeLabel = when (state.osdExportMode) {
            null -> null
            OsdExportMode.ChromaKey -> Res.string.osd_export_mode_chroma
            OsdExportMode.ProRes4444 -> Res.string.osd_export_mode_prores
            OsdExportMode.Vp9Alpha -> Res.string.osd_export_mode_vp9
            OsdExportMode.PngSequence -> Res.string.osd_export_mode_png
        }
        if (modeLabel != null && !batch) {
            Hint(stringResource(Res.string.output_summary_osd_only, stringResource(modeLabel)), MaterialTheme.colors.primary)
        }
        // The offset is saved across runs, so a leftover nudge must stay visible and undoable here.
        if (state.osdOffsetX != 0 || state.osdOffsetY != 0) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(Res.string.export_simple_offset, state.osdOffsetX, state.osdOffsetY),
                    style = MaterialTheme.typography.caption,
                    color = Color.Gray,
                    modifier = Modifier.weight(1f, fill = false),
                )
                TextButton(onClick = stateHolder::resetOsdOffset, enabled = stateHolder.canEditBurnOptions()) {
                    Text(stringResource(Res.string.export_reset), fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.weight(1f))
        TextButton(
            onClick = onChange,
            enabled = !state.isBurning,
            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
        ) {
            Text(stringResource(Res.string.output_change), fontSize = 12.sp, maxLines = 1)
        }
    }
}

@Composable
private fun AdvancedSection(stateHolder: AppStateHolder, modifier: Modifier = Modifier) {
    val state = stateHolder.state
    val expanded = state.advancedMode
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Divider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .clickable(enabled = !state.isBurning) { stateHolder.setAdvancedMode(!expanded) }
                .padding(vertical = 8.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                (if (expanded) "▾  " else "▸  ") +
                    stringResource(if (expanded) Res.string.export_hide_advanced else Res.string.export_show_advanced),
                style = MaterialTheme.typography.subtitle1,
                fontWeight = FontWeight.SemiBold,
                color = if (state.isBurning) Color.Gray else MaterialTheme.colors.primary,
            )
        }
        if (!expanded) {
            Hint(stringResource(Res.string.advanced_hint))
            return@Column
        }
        if (!stateHolder.canEditBurnOptions() && !state.isBurning) {
            Hint(stringResource(Res.string.export_options_disabled_hint))
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val output: @Composable () -> Unit = { OutputOptionsGroup(stateHolder) }
            val osd: @Composable () -> Unit = { OsdOptionsGroup(stateHolder) }
            val clips: @Composable () -> Unit = {
                if (state.clipList != null) {
                    AdvancedGroup(stringResource(Res.string.advanced_clips_title)) {
                        ClipModeOptions(stateHolder, fillWidth = true)
                    }
                }
            }
            val srt: @Composable () -> Unit = {
                AdvancedGroup(stringResource(Res.string.srt_title)) { SrtOverlayOptions(stateHolder) }
            }
            val details: @Composable () -> Unit = { DetailsGroup(stateHolder) }
            if (maxWidth >= 760.dp) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        output()
                        clips()
                        details()
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        osd()
                        srt()
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    output()
                    clips()
                    osd()
                    srt()
                    details()
                }
            }
        }
    }
}

@Composable
private fun AdvancedGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    SectionCard(Modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.subtitle2, fontWeight = FontWeight.Bold)
        content()
    }
}

@Composable
private fun DetailsGroup(stateHolder: AppStateHolder) {
    val state = stateHolder.state
    AdvancedGroup(stringResource(Res.string.details_title)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (state.videoInfo != null) {
            val codec = state.videoInfo.codec
            val codecLabel = if (codec == "unknown") stringResource(Res.string.codec_unknown) else codec
            Text(stringResource(Res.string.details_video), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.caption)
            Text(stringResource(Res.string.details_resolution, state.videoInfo.width, state.videoInfo.height), style = MaterialTheme.typography.body2)
            Text(stringResource(Res.string.details_frame_rate, "%.2f".format(state.videoInfo.frameRate)), style = MaterialTheme.typography.body2)
            Text(stringResource(Res.string.details_total_frames, state.videoInfo.frameNumber), style = MaterialTheme.typography.body2)
            Text(stringResource(Res.string.details_duration, formatDuration(state.videoInfo.duration)), style = MaterialTheme.typography.body2)
            Text(stringResource(Res.string.details_codec, codecLabel), style = MaterialTheme.typography.body2)
        }
        if (state.osd != null) {
            Text(stringResource(Res.string.details_osd), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.caption)
            Text(stringResource(Res.string.details_firmware, state.osd.fcFirmware), style = MaterialTheme.typography.body2)
            Text(stringResource(Res.string.details_recorded_frames, state.osd.frames.size), style = MaterialTheme.typography.body2)
            Text(stringResource(Res.string.details_osd_duration, formatDuration(state.osd.duration)), style = MaterialTheme.typography.body2)
        }
        if (state.videoInfo == null && state.osd == null) {
            Hint(stringResource(Res.string.details_empty))
        }
        }
    }
}

@Composable
private fun OutputOptionsGroup(stateHolder: AppStateHolder) {
    val state = stateHolder.state
    val preferencesEnabled = !state.isBurning
    val probeEncoders = state.videoInfo != null || state.clipList != null
    AdvancedGroup(stringResource(Res.string.output_summary_title)) {
        OutputResolutionPicker(stateHolder, preferencesEnabled)

        Text(stringResource(Res.string.export_codec), style = MaterialTheme.typography.caption)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VideoCodec.entries.forEach { codec ->
                EncoderChoiceButton(
                    label = codec.label,
                    selected = state.burnCodec == codec,
                    enabled = preferencesEnabled,
                    onClick = { stateHolder.setBurnCodec(codec) },
                )
            }
        }
        Hint(stringResource(Res.string.export_codec_hint))

        Text(bitrateLabel(stateHolder), style = MaterialTheme.typography.caption)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = state.burnBitrateAuto,
                onCheckedChange = stateHolder::setBurnBitrateAuto,
                enabled = preferencesEnabled,
            )
            Text(stringResource(Res.string.export_bitrate_auto), style = MaterialTheme.typography.body2)
        }
        Slider(
            value = state.burnBitrateMbps.toFloat(),
            onValueChange = { stateHolder.setBurnBitrateMbps(it.roundToInt()) },
            valueRange = 1f..80f,
            enabled = preferencesEnabled && !state.burnBitrateAuto,
        )
        Hint(stringResource(Res.string.export_bitrate_hint))

        EncoderPicker(stateHolder, preferencesEnabled && probeEncoders)
    }
}

@Composable
private fun OsdOptionsGroup(stateHolder: AppStateHolder) {
    val state = stateHolder.state
    val controlsEnabled = stateHolder.canEditBurnOptions()
    val speedFactor = if (state.videoInfo != null && state.osd != null) {
        osdPlaybackSpeedFactor(state.videoInfo.duration, state.osd.duration, state.adjustOsdPlaybackSpeed)
    } else {
        1.0
    }
    AdvancedGroup(stringResource(Res.string.advanced_osd_title)) {
        if (state.clipList == null || !state.batchMode) {
            OsdExportModeRow(stateHolder)
        }

        Text(stringResource(Res.string.export_offset_x, state.osdOffsetX), style = MaterialTheme.typography.caption)
        Slider(
            value = state.osdOffsetX.toFloat(),
            onValueChange = { stateHolder.setOsdOffset(it.roundToInt(), state.osdOffsetY) },
            valueRange = OSD_OFFSET_MIN.toFloat()..OSD_OFFSET_MAX.toFloat(),
            enabled = controlsEnabled,
        )
        Text(stringResource(Res.string.export_offset_y, state.osdOffsetY), style = MaterialTheme.typography.caption)
        Slider(
            value = state.osdOffsetY.toFloat(),
            onValueChange = { stateHolder.setOsdOffset(state.osdOffsetX, it.roundToInt()) },
            valueRange = OSD_OFFSET_MIN.toFloat()..OSD_OFFSET_MAX.toFloat(),
            enabled = controlsEnabled,
        )
        if (state.clipList != null) {
            Hint(stringResource(Res.string.offset_global_hint))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = stateHolder::centerOsd, enabled = controlsEnabled) {
                Text(stringResource(Res.string.export_center), fontSize = 12.sp)
            }
            OutlinedButton(onClick = stateHolder::resetOsdOffset, enabled = controlsEnabled) {
                Text(stringResource(Res.string.export_reset), fontSize = 12.sp)
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = state.adjustOsdPlaybackSpeed,
                onCheckedChange = stateHolder::setAdjustOsdPlaybackSpeed,
                enabled = !state.isBurning,
            )
            Text(stringResource(Res.string.export_correct_speed), style = MaterialTheme.typography.body2)
        }
        Hint(stringResource(Res.string.export_speed_hint, "%.3f".format(speedFactor)))
    }
}

@Composable
private fun ExportSection(stateHolder: AppStateHolder) {
    val state = stateHolder.state
    val batch = state.clipList != null && state.batchMode
    val exportingOsd = state.osdExportMode != null && !batch
    val canBurn = stateHolder.canStartBurn()
    val saveTitle = stringResource(Res.string.dialog_save_video)
    val saveOsdTitle = stringResource(Res.string.dialog_save_osd)
    val savePngTitle = stringResource(Res.string.dialog_save_osd_png)
    val batchOutputTitle = stringResource(Res.string.dialog_batch_output)
    val noSpaceTitle = stringResource(Res.string.osd_export_png_no_space_title)
    val confirmTitle = stringResource(Res.string.osd_export_png_confirm_title)
    // Save next to the source clip, not in whatever folder the app was started from.
    val outputFolder = state.selectedMp4?.parent ?: stateHolder.suggestedBatchOutputDir() ?: state.lastFolder
    val enabled = if (exportingOsd) stateHolder.canStartOsdExport() else canBurn

    val startExport = {
        if (batch) {
            desktopFolderDialog(
                title = batchOutputTitle,
                initialDirectory = stateHolder.suggestedBatchOutputDir(),
            ) { path ->
                if (path != null) stateHolder.startBurn(path)
            }
        } else if (!exportingOsd) {
            desktopSaveDialog(stateHolder.suggestedOutputName(), saveTitle, initialDirectory = outputFolder) { path ->
                if (path != null) stateHolder.startBurn(path)
            }
        } else if (state.osdExportMode == OsdExportMode.PngSequence) {
            desktopPngSequenceDialog(stateHolder.suggestedOsdExportName(), savePngTitle) { path ->
                if (path == null) return@desktopPngSequenceDialog
                val space = stateHolder.pngExportSpace(path) ?: return@desktopPngSequenceDialog
                if (!space.enough) {
                    javax.swing.JOptionPane.showMessageDialog(
                        null,
                        uiText(
                            Res.string.osd_export_png_no_space,
                            formatByteSize(space.requiredBytes),
                            formatByteSize(space.availableBytes),
                        ),
                        noSpaceTitle,
                        javax.swing.JOptionPane.WARNING_MESSAGE,
                    )
                    return@desktopPngSequenceDialog
                }
                val confirm = javax.swing.JOptionPane.showConfirmDialog(
                    null,
                    uiText(
                        Res.string.osd_export_png_confirm,
                        formatByteSize(space.requiredBytes),
                        space.requiredBytes.toString(),
                        formatByteSize(space.availableBytes),
                        space.availableBytes.toString(),
                    ),
                    confirmTitle,
                    javax.swing.JOptionPane.OK_CANCEL_OPTION,
                    javax.swing.JOptionPane.WARNING_MESSAGE,
                )
                if (confirm == javax.swing.JOptionPane.OK_OPTION) stateHolder.startOsdExport(path)
            }
        } else {
            desktopSaveDialog(
                stateHolder.suggestedOsdExportName(),
                saveOsdTitle,
                defaultExtension = stateHolder.osdExportDefaultExtension(),
                initialDirectory = outputFolder,
            ) { path ->
                if (path != null) stateHolder.startOsdExport(path)
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.isBurning) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LinearProgressIndicator(
                    progress = state.burnProgress.coerceIn(0f, 1f),
                    modifier = Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(5.dp)),
                )
                OutlinedButton(onClick = stateHolder::cancelBurn, modifier = Modifier.heightIn(min = 44.dp)) {
                    Text(stringResource(Res.string.export_cancel), fontSize = 14.sp)
                }
            }
        } else {
            Button(
                onClick = startExport,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(
                    stringResource(
                        when {
                            batch -> Res.string.batch_start
                            exportingOsd -> Res.string.osd_export_button
                            else -> Res.string.export_burn_primary
                        },
                    ),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (!state.isBurning && !enabled) {
            val list = state.clipList
            // First missing piece, checked like canStartBurn: source files first, then the font.
            val blocker = when {
                state.isScanningClips || exportingOsd -> null
                list != null && list.included().isEmpty() -> Res.string.burn_no_clips_selected
                list != null && !batch && list.included().any { it.info.osd == null } -> Res.string.burn_multiclip_no_osd
                list != null && !batch && list.included().any { it.info.videoInfo == null } -> Res.string.status_no_video
                list != null && !batch && !list.canBurn(state.adaptResolution) -> Res.string.burn_multiclip_mismatch
                list == null && (state.selectedMp4 == null || state.videoInfo == null) -> Res.string.status_no_video
                list == null && state.osd == null -> Res.string.status_no_osd
                state.font == null -> Res.string.status_no_font
                else -> null
            }
            blocker?.let {
                Text(
                    stringResource(it),
                    style = MaterialTheme.typography.body2,
                    color = Color.Gray,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        if (!state.isBurning && state.burnMessage != null) {
            LinearProgressIndicator(
                progress = state.burnProgress.coerceIn(0f, 1f),
                modifier = Modifier.fillMaxWidth()
            )
        }
        state.burnMessage?.let { message ->
            Text(text = message, style = MaterialTheme.typography.body2, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        if (!state.isBurning) state.lastOutput?.let { out ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Tip(out.toString(), Modifier.weight(1f, fill = false)) {
                    Text(
                        out.toString(),
                        style = MaterialTheme.typography.caption,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                // A PNG export writes a folder: "open" shows it, "show in folder" shows its parent.
                OutlinedButton(onClick = { openWithSystem(out, stateHolder) }) {
                    Text(stringResource(Res.string.open_output), fontSize = 12.sp, maxLines = 1)
                }
                out.parent?.let { folder ->
                    TextButton(onClick = { openWithSystem(folder, stateHolder) }) {
                        Text(stringResource(Res.string.burn_open_folder), fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
        }
        state.burnError?.let { error ->
            // Selectable so the ffmpeg tail can be pasted into a bug report.
            SelectionContainer(Modifier.heightIn(max = 72.dp).verticalScroll(rememberScrollState())) {
                Text(text = error, style = MaterialTheme.typography.caption, color = MaterialTheme.colors.error)
            }
        }
    }
}

@Composable
private fun StatusCaption(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    overflow: TextOverflow = TextOverflow.Ellipsis,
) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.caption,
        color = color,
        fontWeight = fontWeight,
        maxLines = 1,
        softWrap = false,
        overflow = overflow,
    )
}

@Composable
private fun StatusBar(
    stateHolder: AppStateHolder,
    modifier: Modifier = Modifier
) {
    val state = stateHolder.state
    val captionStyle = MaterialTheme.typography.caption
    val errorColor = MaterialTheme.colors.error

    Surface(modifier = modifier, color = MaterialTheme.colors.surface) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth >= 1000.dp
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val spinner = state.isBurning || state.isScanningClips ||
                        (state.isParsingOsd && state.uiError == null && state.burnError == null && state.clipFolderError == null)
                    val (message, color) = when {
                        state.uiError != null -> state.uiError to errorColor
                        state.isBurning -> (state.burnMessage ?: stringResource(Res.string.status_exporting)) to Color.Unspecified
                        state.burnError != null -> stringResource(Res.string.status_export_error, state.burnError) to errorColor
                        state.clipFolderError != null -> stringResource(Res.string.file_error, state.clipFolderError) to errorColor
                        state.isScanningClips -> stringResource(Res.string.status_scanning_clips) to Color.Unspecified
                        state.clipList != null -> stringResource(
                            Res.string.status_folder_loaded,
                            state.clipList.folder.displayName(),
                            state.clipList.included().size,
                            state.clipList.entries.size,
                        ) to Color.Unspecified
                        state.isParsingOsd -> stringResource(Res.string.status_parsing_osd) to Color.Unspecified
                        state.osdError != null -> stringResource(Res.string.status_osd_error, state.osdError) to errorColor
                        state.fontError != null -> stringResource(Res.string.status_font_error, state.fontError) to errorColor
                        state.videoError != null -> stringResource(Res.string.status_video_error, state.videoError) to errorColor
                        state.selectedMp4 != null -> stringResource(Res.string.status_video_loaded, state.selectedMp4.fileName) to Color.Unspecified
                        else -> stringResource(Res.string.status_ready) to Color.Gray
                    }
                    if (spinner && state.uiError == null) {
                        CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp)
                    }
                    Tip(message, Modifier.weight(1f, fill = false)) {
                        Text(message, style = captionStyle, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (state.uiError != null) {
                        TextButton(onClick = stateHolder::dismissUiError, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) {
                            Text(stringResource(Res.string.status_dismiss), fontSize = 11.sp, maxLines = 1)
                        }
                    }
                }

                if (wide) {
                    val videoInfo = state.videoInfo
                    val osdStatus = state.osd?.fcFirmware?.toString() ?: stringResource(Res.string.status_no_osd)
                    val fontStatus = when {
                        state.fontError != null -> stringResource(Res.string.status_font_error_short)
                        state.font != null -> stringResource(Res.string.status_font_ok)
                        else -> stringResource(Res.string.status_no_font)
                    }
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End) {
                        val readoutGap = Modifier.padding(end = 16.dp)
                        StatusCaption(
                            stringResource(
                                Res.string.status_video,
                                if (videoInfo != null) "${videoInfo.width}x${videoInfo.height}" else stringResource(Res.string.status_no_video),
                            ),
                            modifier = Modifier.weight(2f, fill = false).then(if (videoInfo == null) readoutGap else Modifier),
                            color = Color.Gray,
                        )
                        if (videoInfo != null) {
                            // Unweighted, so the fps stays whole when the bar is narrow.
                            StatusCaption(" @ ${"%.0f".format(videoInfo.frameRate)}fps", modifier = readoutGap, color = Color.Gray)
                        }
                        StatusCaption(
                            stringResource(Res.string.status_osd, osdStatus),
                            modifier = Modifier.weight(1f, fill = false).then(readoutGap),
                            color = Color.Gray,
                        )
                        StatusCaption(
                            stringResource(Res.string.status_font, fontStatus),
                            modifier = Modifier.weight(1f, fill = false),
                            color = if (state.fontError != null) errorColor else Color.Gray,
                        )
                    }
                }
                Text(stringResource(Res.string.status_frame, state.selectedFrame.roundToInt()), style = captionStyle, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
private fun FileDropArea(stateHolder: AppStateHolder, content: @Composable () -> Unit) {
    var dragging by remember { mutableStateOf(false) }
    val target = remember(stateHolder) {
        object : DragAndDropTarget {
            override fun onEntered(event: DragAndDropEvent) {
                dragging = true
            }

            override fun onExited(event: DragAndDropEvent) {
                dragging = false
            }

            override fun onEnded(event: DragAndDropEvent) {
                dragging = false
            }

            override fun onDrop(event: DragAndDropEvent): Boolean {
                dragging = false
                val paths = pathsFromTransferable(event.awtTransferable)
                if (paths.isEmpty()) return false
                stateHolder.openPaths(paths)
                return true
            }
        }
    }
    Box(
        modifier = Modifier.fillMaxSize().dragAndDropTarget(
            shouldStartDragAndDrop = { event ->
                !stateHolder.state.isBurning &&
                    event.awtTransferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor)
            },
            target = target,
        )
    ) {
        content()
        if (dragging) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colors.primary.copy(alpha = 0.15f))
                    .border(3.dp, MaterialTheme.colors.primary, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Surface(shape = RoundedCornerShape(8.dp), elevation = 6.dp) {
                    Text(
                        stringResource(Res.string.drop_overlay),
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                        style = MaterialTheme.typography.subtitle1,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun PathEntry(enabled: Boolean, onOpen: (String) -> Unit, onCancel: () -> Unit) {
    var text by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text(stringResource(Res.string.open_path_label), fontSize = 12.sp) },
            singleLine = true,
            enabled = enabled,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { onOpen(text) }),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onOpen(text) }, enabled = enabled) {
                Text(stringResource(Res.string.open_path_open), fontSize = 12.sp)
            }
            TextButton(onClick = onCancel) {
                Text(stringResource(Res.string.open_path_cancel), fontSize = 12.sp)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SrtOverlayOptions(stateHolder: AppStateHolder) {
    val state = stateHolder.state
    val options = state.srtOptions
    val enabled = !state.isBurning && state.srt != null
    val distanceEnabled = enabled && state.srt.hasDistance
    val debugEnabled = enabled && state.srt.hasDebugFields

    Text(
        text = if (state.srt == null) {
            stringResource(Res.string.srt_hint)
        } else if (state.srt.hasDistance) {
            pluralStringResource(Res.plurals.srt_cues_with_distance, state.srt.cues.size, state.srt.cues.size)
        } else {
            pluralStringResource(Res.plurals.srt_cues_without_distance, state.srt.cues.size, state.srt.cues.size)
        },
        style = MaterialTheme.typography.caption,
        color = Color.Gray
    )
    Text(stringResource(Res.string.srt_position_x, "%.1f".format(options.xPercent)), style = MaterialTheme.typography.caption)
    Slider(
        value = options.xPercent,
        onValueChange = { stateHolder.setSrtOptions(options.copy(xPercent = it)) },
        valueRange = 0f..100f,
        enabled = enabled,
    )
    Text(stringResource(Res.string.srt_position_y, "%.1f".format(options.yPercent)), style = MaterialTheme.typography.caption)
    Slider(
        value = options.yPercent,
        onValueChange = { stateHolder.setSrtOptions(options.copy(yPercent = it)) },
        valueRange = 0f..100f,
        enabled = enabled,
    )
    Text(stringResource(Res.string.srt_scale, "%.0f".format(options.scale)), style = MaterialTheme.typography.caption)
    Slider(
        value = options.scale,
        onValueChange = { stateHolder.setSrtOptions(options.copy(scale = it)) },
        valueRange = 10f..60f,
        enabled = enabled,
    )
    OutlinedButton(onClick = stateHolder::resetSrtPlacement, enabled = enabled) {
        Text(stringResource(Res.string.srt_reset_position), fontSize = 12.sp)
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        SrtFieldCheckbox(stringResource(Res.string.srt_field_time), options.showTime, enabled) { stateHolder.setSrtOptions(options.copy(showTime = it)) }
        SrtFieldCheckbox(stringResource(Res.string.srt_field_sky_battery), options.showSkyBattery, enabled) { stateHolder.setSrtOptions(options.copy(showSkyBattery = it)) }
        SrtFieldCheckbox(stringResource(Res.string.srt_field_ground_battery), options.showGroundBattery, enabled) { stateHolder.setSrtOptions(options.copy(showGroundBattery = it)) }
        SrtFieldCheckbox(stringResource(Res.string.srt_field_signal), options.showSignal, enabled) { stateHolder.setSrtOptions(options.copy(showSignal = it)) }
        SrtFieldCheckbox(stringResource(Res.string.srt_field_latency), options.showLatency, enabled) { stateHolder.setSrtOptions(options.copy(showLatency = it)) }
        SrtFieldCheckbox(stringResource(Res.string.srt_field_bitrate), options.showBitrate, enabled) { stateHolder.setSrtOptions(options.copy(showBitrate = it)) }
        SrtFieldCheckbox(stringResource(Res.string.srt_field_distance), options.showDistance, distanceEnabled) {
            stateHolder.setSrtOptions(options.copy(showDistance = it))
        }
        SrtFieldCheckbox(stringResource(Res.string.srt_field_mcs), options.showMcs, debugEnabled) {
            stateHolder.setSrtOptions(options.copy(showMcs = it))
        }
        SrtFieldCheckbox(stringResource(Res.string.srt_field_snr), options.showSnr, debugEnabled) {
            stateHolder.setSrtOptions(options.copy(showSnr = it))
        }
        SrtFieldCheckbox(stringResource(Res.string.srt_field_temp), options.showTemp, debugEnabled) {
            stateHolder.setSrtOptions(options.copy(showTemp = it))
        }
    }
}

@Composable
private fun SrtFieldCheckbox(label: String, checked: Boolean, enabled: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.width(170.dp)) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
        Text(label, style = MaterialTheme.typography.body2, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun bitrateLabel(stateHolder: AppStateHolder): String {
    val state = stateHolder.state
    if (!state.burnBitrateAuto) return stringResource(Res.string.export_bitrate, state.burnBitrateMbps)
    val known = (state.clipList?.included()?.firstNotNullOfOrNull { it.info.videoInfo } ?: state.videoInfo) != null
    return if (known) {
        stringResource(Res.string.export_bitrate_auto_value, stateHolder.effectiveBitrateMbps())
    } else {
        stringResource(Res.string.export_bitrate_auto_pending)
    }
}

@Composable
private fun encoderLabel(preference: BurnEncoderPreference): String = when (preference) {
    BurnEncoderPreference.Auto -> stringResource(Res.string.export_encoder_auto)
    BurnEncoderPreference.Software -> stringResource(Res.string.export_encoder_software)
    is BurnEncoderPreference.Hardware -> stringResource(preference.kind.labelResource())
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OutputResolutionPicker(stateHolder: AppStateHolder, enabled: Boolean) {
    val state = stateHolder.state
    Text(stringResource(Res.string.export_resolution), style = MaterialTheme.typography.caption)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutputResolution.entries.forEach { resolution ->
            EncoderChoiceButton(
                label = if (resolution == OutputResolution.Original) stringResource(Res.string.export_resolution_original) else resolution.label,
                selected = state.outputResolution == resolution,
                enabled = enabled,
                onClick = { stateHolder.setOutputResolution(resolution) },
            )
        }
    }
    val output = stateHolder.outputSize()
    Text(
        if (output != null) {
            stringResource(Res.string.export_resolution_output, output.width, output.height)
        } else {
            stringResource(Res.string.export_resolution_hint)
        },
        style = MaterialTheme.typography.caption,
        color = Color.Gray,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EncoderPicker(stateHolder: AppStateHolder, enabled: Boolean) {
    val state = stateHolder.state
    Text(stringResource(Res.string.export_encoder), style = MaterialTheme.typography.caption)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        EncoderChoiceButton(
            label = stringResource(Res.string.export_encoder_auto),
            selected = state.burnEncoder is BurnEncoderPreference.Auto,
            enabled = enabled,
            onClick = { stateHolder.setBurnEncoder(BurnEncoderPreference.Auto) },
        )
        EncoderChoiceButton(
            label = stringResource(Res.string.export_encoder_software),
            selected = state.burnEncoder is BurnEncoderPreference.Software,
            enabled = enabled,
            onClick = { stateHolder.setBurnEncoder(BurnEncoderPreference.Software) },
        )
        state.burnHardwareOptions.forEach { kind ->
            EncoderChoiceButton(
                label = stringResource(kind.labelResource()),
                selected = (state.burnEncoder as? BurnEncoderPreference.Hardware)?.kind == kind,
                enabled = enabled,
                onClick = { stateHolder.setBurnEncoder(BurnEncoderPreference.Hardware(kind)) },
            )
        }
    }
    Text(
        text = stringResource(Res.string.export_encoder_hint),
        style = MaterialTheme.typography.caption,
        color = Color.Gray,
    )
    if (state.burnHardwareProbePending) {
        Text(stringResource(Res.string.export_encoder_probing), style = MaterialTheme.typography.caption, color = Color.Gray)
    } else {
        state.burnHardwareNote?.let { note ->
            Text(note, style = MaterialTheme.typography.caption, color = Color.Gray)
        }
    }
}

@Composable
private fun EncoderChoiceButton(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.outlinedButtonColors(
            backgroundColor = if (selected) MaterialTheme.colors.primary.copy(alpha = 0.2f) else Color.Transparent,
        ),
    ) {
        Text(label, fontSize = 12.sp)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OsdExportModeRow(stateHolder: AppStateHolder) {
    val state = stateHolder.state
    val enabled = !state.isBurning
    val colorTitle = stringResource(Res.string.osd_export_choose_color_title)
    Text(stringResource(Res.string.osd_export_mode), style = MaterialTheme.typography.caption)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(
            null to Res.string.osd_export_mode_burn,
            OsdExportMode.ChromaKey to Res.string.osd_export_mode_chroma,
            OsdExportMode.ProRes4444 to Res.string.osd_export_mode_prores,
            OsdExportMode.Vp9Alpha to Res.string.osd_export_mode_vp9,
            OsdExportMode.PngSequence to Res.string.osd_export_mode_png,
        ).forEach { (mode, label) ->
            OutlinedButton(
                onClick = { stateHolder.setOsdExportMode(mode) },
                enabled = enabled,
                colors = if (state.osdExportMode == mode) {
                    ButtonDefaults.outlinedButtonColors(backgroundColor = MaterialTheme.colors.primary.copy(alpha = 0.18f))
                } else {
                    ButtonDefaults.outlinedButtonColors()
                },
            ) {
                Text(stringResource(label), fontSize = 12.sp)
            }
        }
    }
    if (state.osdExportMode == OsdExportMode.ChromaKey) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(24.dp)
                    .height(24.dp)
                    .background(Color(state.osdChromaColor))
                    .border(1.dp, Color.Gray),
            )
            Text(chromaHex(state.osdChromaColor), style = MaterialTheme.typography.caption, fontFamily = FontFamily.Monospace)
            OutlinedButton(
                onClick = {
                    val chosen = javax.swing.JColorChooser.showDialog(
                        null,
                        colorTitle,
                        java.awt.Color(state.osdChromaColor, true),
                    )
                    if (chosen != null) stateHolder.setOsdChromaColor(chosen.rgb)
                },
                enabled = enabled,
            ) {
                Text(stringResource(Res.string.osd_export_choose_color), fontSize = 12.sp)
            }
        }
    }
    if (state.osdExportMode == OsdExportMode.PngSequence) {
        val bytes = stateHolder.estimatedPngSequenceBytes()
        if (bytes != null) {
            Text(
                text = stringResource(Res.string.osd_export_png_estimate, formatByteSize(bytes)),
                style = MaterialTheme.typography.caption,
                color = Color.Gray,
            )
        }
    }
}


internal fun formatDuration(duration: Duration): String {
    val totalSeconds = duration.seconds
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%02d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}

private fun formatTimestamp(secondsDouble: Double): String {
    val totalMillis = (secondsDouble * 1000).toLong().coerceAtLeast(0L)
    val minutes = (totalMillis / 60000)
    val seconds = (totalMillis % 60000) / 1000
    val millis = totalMillis % 1000
    return "%02d:%02d.%03d".format(minutes, seconds, millis)
}

private fun chromaHex(argb: Int): String = "#%08X".format(argb.toLong() and 0xFFFFFFFFL)
