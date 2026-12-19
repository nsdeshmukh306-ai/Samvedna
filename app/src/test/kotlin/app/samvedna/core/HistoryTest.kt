package app.samvedna.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class HistoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val file get() = File(folder.root, "results.csv")

    private val measured = TestResult(
        timeMs = 1_797_660_000_000, person = "आई", site = Site.LEFT_FOOT, frequencyHz = 80, finish = Finish.RESOLVED,
        thresholdDb = -17.25, spreadDb = 1.75, strongest = 5.125, realRounds = 14, silentRounds = 7, falseAnswers = 1,
        repeats = 2, seconds = 71, symptoms = true,
    )
    private val unmeasured = measured.copy(
        timeMs = 1_797_660_100_000, person = "Me", site = Site.RIGHT_FINGER, frequencyHz = 0,
        finish = Finish.ABOVE_RANGE, strongest = null, symptoms = false,
    )

    @Test
    fun startsEmpty() = assertTrue(HistoryStore(file).all().isEmpty())

    @Test
    fun resultsComeBackExactlyAsSaved() {
        HistoryStore(file).apply { add(measured); add(unmeasured) }
        assertEquals(listOf(measured, unmeasured), HistoryStore(file).all())
    }

    @Test
    fun aDamagedLineDoesNotTakeOthersWithIt() {
        val store = HistoryStore(file)
        store.add(measured)
        file.appendText("2026-12-19T10:00:00+05:30,Me,LEFT_")
        store.add(unmeasured)
        assertEquals(listOf(measured, unmeasured), store.all())
    }

    @Test
    fun aNameCannotBreakTheTable() {
        val store = HistoryStore(file)
        store.add(measured.copy(person = "=A,\"B\"\nC"))
        assertEquals(listOf(measured.copy(person = "A B C")), store.all())
    }

    /** Excel reads a file without a byte order mark in the old Windows encoding, and then spoils names in Marathi. */
    @Test
    fun theSharedCopyOpensCorrectlyInExcel() {
        val store = HistoryStore(file)
        store.add(measured)
        val copy = File(folder.root, "copy.csv")
        store.copyForSpreadsheet(copy)
        assertEquals("\uFEFF" + file.readText(), copy.readText())
        assertEquals(listOf(measured), HistoryStore(copy).all())
    }

    @Test
    fun deletingLeavesNothing() {
        val store = HistoryStore(file)
        store.add(measured)
        store.clear()
        assertTrue(store.all().isEmpty() && !file.exists())
    }
}
