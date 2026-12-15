package dev.grogdunn.kwalksnailosd

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.Button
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
import androidx.compose.material.Card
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

                    App(stateHolder = stateHolder)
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

private val INSPECTOR_WIDTH = 360.dp
private val WIDE_LAYOUT_MIN = 1000.dp

@Composable
fun App(stateHolder: AppStateHolder = remember { AppStateHolder() }) {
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

    MaterialTheme {
        FileDropArea(stateHolder) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val wide = maxWidth >= WIDE_LAYOUT_MIN
                Column(modifier = Modifier.fillMaxSize()) {
                    if (wide) {
                        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                SourceToolbar(stateHolder)
                                Divider()
                                VideoPreviewAndControls(stateHolder, Modifier.weight(1f).fillMaxWidth())
                            }
                            Divider(modifier = Modifier.fillMaxHeight().width(1.dp))
                            Column(
                                modifier = Modifier
                                    .width(INSPECTOR_WIDTH)
                                    .fillMaxHeight()
                                    .background(MaterialTheme.colors.background)
                            ) {
                                ScrollingPane(Modifier.weight(1f).fillMaxWidth()) {
                                    Inspector(stateHolder)
                                }
                                Divider()
                                ActionBar(stateHolder)
                            }
                        }
                    } else {
                        SourceToolbar(stateHolder)
                        Divider()
                        ScrollingPane(Modifier.weight(1f).fillMaxWidth().background(MaterialTheme.colors.background)) {
                            // The end padding keeps the scrollbar off the dark preview, where its thumb is invisible.
                            VideoPreviewAndControls(stateHolder, Modifier.fillMaxWidth().padding(end = 12.dp).height(340.dp))
                            Inspector(stateHolder)
                        }
                        Divider()
                        ActionBar(stateHolder)
                    }

                    Divider(modifier = Modifier.fillMaxWidth().height(1.dp))
                    StatusBar(
                        stateHolder = stateHolder,
                        modifier = Modifier.fillMaxWidth().height(30.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ScrollingPane(modifier: Modifier, content: @Composable () -> Unit) {
    val scrollState = rememberScrollState()
    Box(modifier = modifier) {
        Column(modifier = Modifier.fillMaxWidth().verticalScroll(scrollState)) {
            content()
        }
        VerticalScrollbar(
            adapter = rememberScrollbarAdapter(scrollState),
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
        )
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SourceToolbar(stateHolder: AppStateHolder) {
    val state = stateHolder.state
    val openVideoTitle = stringResource(Res.string.dialog_open_video)
    val openFolderTitle = stringResource(Res.string.dialog_open_folder)
    val openVideosTitle = stringResource(Res.string.dialog_open_videos)
    val videoListing = FolderVideoListing(
        title = stringResource(Res.string.folder_chooser_videos),
        emptyLabel = stringResource(Res.string.folder_chooser_no_videos),
    )
    var pathEntryOpen by remember { mutableStateOf(false) }
    val sourcesEnabled = !state.isBurning && !state.isScanningClips

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colors.surface)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Button(
                onClick = { openVideoDialog(openVideoTitle, stateHolder) },
                enabled = !state.isBurning,
            ) {
                ToolbarLabel(stringResource(Res.string.menu_open_video))
            }
            OutlinedButton(
                onClick = { desktopFolderDialog(openFolderTitle, initialDirectory = state.lastFolder, videoListing = videoListing) { stateHolder.onFolderPicked(it) } },
                enabled = sourcesEnabled,
            ) {
                ToolbarLabel(stringResource(Res.string.clips_open_folder))
            }
            OutlinedButton(
                onClick = {
                    desktopMultiFileDialog(title = openVideosTitle, allowedExtensions = listOf("mp4"), initialDirectory = state.lastFolder) {
                        stateHolder.onFilesPicked(it)
                    }
                },
                enabled = sourcesEnabled,
            ) {
                ToolbarLabel(stringResource(Res.string.clips_open_files))
            }
            OutlinedButton(
                onClick = { pathEntryOpen = !pathEntryOpen },
                enabled = sourcesEnabled,
            ) {
                ToolbarLabel(stringResource(Res.string.clips_open_path))
            }
        }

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

        SourceChips(state)
    }
}

@Composable
private fun ToolbarLabel(text: String) {
    Text(text, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

private fun openVideoDialog(title: String, stateHolder: AppStateHolder) {
    desktopFileDialog(title, allowedExtensions = listOf("mp4"), initialDirectory = stateHolder.state.lastFolder, onCloseRequest = stateHolder::onFilePickerClosed)
}

private enum class ChipStatus { Missing, Loading, Ok, Error }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SourceChips(state: AppUiState) {
    val list = state.clipList
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        when {
            state.isScanningClips -> StatusChip(null, stringResource(Res.string.status_scanning_clips), ChipStatus.Loading)
            list != null -> StatusChip(
                label = null,
                value = stringResource(Res.string.status_folder_loaded, list.folder.displayName(), list.included().size, list.entries.size),
                status = if (state.clipFolderError != null) ChipStatus.Error else ChipStatus.Ok,
                error = state.clipFolderError,
            )
            state.selectedMp4 != null || state.selectedOsd != null || state.selectedSrt != null -> {
                FileChip(stringResource(Res.string.file_video_mp4), state.selectedMp4, state.selectedMp4 != null && state.videoInfo == null, state.videoError)
                FileChip(stringResource(Res.string.file_osd_data), state.selectedOsd, state.isParsingOsd, state.osdError)
                if (state.selectedSrt != null) {
                    FileChip(stringResource(Res.string.file_srt), state.selectedSrt, state.isParsingSrt, state.srtError)
                }
            }
        }
    }
}

@Composable
private fun FileChip(label: String, path: java.nio.file.Path?, loading: Boolean, error: String?) {
    StatusChip(
        label = label,
        value = path?.fileName?.toString() ?: stringResource(Res.string.file_none_selected),
        status = when {
            error != null -> ChipStatus.Error
            path == null -> ChipStatus.Missing
            loading -> ChipStatus.Loading
            else -> ChipStatus.Ok
        },
        error = error,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StatusChip(label: String?, value: String, status: ChipStatus, error: String? = null) {
    val dot = when (status) {
        ChipStatus.Missing -> Color.Gray
        ChipStatus.Loading, ChipStatus.Ok -> Color(0xFF2E7D32)
        ChipStatus.Error -> MaterialTheme.colors.error
    }
    val tooltip = error?.let { stringResource(Res.string.file_error, it) } ?: value
    TooltipArea(
        tooltip = {
            Surface(elevation = 4.dp, shape = RoundedCornerShape(4.dp)) {
                Text(tooltip, modifier = Modifier.padding(8.dp).widthIn(max = 420.dp), style = MaterialTheme.typography.caption)
            }
        },
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(dot.copy(alpha = 0.10f))
                .border(1.dp, dot.copy(alpha = 0.35f), RoundedCornerShape(50))
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (status == ChipStatus.Loading) {
                CircularProgressIndicator(modifier = Modifier.size(10.dp), strokeWidth = 1.5.dp)
            } else {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(dot))
            }
            label?.let {
                Text(it, style = MaterialTheme.typography.caption, fontWeight = FontWeight.SemiBold, color = Color.DarkGray, maxLines = 1)
            }
            Text(
                value,
                style = MaterialTheme.typography.caption,
                color = if (status == ChipStatus.Missing) Color.Gray else MaterialTheme.colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 260.dp),
            )
        }
    }
}

@Composable
private fun PathEntry(enabled: Boolean, onOpen: (String) -> Unit, onCancel: () -> Unit) {
    var text by remember { mutableStateOf("") }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text(stringResource(Res.string.open_path_label), fontSize = 12.sp) },
            singleLine = true,
            enabled = enabled,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { onOpen(text) }),
            modifier = Modifier.weight(1f),
        )
        OutlinedButton(onClick = { onOpen(text) }, enabled = enabled) {
            ToolbarLabel(stringResource(Res.string.open_path_open))
        }
        TextButton(onClick = onCancel) {
            ToolbarLabel(stringResource(Res.string.open_path_cancel))
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text = text, style = MaterialTheme.typography.subtitle1, fontWeight = FontWeight.Bold)
}

@Composable
private fun Inspector(stateHolder: AppStateHolder) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 18.dp, top = 12.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SourceSection(stateHolder)
        Divider()
        ExportSection(stateHolder)
        Divider()
        AdvancedSection(stateHolder)
        Divider()
        FontLibraryCard(stateHolder)
    }
}

@Composable
private fun SourceSection(stateHolder: AppStateHolder) {
    val state = stateHolder.state
    val openVideoTitle = stringResource(Res.string.dialog_open_video)
    val openOsdTitle = stringResource(Res.string.dialog_open_osd)
    val openSrtTitle = stringResource(Res.string.dialog_open_srt)
    SectionTitle(stringResource(Res.string.step_source))
    if (state.clipList != null) {
        ClipListPanel(stateHolder)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        FileSelectorCard(
            title = stringResource(Res.string.file_video_mp4),
            fileName = state.selectedMp4?.fileName?.toString(),
            errorMessage = state.videoError,
            enabled = !state.isBurning,
            onSelectClick = { openVideoDialog(openVideoTitle, stateHolder) }
        )
        FileSelectorCard(
            title = stringResource(Res.string.file_osd_data),
            fileName = state.selectedOsd?.fileName?.toString(),
            isLoading = state.isParsingOsd,
            errorMessage = state.osdError,
            enabled = !state.isBurning,
            onSelectClick = {
                desktopFileDialog(openOsdTitle, allowedExtensions = listOf("osd"), initialDirectory = state.lastFolder, onCloseRequest = stateHolder::onFilePickerClosed)
            }
        )
        FileSelectorCard(
            title = stringResource(Res.string.file_srt),
            fileName = state.selectedSrt?.fileName?.toString(),
            isLoading = state.isParsingSrt,
            errorMessage = state.srtError,
            enabled = !state.isBurning,
            onSelectClick = {
                desktopFileDialog(openSrtTitle, allowedExtensions = listOf("srt"), initialDirectory = state.lastFolder, onCloseRequest = stateHolder::onFilePickerClosed)
            }
        )
    }
}

@Composable
private fun TechnicalDetails(state: AppUiState) {
    Text(stringResource(Res.string.details_title), style = MaterialTheme.typography.subtitle2, fontWeight = FontWeight.Bold)
    if (state.videoInfo != null) {
        val codec = state.videoInfo.codec
        val codecLabel = if (codec == "unknown") stringResource(Res.string.codec_unknown) else codec
        DetailsCard(stringResource(Res.string.details_video)) {
            Text(stringResource(Res.string.details_resolution, state.videoInfo.width, state.videoInfo.height), style = MaterialTheme.typography.body2)
            Text(stringResource(Res.string.details_frame_rate, "%.2f".format(state.videoInfo.frameRate)), style = MaterialTheme.typography.body2)
            Text(stringResource(Res.string.details_total_frames, state.videoInfo.frameNumber), style = MaterialTheme.typography.body2)
            Text(stringResource(Res.string.details_duration, formatDuration(state.videoInfo.duration)), style = MaterialTheme.typography.body2)
            Text(stringResource(Res.string.details_codec, codecLabel), style = MaterialTheme.typography.body2)
        }
    }
    if (state.osd != null) {
        DetailsCard(stringResource(Res.string.details_osd)) {
            Text(stringResource(Res.string.details_firmware, state.osd.fcFirmware), style = MaterialTheme.typography.body2)
            Text(stringResource(Res.string.details_recorded_frames, state.osd.frames.size), style = MaterialTheme.typography.body2)
            Text(stringResource(Res.string.details_osd_duration, formatDuration(state.osd.duration)), style = MaterialTheme.typography.body2)
        }
    }
    if (state.videoInfo == null && state.osd == null) {
        Text(text = stringResource(Res.string.details_empty), style = MaterialTheme.typography.caption, color = Color.Gray)
    }
}

@Composable
private fun DetailsCard(title: String, content: @Composable () -> Unit) {
    Card(elevation = 0.dp, modifier = Modifier.fillMaxWidth(), backgroundColor = MaterialTheme.colors.surface) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.caption)
            content()
        }
    }
}

@Composable
private fun ActionBar(stateHolder: AppStateHolder) {
    Box(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colors.surface).padding(horizontal = 14.dp, vertical = 10.dp)) {
        BurnStatusAndButton(stateHolder)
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

    Text(stringResource(Res.string.srt_title), style = MaterialTheme.typography.subtitle2, fontWeight = FontWeight.Bold)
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
    val half = Modifier.fillMaxWidth(0.5f)
    FlowRow {
        CheckboxRow(stringResource(Res.string.srt_field_time), options.showTime, enabled, half) { stateHolder.setSrtOptions(options.copy(showTime = it)) }
        CheckboxRow(stringResource(Res.string.srt_field_sky_battery), options.showSkyBattery, enabled, half) { stateHolder.setSrtOptions(options.copy(showSkyBattery = it)) }
        CheckboxRow(stringResource(Res.string.srt_field_ground_battery), options.showGroundBattery, enabled, half) { stateHolder.setSrtOptions(options.copy(showGroundBattery = it)) }
        CheckboxRow(stringResource(Res.string.srt_field_signal), options.showSignal, enabled, half) { stateHolder.setSrtOptions(options.copy(showSignal = it)) }
        CheckboxRow(stringResource(Res.string.srt_field_latency), options.showLatency, enabled, half) { stateHolder.setSrtOptions(options.copy(showLatency = it)) }
        CheckboxRow(stringResource(Res.string.srt_field_bitrate), options.showBitrate, enabled, half) { stateHolder.setSrtOptions(options.copy(showBitrate = it)) }
        CheckboxRow(stringResource(Res.string.srt_field_distance), options.showDistance, distanceEnabled, half) {
            stateHolder.setSrtOptions(options.copy(showDistance = it))
        }
        CheckboxRow(stringResource(Res.string.srt_field_mcs), options.showMcs, debugEnabled, half) {
            stateHolder.setSrtOptions(options.copy(showMcs = it))
        }
        CheckboxRow(stringResource(Res.string.srt_field_snr), options.showSnr, debugEnabled, half) {
            stateHolder.setSrtOptions(options.copy(showSnr = it))
        }
        CheckboxRow(stringResource(Res.string.srt_field_temp), options.showTemp, debugEnabled, half) {
            stateHolder.setSrtOptions(options.copy(showTemp = it))
        }
    }
}

private val OSD_EXPORT_MODES = listOf(
    null to Res.string.osd_export_mode_burn,
    OsdExportMode.ChromaKey to Res.string.osd_export_mode_chroma,
    OsdExportMode.ProRes4444 to Res.string.osd_export_mode_prores,
    OsdExportMode.Vp9Alpha to Res.string.osd_export_mode_vp9,
    OsdExportMode.PngSequence to Res.string.osd_export_mode_png,
)

@Composable
private fun ExportSection(stateHolder: AppStateHolder) {
    val state = stateHolder.state
    val controlsEnabled = stateHolder.canEditBurnOptions()
    val probeEncoders = state.videoInfo != null || state.clipList != null
    LaunchedEffect(state.burnCodec, probeEncoders) {
        if (probeEncoders) stateHolder.refreshBurnEncoders()
    }
    val batch = state.clipList != null && state.batchMode

    SectionTitle(stringResource(Res.string.step_export))
    if (!controlsEnabled && !state.isBurning) {
        Text(stringResource(Res.string.export_options_disabled_hint), style = MaterialTheme.typography.caption, color = Color.Gray)
    }
    if (state.clipList != null) {
        ClipModeSelector(stateHolder)
    }
    OutputResolutionPicker(stateHolder, !state.isBurning)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            stringResource(
                Res.string.export_simple_summary,
                state.burnCodec.label,
                encoderLabel(state.burnEncoder),
                bitrateLabel(stateHolder),
            ),
            style = MaterialTheme.typography.caption,
            color = Color.Gray,
        )
        val osdMode = state.osdExportMode
        if (osdMode != null && !batch) {
            Text(
                stringResource(OSD_EXPORT_MODES.first { it.first == osdMode }.second),
                style = MaterialTheme.typography.caption,
                color = MaterialTheme.colors.primary,
            )
        }
    }
    // The offset is saved across runs, so a leftover nudge must stay visible and undoable here.
    if (!state.advancedMode && (state.osdOffsetX != 0 || state.osdOffsetY != 0)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(Res.string.export_simple_offset, state.osdOffsetX, state.osdOffsetY),
                style = MaterialTheme.typography.caption,
                color = Color.Gray,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = stateHolder::resetOsdOffset, enabled = controlsEnabled) {
                Text(stringResource(Res.string.export_reset), fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun AdvancedSection(stateHolder: AppStateHolder) {
    val state = stateHolder.state
    val expanded = state.advancedMode
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .toggleable(value = expanded, onValueChange = stateHolder::setAdvancedMode)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SectionTitle(stringResource(Res.string.step_advanced))
        Spacer(Modifier.weight(1f))
        Text(if (expanded) "▾" else "▸", style = MaterialTheme.typography.subtitle1, color = Color.Gray)
    }
    if (!expanded) return

    val controlsEnabled = stateHolder.canEditBurnOptions()
    val preferencesEnabled = !state.isBurning
    val probeEncoders = state.videoInfo != null || state.clipList != null
    val speedFactor = if (state.videoInfo != null && state.osd != null) {
        osdPlaybackSpeedFactor(state.videoInfo.duration, state.osd.duration, state.adjustOsdPlaybackSpeed)
    } else {
        1.0
    }

    if (state.clipList == null || !state.batchMode) {
        AdvancedGroup { OsdExportModeRow(stateHolder) }
    }

    AdvancedGroup {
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
            Text(text = stringResource(Res.string.offset_global_hint), style = MaterialTheme.typography.caption, color = Color.Gray)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = stateHolder::centerOsd, enabled = controlsEnabled) {
                Text(stringResource(Res.string.export_center), fontSize = 12.sp)
            }
            OutlinedButton(onClick = stateHolder::resetOsdOffset, enabled = controlsEnabled) {
                Text(stringResource(Res.string.export_reset), fontSize = 12.sp)
            }
        }
    }

    AdvancedGroup {
        CheckboxRow(stringResource(Res.string.export_correct_speed), state.adjustOsdPlaybackSpeed, preferencesEnabled, onCheckedChange = stateHolder::setAdjustOsdPlaybackSpeed)
        Text(
            text = stringResource(Res.string.export_speed_hint, "%.3f".format(speedFactor)),
            style = MaterialTheme.typography.caption,
            color = Color.Gray
        )
    }

    AdvancedGroup {
        Text(stringResource(Res.string.export_codec), style = MaterialTheme.typography.caption)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VideoCodec.entries.forEach { codec ->
                EncoderChoiceButton(codec.label, state.burnCodec == codec, preferencesEnabled) { stateHolder.setBurnCodec(codec) }
            }
        }
        Text(stringResource(Res.string.export_codec_hint), style = MaterialTheme.typography.caption, color = Color.Gray)
    }

    AdvancedGroup {
        Text(bitrateLabel(stateHolder), style = MaterialTheme.typography.caption)
        CheckboxRow(stringResource(Res.string.export_bitrate_auto), state.burnBitrateAuto, preferencesEnabled, onCheckedChange = stateHolder::setBurnBitrateAuto)
        Slider(
            value = state.burnBitrateMbps.toFloat(),
            onValueChange = { stateHolder.setBurnBitrateMbps(it.roundToInt()) },
            valueRange = 1f..80f,
            enabled = preferencesEnabled && !state.burnBitrateAuto,
        )
        Text(stringResource(Res.string.export_bitrate_hint), style = MaterialTheme.typography.caption, color = Color.Gray)
    }

    AdvancedGroup { EncoderPicker(stateHolder, preferencesEnabled && probeEncoders) }
    AdvancedGroup { SrtOverlayOptions(stateHolder) }
    AdvancedGroup { TechnicalDetails(state) }
}

@Composable
private fun AdvancedGroup(content: @Composable () -> Unit) {
    Card(
        elevation = 0.dp,
        modifier = Modifier.fillMaxWidth(),
        backgroundColor = Color(0xFFF7F7F9),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E2E6)),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            content()
        }
    }
}

@Composable
private fun CheckboxRow(
    label: String,
    checked: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier.fillMaxWidth(),
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
        Text(label, style = MaterialTheme.typography.body2)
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
        OSD_EXPORT_MODES.forEach { (mode, label) ->
            EncoderChoiceButton(stringResource(label), state.osdExportMode == mode, enabled) { stateHolder.setOsdExportMode(mode) }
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

@Composable
private fun BurnStatusAndButton(stateHolder: AppStateHolder) {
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

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.isBurning || state.burnMessage != null) {
            LinearProgressIndicator(
                progress = state.burnProgress.coerceIn(0f, 1f),
                modifier = Modifier.fillMaxWidth()
            )
        }
        state.burnMessage?.let { message ->
            Text(text = message, style = MaterialTheme.typography.caption, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        if (!state.isBurning) state.lastOutput?.let { out ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                // A PNG export writes a folder: "open" shows it, "show in folder" shows its parent.
                OutlinedButton(onClick = { openWithSystem(out, stateHolder) }, modifier = Modifier.weight(1f)) {
                    ToolbarLabel(stringResource(Res.string.open_output))
                }
                out.parent?.let { folder ->
                    OutlinedButton(onClick = { openWithSystem(folder, stateHolder) }, modifier = Modifier.weight(1f)) {
                        ToolbarLabel(stringResource(Res.string.burn_open_folder))
                    }
                }
            }
        }
        state.burnError?.let { error ->
            // Selectable so the ffmpeg tail can be pasted into a bug report.
            Box(modifier = Modifier.fillMaxWidth().heightIn(max = 96.dp).verticalScroll(rememberScrollState())) {
                SelectionContainer {
                    Text(text = error, style = MaterialTheme.typography.caption, color = MaterialTheme.colors.error)
                }
            }
        }
        val enabled = if (exportingOsd) stateHolder.canStartOsdExport() else canBurn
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
            blocker?.let { Text(stringResource(it), style = MaterialTheme.typography.caption, color = Color.Gray) }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            if (state.isBurning) {
                OutlinedButton(onClick = stateHolder::cancelBurn, modifier = Modifier.fillMaxWidth().height(44.dp)) {
                    Text(stringResource(Res.string.export_cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            } else {
                Button(
                    onClick = {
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
                    },
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                ) {
                    Text(
                        stringResource(
                            when {
                                batch -> Res.string.batch_start
                                exportingOsd -> Res.string.osd_export_button
                                else -> Res.string.export_burn
                            },
                        ),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun FileSelectorCard(
    title: String,
    fileName: String?,
    isLoading: Boolean = false,
    errorMessage: String? = null,
    enabled: Boolean = true,
    onSelectClick: () -> Unit
) {
    Card(
        elevation = 0.dp,
        modifier = Modifier.fillMaxWidth(),
        backgroundColor = MaterialTheme.colors.surface
    ) {
        Column(
            modifier = Modifier.padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = title, style = MaterialTheme.typography.caption, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = fileName ?: stringResource(Res.string.file_none_selected),
                        style = MaterialTheme.typography.body2,
                        color = if (fileName != null) MaterialTheme.colors.onSurface else Color.Gray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                }
                OutlinedButton(
                    onClick = onSelectClick,
                    enabled = enabled,
                    modifier = Modifier.height(32.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                ) {
                    ToolbarLabel(stringResource(Res.string.file_select))
                }
            }
            if (errorMessage != null) {
                Text(
                    text = stringResource(Res.string.file_error, errorMessage),
                    style = MaterialTheme.typography.caption,
                    color = MaterialTheme.colors.error
                )
            }
        }
    }
}

@Composable
private fun VideoPreviewAndControls(
    stateHolder: AppStateHolder,
    modifier: Modifier = Modifier
) {
    val state = stateHolder.state
    val maxFrames = (state.videoInfo?.frameNumber?.toFloat() ?: 1.0f).coerceAtLeast(1.0f)
    val isControlsEnabled = state.videoInfo != null && state.osd != null && state.font != null
    // While burning the slider follows the burn and cannot be dragged.
    val canSeek = isControlsEnabled && !state.isBurning
    val openVideoTitle = stringResource(Res.string.dialog_open_video)
    val nothingLoaded = state.selectedMp4 == null && state.clipList == null && !state.isScanningClips

    Column(
        modifier = modifier
            .background(Color(0xFF141414))
            .padding(12.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF1E1E1E))
                .border(1.dp, Color(0xFF2C2C2C), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (state.bitmap != null) {
                Image(
                    bitmap = state.bitmap,
                    contentDescription = stringResource(Res.string.preview_content_description),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
            } else if (nothingLoaded) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(24.dp).widthIn(max = 520.dp)
                ) {
                    Button(onClick = { openVideoDialog(openVideoTitle, stateHolder) }, enabled = !state.isBurning) {
                        Text(stringResource(Res.string.menu_open_video), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(
                        text = stringResource(Res.string.drop_overlay),
                        style = MaterialTheme.typography.body2,
                        color = Color.Gray,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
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
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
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
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }

        if (nothingLoaded || (state.clipList != null && state.previewClipId == null)) return@Column

        Spacer(modifier = Modifier.height(8.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colors.surface
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                val currentFrameInt = state.selectedFrame.roundToInt()
                val totalFrames = state.videoInfo?.frameNumber ?: 0
                val fps = state.videoInfo?.frameRate ?: 30.0
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(Res.string.preview_frame, currentFrameInt, totalFrames),
                        style = MaterialTheme.typography.caption,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(Res.string.preview_time, formatTimestamp(currentFrameInt / fps)),
                        style = MaterialTheme.typography.caption,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val canBack = canSeek && state.selectedFrame > 0
                    val canForward = canSeek && state.selectedFrame < maxFrames
                    FrameStepButton("-10", canBack) { stateHolder.onFrameSelected((state.selectedFrame - 10f).coerceAtLeast(0f)) }
                    FrameStepButton("-1", canBack) { stateHolder.onFrameSelected((state.selectedFrame - 1f).coerceAtLeast(0f)) }
                    Slider(
                        value = state.selectedFrame.coerceIn(0f, maxFrames),
                        onValueChange = { stateHolder.onFrameSelected(it) },
                        valueRange = 0.0f..maxFrames,
                        enabled = canSeek,
                        modifier = Modifier.weight(1f)
                    )
                    FrameStepButton("+1", canForward) { stateHolder.onFrameSelected((state.selectedFrame + 1f).coerceAtMost(maxFrames)) }
                    FrameStepButton("+10", canForward) { stateHolder.onFrameSelected((state.selectedFrame + 10f).coerceAtMost(maxFrames)) }
                }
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
private fun FrameStepButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.width(48.dp).height(32.dp),
        contentPadding = PaddingValues(0.dp),
    ) {
        Text(label, fontSize = 11.sp)
    }
}

@Composable
private fun StatusBar(
    stateHolder: AppStateHolder,
    modifier: Modifier = Modifier
) {
    val state = stateHolder.state

    Surface(
        modifier = modifier,
        color = MaterialTheme.colors.surface,
        elevation = 4.dp
    ) {
        // The message takes leftover width and ellipsizes. Speed and the frame counter are
        // unweighted, so they keep their width; resolution, OSD and font ellipsize first.
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp)
                .clipToBounds(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when {
                    state.uiError != null -> {
                        StatusCaption(
                            state.uiError,
                            modifier = Modifier.weight(1f, fill = false),
                            color = MaterialTheme.colors.error,
                        )
                        TextButton(onClick = stateHolder::dismissUiError) {
                            Text(stringResource(Res.string.status_dismiss), fontSize = 11.sp, maxLines = 1)
                        }
                    }

                    state.isBurning -> {
                        CircularProgressIndicator(modifier = Modifier.height(12.dp).width(12.dp), strokeWidth = 2.dp)
                        StatusCaption(
                            state.burnMessage ?: stringResource(Res.string.status_exporting),
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }

                    state.burnError != null -> {
                        StatusCaption(
                            stringResource(Res.string.status_export_error, state.burnError),
                            color = MaterialTheme.colors.error,
                        )
                    }

                    state.clipFolderError != null -> {
                        StatusCaption(
                            stringResource(Res.string.file_error, state.clipFolderError),
                            color = MaterialTheme.colors.error,
                        )
                    }

                    state.isScanningClips -> {
                        CircularProgressIndicator(modifier = Modifier.height(12.dp).width(12.dp), strokeWidth = 2.dp)
                        StatusCaption(
                            stringResource(Res.string.status_scanning_clips),
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }

                    state.clipList != null -> {
                        val list = state.clipList
                        StatusCaption(
                            stringResource(
                                Res.string.status_folder_loaded,
                                list.folder.displayName(),
                                list.included().size,
                                list.entries.size,
                            ),
                        )
                    }

                    state.isParsingOsd -> {
                        CircularProgressIndicator(modifier = Modifier.height(12.dp).width(12.dp), strokeWidth = 2.dp)
                        StatusCaption(
                            stringResource(Res.string.status_parsing_osd),
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }

                    state.osdError != null -> {
                        StatusCaption(
                            stringResource(Res.string.status_osd_error, state.osdError),
                            color = MaterialTheme.colors.error,
                        )
                    }

                    state.fontError != null -> {
                        StatusCaption(
                            stringResource(Res.string.status_font_error, state.fontError),
                            color = MaterialTheme.colors.error,
                        )
                    }

                    state.videoError != null -> {
                        StatusCaption(
                            stringResource(Res.string.status_video_error, state.videoError),
                            color = MaterialTheme.colors.error,
                        )
                    }

                    state.selectedMp4 != null -> {
                        StatusCaption(stringResource(Res.string.status_video_loaded, state.selectedMp4.fileName))
                    }

                    else -> {
                        StatusCaption(stringResource(Res.string.status_ready), color = Color.Gray)
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                val videoInfo = state.videoInfo
                val osdStatus = state.osd?.fcFirmware?.toString() ?: stringResource(Res.string.status_no_osd)
                val fontStatus = when {
                    state.fontError != null -> stringResource(Res.string.status_font_error_short)
                    state.font != null -> stringResource(Res.string.status_font_ok)
                    else -> stringResource(Res.string.status_no_font)
                }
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
                    // Unweighted, so the speed stays whole when the bar is narrow.
                    StatusCaption(
                        " @ ${"%.0f".format(videoInfo.frameRate)}fps",
                        modifier = readoutGap,
                        color = Color.Gray,
                    )
                }
                StatusCaption(
                    stringResource(Res.string.status_osd, osdStatus),
                    modifier = Modifier.weight(1f, fill = false).then(readoutGap),
                    color = Color.Gray,
                )
                StatusCaption(
                    stringResource(Res.string.status_font, fontStatus),
                    modifier = Modifier.weight(1f, fill = false).then(readoutGap),
                    color = if (state.fontError != null) MaterialTheme.colors.error else Color.Gray,
                )
                StatusCaption(
                    stringResource(Res.string.status_frame, state.selectedFrame.roundToInt()),
                    fontWeight = FontWeight.Bold,
                )
            }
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
