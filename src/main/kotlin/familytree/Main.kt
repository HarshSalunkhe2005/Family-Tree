package familytree

import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import familytree.core.Storage
import familytree.ui.App
import familytree.ui.AppState
import familytree.ui.FileActions
import familytree.ui.treePicture
import java.awt.Desktop
import java.awt.Dimension
import java.awt.FileDialog
import java.awt.Frame
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import javax.swing.JOptionPane
import kotlin.system.exitProcess

fun main() {
    val storage = Storage(System.getenv("FAMILY_TREE_FOLDER")?.let(Path::of) ?: Storage.DEFAULT_FOLDER)
    val state = try {
        if (!storage.open()) quit("Family Tree is already open.")
        AppState(storage)
    } catch (e: IOException) {
        quit("Family Tree cannot use its folder, ${storage.folder}.\n${e.message}")
    }
    val icon = object {}.javaClass.getResourceAsStream("/icon.png")!!
        .use { org.jetbrains.skia.Image.makeFromEncoded(it.readBytes()).toComposeImageBitmap() }

    application {
        val window = rememberWindowState(WindowPlacement.Maximized, size = DpSize(1280.dp, 800.dp))
        Window({ storage.close(); exitApplication() }, window, title = "Family Tree", icon = remember { BitmapPainter(icon) }) {
            remember { this.window.minimumSize = Dimension(1100, 640) }
            App(state, remember { fileActions(this.window, state, storage) })
        }
    }
}

private fun quit(message: String): Nothing {
    JOptionPane.showMessageDialog(null, message, "Family Tree", JOptionPane.INFORMATION_MESSAGE)
    exitProcess(1)
}

private fun fileActions(window: Frame, state: AppState, storage: Storage) = FileActions(
    import = { choose(window, "Import a tree", FileDialog.LOAD, "*.json")?.let(state::import) },
    export = { choose(window, "Export a copy", FileDialog.SAVE, "family-tree.json")?.let { state.export(it.withEnding(".json")) } },
    picture = {
        choose(window, "Save as a picture", FileDialog.SAVE, "family-tree.png")?.withEnding(".png")?.let { path ->
            state.message = try {
                Files.write(path, treePicture(state.family, state.collapsed))
                "Saved the picture as ${path.fileName}."
            } catch (e: IOException) {
                "The picture could not be saved: ${e.message}"
            }
        }
    },
    openFolder = {
        try {
            Desktop.getDesktop().open(storage.folder.toFile())
        } catch (_: IOException) {
            state.message = "The folder is ${storage.folder}."
        }
    },
)

private fun choose(window: Frame, title: String, mode: Int, name: String): Path? {
    val dialog = FileDialog(window, title, mode)
    dialog.file = name
    dialog.isVisible = true
    return dialog.files.firstOrNull()?.toPath()
}

private fun Path.withEnding(ending: String): Path =
    if (fileName.toString().endsWith(ending, ignoreCase = true)) this else resolveSibling("$fileName$ending")
