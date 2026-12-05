package dev.grogdunn.kwalksnailosd

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.Card
import androidx.compose.material.DropdownMenu
import androidx.compose.material.DropdownMenuItem
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedButton
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.rememberDialogState
import dev.grogdunn.kwalksnailosd.generated.resources.Res
import dev.grogdunn.kwalksnailosd.generated.resources.dialog_import_font_folder
import dev.grogdunn.kwalksnailosd.generated.resources.dialog_import_font_zip
import dev.grogdunn.kwalksnailosd.generated.resources.dialog_open_font
import dev.grogdunn.kwalksnailosd.generated.resources.file_error
import dev.grogdunn.kwalksnailosd.generated.resources.font_auto_hint
import dev.grogdunn.kwalksnailosd.generated.resources.font_choice_auto
import dev.grogdunn.kwalksnailosd.generated.resources.font_choice_auto_none
import dev.grogdunn.kwalksnailosd.generated.resources.font_choice_auto_value
import dev.grogdunn.kwalksnailosd.generated.resources.font_choice_file
import dev.grogdunn.kwalksnailosd.generated.resources.font_firmware_any
import dev.grogdunn.kwalksnailosd.generated.resources.font_credit
import dev.grogdunn.kwalksnailosd.generated.resources.font_library_empty
import dev.grogdunn.kwalksnailosd.generated.resources.font_library_import_folder
import dev.grogdunn.kwalksnailosd.generated.resources.font_library_import_zip
import dev.grogdunn.kwalksnailosd.generated.resources.font_library_load_png
import dev.grogdunn.kwalksnailosd.generated.resources.font_library_remove
import dev.grogdunn.kwalksnailosd.generated.resources.font_licence
import dev.grogdunn.kwalksnailosd.generated.resources.font_licence_close
import dev.grogdunn.kwalksnailosd.generated.resources.font_menu_bundled
import dev.grogdunn.kwalksnailosd.generated.resources.font_menu_yours
import dev.grogdunn.kwalksnailosd.generated.resources.font_support
import dev.grogdunn.kwalksnailosd.generated.resources.step_font
import dev.grogdunn.kwalksnailosd.osd.FcFirmware
import dev.grogdunn.kwalksnailosd.osd.font.CharacterSize
import dev.grogdunn.kwalksnailosd.osd.font.Font
import dev.grogdunn.kwalksnailosd.osd.font.FontParser
import dev.grogdunn.kwalksnailosd.osd.font.library.BundledFonts
import dev.grogdunn.kwalksnailosd.settings.FontChoice
import dev.grogdunn.kwalksnailosd.settings.LibraryFont
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import java.awt.Desktop
import java.awt.image.BufferedImage
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap

@Composable
internal fun FontLibraryCard(stateHolder: AppStateHolder) {
    val state = stateHolder.state
    val enabled = !state.isBurning
    val zipTitle = stringResource(Res.string.dialog_import_font_zip)
    val folderTitle = stringResource(Res.string.dialog_import_font_folder)
    val pngTitle = stringResource(Res.string.dialog_open_font)
    var menuOpen by remember { mutableStateOf(false) }
    var showLicence by remember { mutableStateOf(false) }
    val previewCache = remember { FontPreviewCache() }

    Text(stringResource(Res.string.step_font), style = MaterialTheme.typography.subtitle1, fontWeight = FontWeight.Bold)
    Card(elevation = 0.dp, modifier = Modifier.fillMaxWidth(), backgroundColor = MaterialTheme.colors.surface) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box {
                OutlinedButton(onClick = { menuOpen = true }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        choiceLabel(state.fontChoice, state.fontLibrary, state.bundledFonts, state.autoFont?.font),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    FontMenuEntry(
                        label = choiceLabel(FontChoice.Auto, state.fontLibrary, state.bundledFonts, state.autoFont?.font),
                        path = state.autoFont?.font?.let(::previewVariant),
                        cache = previewCache,
                        onClick = {
                            menuOpen = false
                            stateHolder.selectFontChoice(FontChoice.Auto)
                        },
                    )
                    if (state.fontLibrary.isNotEmpty()) {
                        MenuCaption(stringResource(Res.string.font_menu_yours))
                        state.fontLibrary.forEach { font ->
                            FontMenuEntry(
                                label = libraryLabel(font),
                                path = previewVariant(font),
                                cache = previewCache,
                                onClick = {
                                    menuOpen = false
                                    stateHolder.selectFontChoice(FontChoice.Library(font.id))
                                },
                            )
                        }
                    }
                    if (state.bundledFonts.isNotEmpty()) {
                        MenuCaption(stringResource(Res.string.font_menu_bundled))
                        state.bundledFonts.forEach { font ->
                            FontMenuEntry(
                                label = libraryLabel(font),
                                path = previewVariant(font),
                                cache = previewCache,
                                onClick = {
                                    menuOpen = false
                                    stateHolder.selectFontChoice(FontChoice.Library(font.id))
                                },
                            )
                        }
                    }
                    (state.fontChoice as? FontChoice.File)?.let { file ->
                        FontMenuEntry(
                            label = stringResource(Res.string.font_choice_file, file.path.displayName()),
                            path = file.path,
                            cache = previewCache,
                            onClick = { menuOpen = false },
                        )
                    }
                }
            }

            val fc = state.osd?.fcFirmware ?: state.clipList?.included()?.firstNotNullOfOrNull { it.info.osd }?.fcFirmware
            if (state.fontChoice == FontChoice.Auto && state.autoFont != null && fc != null) {
                Text(
                    stringResource(
                        Res.string.font_auto_hint,
                        fc.takeIf { it != FcFirmware.UNKNOWN }?.name ?: stringResource(Res.string.font_firmware_any),
                        state.autoFont.size.resolutionLabel,
                    ),
                    style = MaterialTheme.typography.caption,
                    color = Color.Gray,
                )
            }
            if (state.fontLibrary.isEmpty()) {
                Text(stringResource(Res.string.font_library_empty), style = MaterialTheme.typography.caption, color = Color.Gray)
            }

            state.font?.let { FontPreview(it) }
            state.fontError?.let {
                Text(stringResource(Res.string.file_error, it), style = MaterialTheme.typography.caption, color = MaterialTheme.colors.error)
            }
            state.fontLibraryNote?.let {
                Text(it, style = MaterialTheme.typography.caption, color = MaterialTheme.colors.primary)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = { desktopFileDialog(zipTitle, allowedExtensions = listOf("zip"), onCloseRequest = stateHolder::importFontPack) },
                    enabled = enabled,
                    contentPadding = ButtonDefaults.TextButtonContentPadding,
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(Res.string.font_library_import_zip), fontSize = 11.sp, maxLines = 1) }
                OutlinedButton(
                    onClick = { desktopFolderDialog(folderTitle) { stateHolder.importFontPack(it) } },
                    enabled = enabled,
                    contentPadding = ButtonDefaults.TextButtonContentPadding,
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(Res.string.font_library_import_folder), fontSize = 11.sp, maxLines = 1) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = { desktopFileDialog(pngTitle, allowedExtensions = listOf("png"), onCloseRequest = stateHolder::onFontFilePickerClosed) },
                    enabled = enabled,
                    contentPadding = ButtonDefaults.TextButtonContentPadding,
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(Res.string.font_library_load_png), fontSize = 11.sp, maxLines = 1) }
                (state.fontChoice as? FontChoice.Library)
                    ?.takeIf { choice -> state.fontLibrary.any { it.id == choice.id } }
                    ?.let { choice ->
                        TextButton(onClick = { stateHolder.removeLibraryFont(choice.id) }, enabled = enabled) {
                            Text(stringResource(Res.string.font_library_remove), fontSize = 11.sp)
                        }
                    }
            }
            if (bundledFontInUse(state.fontChoice, state.bundledFonts, state.autoFont?.font)) {
                Text(
                    stringResource(Res.string.font_credit),
                    style = MaterialTheme.typography.caption,
                    color = Color.Gray,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = { showLicence = true },
                        contentPadding = ButtonDefaults.TextButtonContentPadding,
                    ) { Text(stringResource(Res.string.font_licence), fontSize = 11.sp, maxLines = 1) }
                    TextButton(
                        onClick = { browseUrl(SNEAKY_FPV_SUPPORT_URL) },
                        contentPadding = ButtonDefaults.TextButtonContentPadding,
                    ) { Text(stringResource(Res.string.font_support), fontSize = 11.sp, maxLines = 1) }
                }
            }
        }
    }
    if (showLicence) {
        FontLicenceDialog(onClose = { showLicence = false })
    }
}

@Composable
private fun choiceLabel(
    choice: FontChoice,
    library: List<LibraryFont>,
    bundled: List<LibraryFont>,
    auto: LibraryFont?,
): String = when (choice) {
    FontChoice.Auto -> when {
        auto != null -> stringResource(Res.string.font_choice_auto_value, auto.name)
        library.isEmpty() && bundled.isEmpty() -> stringResource(Res.string.font_choice_auto_none)
        else -> stringResource(Res.string.font_choice_auto)
    }
    is FontChoice.Library -> (library + bundled).find { it.id == choice.id }?.let { libraryLabel(it) } ?: choice.id
    is FontChoice.File -> stringResource(Res.string.font_choice_file, choice.path.displayName())
}

private fun libraryLabel(font: LibraryFont): String {
    val sizes = font.variants.keys.sortedBy { it.height }.joinToString("/") { it.resolutionLabel }
    return listOfNotNull(font.name, font.fcFirmware?.name, sizes).joinToString(" · ")
}

@Composable
private fun FontPreview(font: Font) {
    val image = remember(font) { fontPreviewImage(font).toComposeImageBitmap() }
    Box(modifier = Modifier.fillMaxWidth().background(Color(0xFF3A4A5A)).padding(4.dp)) {
        Image(
            bitmap = image,
            contentDescription = font.filePath.displayName(),
            contentScale = ContentScale.Fit,
            filterQuality = FilterQuality.Medium,
            modifier = Modifier.fillMaxWidth().height(28.dp),
        )
    }
}

private const val PREVIEW_TEXT = "12.6V 85% 3:21 ALT 120M"

/** Draws [text] with the font's own glyphs; glyph codes in Walksnail fonts follow ASCII for these characters. */
internal fun fontPreviewImage(font: Font, text: String = PREVIEW_TEXT): BufferedImage {
    val width = font.characterSize.width
    val height = font.characterSize.height
    val image = BufferedImage(width * text.length, height, BufferedImage.TYPE_INT_ARGB)
    val graphics = image.createGraphics()
    try {
        text.forEachIndexed { index, char ->
            font.getCharacter(char.code)?.let { graphics.drawImage(it, index * width, 0, null) }
        }
    } finally {
        graphics.dispose()
    }
    return image
}

internal const val FONT_MENU_PREVIEW_TEXT = "12.6V 3:21 85%"

internal const val SNEAKY_FPV_SUPPORT_URL = "https://www.buymeacoffee.com/SNEAKYFPV"

private val logger = KotlinLogging.logger {}

/** 720p tile if the pack has one, otherwise the smallest variant. Menu previews stay light. */
internal fun previewVariant(font: LibraryFont): Path? {
    font.variants[CharacterSize.SMALL]?.let { return it }
    return font.variants.minByOrNull { it.key.height }?.value
}

/** Glyph preview for the menu, or null if the PNG is not a readable OSD font. */
internal fun loadFontPreview(path: Path, parser: FontParser): BufferedImage? =
    try {
        fontPreviewImage(parser.parse(path), FONT_MENU_PREVIEW_TEXT)
    } catch (_: Exception) {
        null
    }

/** True when the chosen or automatic font is one of the bundled packs. */
internal fun bundledFontInUse(choice: FontChoice, bundled: List<LibraryFont>, auto: LibraryFont?): Boolean =
    when (choice) {
        FontChoice.Auto -> auto?.bundled == true
        is FontChoice.Library -> bundled.any { it.id == choice.id }
        is FontChoice.File -> false
    }

internal fun browseUrl(url: String) {
    try {
        if (!Desktop.isDesktopSupported()) {
            logger.warn { "Desktop is not supported; not opening $url" }
            return
        }
        val desktop = Desktop.getDesktop()
        if (!desktop.isSupported(Desktop.Action.BROWSE)) {
            logger.warn { "Desktop browse is not supported; not opening $url" }
            return
        }
        desktop.browse(URI(url))
    } catch (exception: Exception) {
        logger.warn(exception) { "Could not open $url" }
    }
}

@Composable
private fun FontMenuEntry(label: String, path: Path?, cache: FontPreviewCache, onClick: () -> Unit) {
    DropdownMenuItem(onClick = onClick) {
        MenuGlyphPreview(path, cache)
        Text(label, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
private fun MenuCaption(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.caption,
        color = Color.Gray,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

@Composable
private fun MenuGlyphPreview(path: Path?, cache: FontPreviewCache) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, path, cache) {
        value = null
        val target = path ?: return@produceState
        val image = withContext(Dispatchers.IO) { cache.load(target) }
        value = image?.toComposeImageBitmap()
    }
    Box(
        modifier = Modifier.width(170.dp).height(22.dp).background(Color(0xFF3A4A5A)),
        contentAlignment = Alignment.Center,
    ) {
        val image = bitmap
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                filterQuality = FilterQuality.Medium,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun FontLicenceDialog(onClose: () -> Unit) {
    val text = remember {
        try {
            BundledFonts.licenceText()
        } catch (exception: Exception) {
            logger.warn(exception) { "Could not read the bundled font licence" }
            ""
        }
    }
    DialogWindow(
        onCloseRequest = onClose,
        title = stringResource(Res.string.font_licence),
        state = rememberDialogState(width = 640.dp, height = 480.dp),
    ) {
        Column(Modifier.fillMaxSize().padding(16.dp).background(MaterialTheme.colors.background)) {
            Box(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                Text(text, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onClose) {
                    Text(stringResource(Res.string.font_licence_close))
                }
            }
        }
    }
}

private class FontPreviewCache(private val parser: FontParser = FontParser()) {
    private val images = ConcurrentHashMap<String, CachedPreview>()

    fun load(path: Path): BufferedImage? {
        val key = cacheKey(path)
        return images.computeIfAbsent(key) {
            val image = loadFontPreview(path, parser)
            if (image == null) logger.warn { "No font preview for $path" }
            CachedPreview(image)
        }.image
    }

    private fun cacheKey(path: Path): String {
        val modified = try {
            Files.getLastModifiedTime(path).toMillis()
        } catch (_: Exception) {
            -1L
        }
        return "$path@$modified"
    }

    private class CachedPreview(val image: BufferedImage?)
}
