@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package familytree

import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import familytree.core.*
import familytree.ui.*
import java.io.File
import java.nio.file.Path
import kotlin.io.path.createTempDirectory
import kotlin.io.path.writeText
import kotlin.test.*
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

/** Drives the real interface with clicks and keys, saving to a temporary folder. */
class AppTest {
    private val dir: Path = createTempDirectory("familytree-ui")
    private val nothing = FileActions({}, {}, {}, {})

    @AfterTest fun clean() { dir.toFile().deleteRecursively() }

    private fun onDisk() = Storage(dir).load().family

    private fun app(start: Family? = null, width: Int = 1440, height: Int = 900, test: suspend ComposeUiTest.(AppState) -> Unit) =
        runDesktopComposeUiTest(width, height) {
            if (start != null) Storage(dir).save(start)
            val state = AppState(Storage(dir))
            setContent { App(state, nothing) }
            test(state)
        }

    private fun ComposeUiTest.shot(name: String) {
        val folder = System.getProperty("shots").ifEmpty { return }
        waitForIdle()
        val image = Image.makeFromBitmap(onAllNodes(isRoot()).onFirst().captureToImage().asSkiaBitmap())
        File(folder).mkdirs()
        File(folder, "$name.png").writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
    }

    private fun ComposeUiTest.press(text: String) = onNode(hasText(text) and hasClickAction()).performClick()

    @Test fun `start a family from nothing`() = app { state ->
        shot("welcome")
        press("Add the first person")
        press("Add")
        onNodeWithText("Enter a name.").assertExists()
        onNode(hasSetTextAction() and hasText("Name", substring = true)).performTextInput("Asha Rao")
        press("Female")
        shot("form")
        press("Add")
        onNodeWithText("Add to the family").assertExists()
        onNode(hasText("Wife") and hasClickAction()).assertDoesNotExist()
        press("Husband")
        onNode(hasSetTextAction() and hasText("Name", substring = true)).performTextInput("Vijay Rao")
        onNode(hasSetTextAction() and hasText("Name", substring = true)).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals(listOf("Asha Rao", "Vijay Rao"), onDisk().people.map { it.name })
        assertEquals("Vijay Rao", state.selected?.name)
        onNodeWithText("Family Tree").assertExists()
    }

    @Test fun `find a relation by clicking two people`() = app(sample()) { state ->
        shot("tree")
        press("Fit")
        waitForIdle()
        shot("fit")
        press("Find a relation")
        onNode(hasText("Mamason Patil") and hasClickAction()).performClick()
        onNode(hasText("Ravi Patil") and hasClickAction()).performClick()
        onNodeWithText("Cousin").assertExists()
        press("मराठी")
        onNodeWithText("Mame Bhau (मामे भाऊ)").assertExists()
        shot("relation")
        press("Swap them")
        assertEquals("ravi", state.firstId)
        press("Done")
        onNodeWithText("Swap them").assertDoesNotExist()
    }

    @Test fun `delete asks first, and undo brings the person back`() = app(sample()) { state ->
        onNode(hasText("Pita Patil") and hasClickAction()).performClick()
        shot("person")
        press("Delete")
        onNodeWithText("Their children stay, linked to the other parent.").assertExists()
        shot("delete")
        press("Cancel")
        assertEquals(sample().size, state.family.size)
        press("Delete")
        onAllNodes(hasText("Delete") and hasClickAction()).onLast().performClick()
        waitForIdle()
        assertEquals(sample().size - 1, onDisk().size)
        assertEquals("aai", onDisk()["ravi"]!!.parentId)
        press("Undo")
        waitForIdle()
        assertEquals(sample().people, onDisk().people)
        press("Redo")
        waitForIdle()
        assertEquals(sample().size - 1, onDisk().size)
    }

    @Test fun `search unfolds the tree and shows the person`() = app(sample()) { state ->
        press("Fold all")
        waitForIdle()
        shot("folded")
        onNodeWithText("Pota Patil").assertDoesNotExist()
        onNodeWithContentDescription("Search for a person").performTextInput("pota")
        shot("search")
        onNodeWithContentDescription("Search for a person").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals("pota", state.selectedId)
        onAllNodesWithText("Pota Patil").onFirst().assertIsDisplayed()
    }

    @Test fun `people table filters and sorts`() = app(sample()) { _ ->
        press("People")
        shot("people")
        onNode(hasSetTextAction() and hasText("Filter by", substring = true)).performTextInput("ravi female")
        onNodeWithText("2 of ${sample().size} people").assertExists()
        onNodeWithText("Beti Patil").assertExists()
    }

    @Test fun `importing over a tree asks, backs up and can be undone`() = app(sample()) { state ->
        val file = dir.resolve("other.json")
        file.writeText("""[{"id":"1","name":"<b>Om</b>","gender":"male","spouseId":"9"}]""")
        state.import(file)
        onNodeWithText("Open other.json?").assertExists()
        onNodeWithText("were repaired", substring = true).assertExists()
        press("Open it")
        waitForIdle()
        onAllNodesWithText("<b>Om</b>").onFirst().assertExists()
        assertEquals(1, onDisk().size)
        assertTrue(dir.resolve("backups").toFile().list()!!.isNotEmpty())
        press("Undo")
        assertEquals(sample().size, state.family.size)
        file.writeText("not a tree")
        state.import(file)
        onNodeWithText("This is not a family tree file.").assertExists()
        assertEquals(sample().size, state.family.size)
    }

    @Test fun `the side panel never covers the person you clicked`() = app(sample()) { _ ->
        onNode(hasText("Buadaughter Patil") and hasClickAction()).performClick()
        waitForIdle()
        val card = onAllNodesWithText("Buadaughter Patil").onFirst().getBoundsInRoot()
        assertTrue(card.right.value < 1440 - 348, "card ends at ${card.right}")
    }

    @Test fun `fits the smallest window`() = app(sample(), 1100, 640) { _ ->
        onNode(hasText("Ravi Patil") and hasClickAction()).performClick()
        for (label in listOf("Undo", "File", "Add a person", "Tree", "People")) onNode(hasText(label) and hasClickAction()).assertIsDisplayed()
        shot("small")
    }

    @Test fun `a picture of a big family stays within limits`() {
        val people = (0 until 3000).map { Person("p$it", "P$it", if (it % 2 == 0) Gender.MALE else Gender.FEMALE, parentId = if (it == 0) null else "p${(it - 1) / 3}") }
        for (family in listOf(sample(), Family(people))) {
            val bytes = treePicture(family, emptySet())
            val image = Image.makeFromEncoded(bytes)
            assertTrue(image.width in 1000..16_001 && image.width.toLong() * image.height <= 61_000_000, "${image.width}x${image.height}")
            System.getProperty("shots").takeIf { it.isNotEmpty() && family.size < 100 }?.let { File(it).mkdirs(); File(it, "picture.png").writeBytes(bytes) }
        }
    }
}
