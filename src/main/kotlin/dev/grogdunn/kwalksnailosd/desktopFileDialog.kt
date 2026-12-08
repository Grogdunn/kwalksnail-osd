package dev.grogdunn.kwalksnailosd

import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.io.FilenameFilter
import java.nio.file.Files
import java.nio.file.Path
import java.awt.BorderLayout
import java.awt.Dimension
import javax.swing.BorderFactory
import javax.swing.DefaultListModel
import javax.swing.JComponent
import javax.swing.JFileChooser
import javax.swing.JLabel
import javax.swing.JList
import javax.swing.JPanel
import javax.swing.JOptionPane
import javax.swing.JScrollPane
import javax.swing.UIManager
import dev.grogdunn.kwalksnailosd.generated.resources.Res
import dev.grogdunn.kwalksnailosd.generated.resources.save_replace_existing
import kotlin.io.path.extension

fun desktopFileDialog(
    title: String,
    allowedExtensions: List<String> = emptyList(),
    initialDirectory: Path? = null,
    onCloseRequest: (result: Path?) -> Unit
) {
    val fileDialog = FileDialog(null as Frame?, title, FileDialog.LOAD).apply {
        if (allowedExtensions.isNotEmpty()) {
            filenameFilter = FilenameFilter { _, name -> allowedExtensions.any { name.endsWith(it, ignoreCase = true) } }
        }
        startIn(initialDirectory)
        isVisible = true
    }

    val file = fileDialog.file
    val directory = fileDialog.directory

    if (file != null && directory != null) {
        onCloseRequest(Path.of(directory, file))
    } else {
        onCloseRequest(null) // L'utente ha annullato
    }

}

fun desktopMultiFileDialog(
    title: String,
    allowedExtensions: List<String>,
    initialDirectory: Path? = null,
    onCloseRequest: (List<Path>) -> Unit,
) {
    val fileDialog = FileDialog(null as Frame?, title, FileDialog.LOAD).apply {
        isMultipleMode = true
        if (allowedExtensions.isNotEmpty()) {
            filenameFilter = FilenameFilter { _, name -> allowedExtensions.any { name.endsWith(it, ignoreCase = true) } }
        }
        startIn(initialDirectory)
        isVisible = true
    }
    onCloseRequest(fileDialog.files.map { it.toPath() })
}

fun desktopSaveDialog(
    suggestedName: String,
    title: String,
    defaultExtension: String? = "mp4",
    initialDirectory: Path? = null,
    onCloseRequest: (result: Path?) -> Unit
) {
    val fileDialog = FileDialog(null as Frame?, title, FileDialog.SAVE).apply {
        startIn(initialDirectory)
        file = suggestedName
        isVisible = true
    }
    val selected = fileDialog.file
    val directory = fileDialog.directory
    if (selected == null || directory == null) {
        onCloseRequest(null)
        return
    }
    val path = Path.of(directory, selected)
    val resolved = when {
        defaultExtension == null -> path
        path.extension.equals(defaultExtension, ignoreCase = true) -> path
        else -> Path.of("$path.$defaultExtension")
    }
    // The native dialog only asked about the name as typed; ffmpeg -y would overwrite the extended one silently.
    if (resolved != path && Files.exists(resolved)) {
        val answer = JOptionPane.showConfirmDialog(
            null,
            uiText(Res.string.save_replace_existing, resolved.fileName.toString()),
            title,
            JOptionPane.YES_NO_OPTION,
            JOptionPane.WARNING_MESSAGE,
        )
        if (answer != JOptionPane.YES_OPTION) {
            onCloseRequest(null)
            return
        }
    }
    onCloseRequest(resolved)
}

/** A missing folder (e.g. the SD card was removed) leaves the platform default. */
private fun FileDialog.startIn(folder: Path?) {
    if (folder != null && Files.isDirectory(folder)) directory = folder.toString()
}

fun desktopPngSequenceDialog(
    suggestedName: String,
    title: String,
    onCloseRequest: (result: Path?) -> Unit,
) {
    val chooser = JFileChooser().apply {
        dialogTitle = title
        fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
        dialogType = JFileChooser.SAVE_DIALOG
        selectedFile = File(suggestedName)
    }
    val selected = if (chooser.showSaveDialog(null) == JFileChooser.APPROVE_OPTION) chooser.selectedFile else null
    if (selected == null) {
        onCloseRequest(null)
        return
    }
    val path = selected.toPath()
    val name = path.fileName?.toString().orEmpty()
    val output = when {
        name.equals(suggestedName, ignoreCase = true) -> path
        Files.exists(path) -> path.resolve(suggestedName)
        else -> path
    }
    onCloseRequest(output)
}

fun desktopFolderDialog(
    title: String,
    initialDirectory: Path? = null,
    videoListing: FolderVideoListing? = null,
    onCloseRequest: (result: Path?) -> Unit,
) {
    val chooser = JFileChooser().apply {
        dialogTitle = title
        fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
        if (initialDirectory != null && Files.isDirectory(initialDirectory)) {
            currentDirectory = initialDirectory.toFile()
        }
        if (videoListing != null) accessory = folderVideoAccessory(this, videoListing)
    }
    val selected = if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) chooser.selectedFile else null
    if (selected != null) {
        onCloseRequest(selected.toPath())
    } else {
        onCloseRequest(null)
    }
}

data class FolderVideoListing(val title: String, val emptyLabel: String)

private fun folderVideoAccessory(chooser: JFileChooser, listing: FolderVideoListing): JComponent {
    val model = DefaultListModel<String>()
    val list = JList(model).apply {
        isEnabled = false
        visibleRowCount = 12
    }
    fun refresh() {
        val folder = chooser.selectedFile?.takeIf { it.isDirectory } ?: chooser.currentDirectory
        model.clear()
        val videos = folder?.let { videosIn(it.toPath()) }.orEmpty()
        if (videos.isEmpty()) model.addElement(listing.emptyLabel) else videos.forEach(model::addElement)
    }
    chooser.addPropertyChangeListener { event ->
        if (event.propertyName == JFileChooser.DIRECTORY_CHANGED_PROPERTY ||
            event.propertyName == JFileChooser.SELECTED_FILE_CHANGED_PROPERTY
        ) {
            refresh()
        }
    }
    refresh()
    return JPanel(BorderLayout(0, 4)).apply {
        border = BorderFactory.createEmptyBorder(0, 8, 0, 0)
        preferredSize = Dimension(220, 0)
        add(JLabel(listing.title), BorderLayout.NORTH)
        add(JScrollPane(list), BorderLayout.CENTER)
    }
}

internal fun videosIn(folder: Path): List<String> =
    try {
        Files.list(folder).use { stream ->
            stream.filter { Files.isRegularFile(it) && it.extension.equals("mp4", ignoreCase = true) }
                .map { it.displayName() }
                .sorted()
                .toList()
        }
    } catch (_: Exception) {
        emptyList()
    }

fun useNativeLookAndFeel() {
    val os = System.getProperty("os.name").orEmpty().lowercase()
    if (!os.contains("win") && !os.contains("mac")) return
    try {
        UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName())
    } catch (_: Exception) {
    }
}
