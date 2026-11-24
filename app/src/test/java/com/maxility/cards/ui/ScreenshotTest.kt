package com.maxility.cards.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.maxility.cards.data.AppDatabase
import com.maxility.cards.data.CardEntity
import com.maxility.cards.data.CardRepository
import com.maxility.cards.scan.CardParser
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders the app's real screens with sample (fictional) cards and writes PNGs to
 * app/build/screenshots. The camera feed can't run off-device, so a sample photo stands in for it.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private val outDir = File("build/screenshots").apply { mkdirs() }
    private val workDir = File("build/screenshot-work").apply { mkdirs() }

    private fun sample(name: String): File {
        val f = File(workDir, name)
        javaClass.getResourceAsStream("/samples/$name")!!.use { input -> f.outputStream().use { input.copyTo(it) } }
        return f
    }

    private fun save(node: SemanticsNodeInteraction, name: String) {
        val bmp = node.captureToImage().asAndroidBitmap()
        File(outDir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Lets background work (Room, image loading) finish and the UI settle. */
    private fun settle(ms: Long = 1500) {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) { rule.waitForIdle(); Thread.sleep(50) }
    }

    private val cardTexts = listOf(
        "card1.jpg" to """
            NORTHWIND LOGISTICS LLC
            Jordan Rivers
            Business Development Manager
            M: +971 50 123 4567
            T: +971 4 555 0100
            jordan.rivers@northwind-demo.com
            www.northwind-demo.com
        """,
        "card2.jpg" to """
            BRIGHTLEAF STUDIO
            Sam Patel
            Creative Director
            Mob 00966 55 444 5555
            sam@brightleaf-demo.io
            Riyadh, Saudi Arabia
        """,
        "card3.jpg" to """
            Cedar Health Clinic
            Dr. Alex Morgan
            Chief Medical Officer
            Tel 011 222 3333
            Fax 011 222 3300
            alex.morgan@cedar-demo.com
        """,
    )

    private val memos = listOf(
        "Met at the Gitex stand. Interested in a pilot for 20 users, wants pricing by Thursday.",
        "",
        "Follow up next week about the clinic app.",
    )

    private fun sampleCards(): List<CardEntity> = cardTexts.mapIndexed { i, (img, text) ->
        val raw = text.trimIndent()
        val p = CardParser.parse(raw)
        CardEntity(
            name = p.name, title = p.title, company = p.company, phones = p.phones, emails = p.emails,
            websites = p.websites, address = p.address, rawText = raw,
            qrCodes = if (i == 0) listOf("https://northwind-demo.com/jordan") else emptyList(),
            imagePath = sample(img).absolutePath, memoText = memos[i],
            audioPath = if (i == 0) File(workDir, "memo.m4a").also { it.writeBytes(ByteArray(8)) }.absolutePath else "",
            createdAt = System.currentTimeMillis() - (i * 47 * 60_000L),
        )
    }

    private fun repoWithCards(): Pair<CardRepository, List<Long>> {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        val repo = CardRepository(db.cardDao())
        val ids = runBlocking { sampleCards().reversed().map { repo.insert(it) }.reversed() }
        return repo to ids
    }

    @Composable
    private fun CameraBackdrop() {
        val bmp = BitmapFactory.decodeFile(sample("card1.jpg").absolutePath).asImageBitmap()
        Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }

    @Test
    fun s1_camera() {
        rule.setContent {
            AppTheme {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    CameraBackdrop()
                    ScanControls(torch = false, onToggleTorch = {}, onOpenList = {}, onShutter = {}, shutterEnabled = true)
                }
            }
        }
        settle(300)
        save(rule.onRoot(), "1_camera")
    }

    @Test
    fun s2_captured() {
        rule.setContent {
            AppTheme {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    CameraBackdrop()
                    ReadingOverlay()
                }
            }
        }
        rule.mainClock.autoAdvance = false
        rule.mainClock.advanceTimeBy(400)
        save(rule.onRoot(), "2_captured")
    }

    @Test
    fun s3_memo() {
        val card = sampleCards()[0]
        rule.setContent {
            AppTheme {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    CameraBackdrop()
                    MemoDialog(
                        card = card, readMillis = 380, onSave = { _, _ -> }, onRetake = {},
                        initialMemo = memos[0],
                    )
                }
            }
        }
        settle(500)
        save(rule.onRoot(), "3_memo_background")
        save(rule.onNode(isDialog()), "3_memo_dialog")
    }

    @Test
    fun s4_list() {
        val (repo, _) = repoWithCards()
        rule.setContent { AppTheme { CardListScreen(repo = repo, onScan = {}, onOpen = {}) } }
        rule.waitUntil(5000) { rule.onAllNodesWithText("Jordan Rivers").fetchSemanticsNodes().isNotEmpty() }
        settle()
        save(rule.onRoot(), "4_list")
    }

    @Test
    @Config(qualifiers = "w400dp-h1900dp-xxhdpi")
    fun s5_detail() {
        val (repo, ids) = repoWithCards()
        rule.setContent { AppTheme { CardDetailScreen(repo = repo, id = ids[0], onBack = {}, onScanNext = {}) } }
        rule.waitUntil(5000) { rule.onAllNodesWithText("Add to contacts").fetchSemanticsNodes().isNotEmpty() }
        settle()
        save(rule.onRoot(), "5_detail")
    }
}
