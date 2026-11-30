package dev.grogdunn.kwalksnailosd

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import dev.grogdunn.kwalksnailosd.generated.resources.font_library_empty
import dev.grogdunn.kwalksnailosd.generated.resources.font_library_import_folder
import dev.grogdunn.kwalksnailosd.generated.resources.font_library_import_zip
import dev.grogdunn.kwalksnailosd.generated.resources.font_library_load_png
import dev.grogdunn.kwalksnailosd.generated.resources.font_library_remove
import dev.grogdunn.kwalksnailosd.generated.resources.step_font
import dev.grogdunn.kwalksnailosd.osd.FcFirmware
import dev.grogdunn.kwalksnailosd.osd.font.Font
import dev.grogdunn.kwalksnailosd.settings.FontChoice
import dev.grogdunn.kwalksnailosd.settings.LibraryFont
import org.jetbrains.compose.resources.stringResource
import java.awt.image.BufferedImage

@Composable
internal fun FontLibraryCard(stateHolder: AppStateHolder) {
    val state = stateHolder.state
    val enabled = !state.isBurning
    val zipTitle = stringResource(Res.string.dialog_import_font_zip)
    val folderTitle = stringResource(Res.string.dialog_import_font_folder)
    val pngTitle = stringResource(Res.string.dialog_open_font)
    var menuOpen by remember { mutableStateOf(false) }

    Text(stringResource(Res.string.step_font), style = MaterialTheme.typography.subtitle1, fontWeight = FontWeight.Bold)
    Card(elevation = 0.dp, modifier = Modifier.fillMaxWidth(), backgroundColor = MaterialTheme.colors.surface) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box {
                OutlinedButton(onClick = { menuOpen = true }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        choiceLabel(state.fontChoice, state.fontLibrary, state.autoFont?.font),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(onClick = {
                        menuOpen = false
                        stateHolder.selectFontChoice(FontChoice.Auto)
                    }) {
                        Text(choiceLabel(FontChoice.Auto, state.fontLibrary, state.autoFont?.font), fontSize = 13.sp)
                    }
                    state.fontLibrary.forEach { font ->
                        DropdownMenuItem(onClick = {
                            menuOpen = false
                            stateHolder.selectFontChoice(FontChoice.Library(font.id))
                        }) {
                            Text(libraryLabel(font), fontSize = 13.sp)
                        }
                    }
                    (state.fontChoice as? FontChoice.File)?.let { file ->
                        DropdownMenuItem(onClick = { menuOpen = false }) {
                            Text(stringResource(Res.string.font_choice_file, file.path.displayName()), fontSize = 13.sp)
                        }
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
                (state.fontChoice as? FontChoice.Library)?.let { choice ->
                    TextButton(onClick = { stateHolder.removeLibraryFont(choice.id) }, enabled = enabled) {
                        Text(stringResource(Res.string.font_library_remove), fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun choiceLabel(choice: FontChoice, library: List<LibraryFont>, auto: LibraryFont?): String = when (choice) {
    FontChoice.Auto -> if (auto != null) {
        stringResource(Res.string.font_choice_auto_value, auto.name)
    } else if (library.isEmpty()) {
        stringResource(Res.string.font_choice_auto_none)
    } else {
        stringResource(Res.string.font_choice_auto)
    }
    is FontChoice.Library -> library.find { it.id == choice.id }?.let { libraryLabel(it) } ?: choice.id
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
