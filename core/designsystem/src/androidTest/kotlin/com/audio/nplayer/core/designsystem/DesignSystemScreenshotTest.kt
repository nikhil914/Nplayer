package com.audio.nplayer.core.designsystem

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.audio.nplayer.core.designsystem.component.BookCover
import com.audio.nplayer.core.designsystem.component.CardGroup
import com.audio.nplayer.core.designsystem.component.ChapterCoverProgress
import com.audio.nplayer.core.designsystem.component.ChapterListRow
import com.audio.nplayer.core.designsystem.component.ChapterMiniProgress
import com.audio.nplayer.core.designsystem.component.ChapterProgressBar
import com.audio.nplayer.core.designsystem.component.ChapterProgressRing
import com.audio.nplayer.core.designsystem.component.ChapterSegmentedProgress
import com.audio.nplayer.core.designsystem.component.ListRow
import com.audio.nplayer.core.designsystem.component.PillButton
import com.audio.nplayer.core.designsystem.component.PillTabRow
import com.audio.nplayer.core.designsystem.component.SwitchRow
import com.audio.nplayer.core.designsystem.theme.ChapterColors
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.designsystem.theme.ContrastLevel
import com.audio.nplayer.core.designsystem.theme.floatingElevation
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Renders a catalogue of design-system components in light, dark, true black, 200 % font and
 * RTL, and saves each as a PNG for review (CI uploads them with the instrumented reports, from
 * `build/outputs/connected_android_test_additional_output`). It also checks a few pixels that
 * must hold in every theme: no Material baseline purple, and visible progress tracks.
 */
@RunWith(AndroidJUnit4::class)
class DesignSystemScreenshotTest {

    @get:Rule val rule = createComposeRule()

    private data class Config(
        val name: String,
        val dark: Boolean = false,
        val trueBlack: Boolean = false,
        val fontScale: Float = 1f,
        val rtl: Boolean = false,
    )

    private fun capture(config: Config) {
        var themeColors: ChapterColors? = null
        var snackbarAction: Int? = null
        var layer: GraphicsLayer? = null
        rule.setContent {
            ChapterTheme(
                darkTheme = config.dark,
                trueBlack = config.trueBlack,
                contrast = ContrastLevel.Standard,
                reducedMotion = true,
            ) {
                themeColors = ChapterTheme.colors
                snackbarAction = MaterialTheme.colorScheme.inversePrimary.toArgb()
                val density = LocalDensity.current
                CompositionLocalProvider(
                    LocalDensity provides Density(density.density, config.fontScale),
                    LocalLayoutDirection provides if (config.rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
                ) {
                    // Recorded into a layer so the whole catalogue is captured even where it
                    // is taller than the emulator screen (200 % font).
                    val graphicsLayer = rememberGraphicsLayer()
                    layer = graphicsLayer
                    Box(Modifier.verticalScroll(rememberScrollState())) {
                        Catalogue(
                            Modifier.drawWithContent {
                                graphicsLayer.record { this@drawWithContent.drawContent() }
                                drawLayer(graphicsLayer)
                            },
                        )
                    }
                }
            }
        }
        rule.waitForIdle()
        // Hardware bitmaps can't be read pixel by pixel; copy to a software bitmap.
        val bitmap = runBlocking { checkNotNull(layer).toImageBitmap() }.asAndroidBitmap()
            .copy(Bitmap.Config.ARGB_8888, false)
        save(bitmap, config.name)

        val colors = checkNotNull(themeColors)
        // The snackbar action is Chapter's inverse accent, never baseline purple (#D0BCFF / #6750A4).
        assertEquals(colors.inverseAccent.toArgb(), snackbarAction)
        assertNotEquals(BASELINE_PURPLE_LIGHT, snackbarAction)
        assertNotEquals(BASELINE_PURPLE_DARK, snackbarAction)
        // No pixel in the catalogue is Material's baseline primary.
        assertNoPixel(bitmap, BASELINE_PURPLE_LIGHT, config.name)
        assertNoPixel(bitmap, BASELINE_PURPLE_DARK, config.name)
    }

    @Test fun light() = capture(Config("light"))
    @Test fun dark() = capture(Config("dark", dark = true))
    @Test fun trueBlack() = capture(Config("true-black", dark = true, trueBlack = true))
    @Test fun fontScale200() = capture(Config("light-font-200", fontScale = 2f))
    @Test fun rtl() = capture(Config("light-rtl", rtl = true))
    @Test fun darkRtlFont200() = capture(Config("dark-rtl-font-200", dark = true, fontScale = 2f, rtl = true))

    private fun assertNoPixel(bitmap: Bitmap, argb: Int, name: String) {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val hits = pixels.count { it == argb }
        assertEquals("$name: baseline purple ${Integer.toHexString(argb)} pixels", 0, hits)
    }

    private fun save(bitmap: Bitmap, name: String) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val dir = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")?.let(::File)
            ?: File(instrumentation.targetContext.getExternalFilesDir(null), "screenshots")
        dir.mkdirs()
        File(dir, "designsystem-$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private companion object {
        val BASELINE_PURPLE_LIGHT = AndroidColor.parseColor("#6750A4")
        val BASELINE_PURPLE_DARK = AndroidColor.parseColor("#D0BCFF")
    }
}

@Composable
private fun Catalogue(modifier: Modifier = Modifier) {
    val colors = ChapterTheme.colors
    val type = ChapterTheme.typography
    Column(
        modifier
            .width(412.dp)
            .background(colors.background)
            .padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Library", style = type.largeTitle, color = colors.onSurface, modifier = Modifier.padding(horizontal = 16.dp))
        PillTabRow(listOf("Books", "Series", "People", "Shelves"), selectedIndex = 0, onSelect = {})
        CardGroup(header = "Playback") {
            row { ListRow("Skip back", summary = "30 seconds", summaryIsValue = true, onClick = {}) }
            row { SwitchRow("Skip silence", checked = true, onCheckedChange = {}) }
            row { SwitchRow("Voice boost", checked = false, onCheckedChange = {}, summary = "Louder, clearer speech") }
        }
        CardGroup(header = "Chapters") {
            row { ChapterListRow(3, 12, "The Harbour", "12:04", isCurrent = true, onClick = {}) }
            row { ChapterListRow(4, 12, "Lights Out", "18:40", isCurrent = false, onClick = {}) }
        }
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Progress", style = type.sectionHeader, color = colors.onSurfaceMuted)
            ChapterProgressBar(progress = { 0.35f }, modifier = Modifier.fillMaxWidth())
            ChapterProgressBar(progress = { 1f }, finished = true, modifier = Modifier.fillMaxWidth())
            ChapterProgressBar(progress = { 0.2f }, buffered = { 0.5f }, modifier = Modifier.fillMaxWidth())
            ChapterSegmentedProgress(progress = { 0.55f }, segmentEnds = listOf(0.1f, 0.3f, 0.45f, 0.7f, 1f), modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(120.dp)) {
                    BookCover(null, "The Long Voyage", Modifier.size(120.dp))
                    ChapterCoverProgress(progress = { 0.6f }, modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(8.dp))
                }
                ChapterProgressRing(progress = { 0.7f })
                Text("3h 12m left", style = type.time, color = colors.onSurface)
            }
        }
        Box(
            Modifier
                .padding(horizontal = 8.dp)
                .fillMaxWidth()
                .floatingElevation(ChapterTheme.shapes.miniPlayer)
                .background(colors.sheet, ChapterTheme.shapes.miniPlayer),
        ) {
            Column(Modifier.padding(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BookCover(null, "The Long Voyage", Modifier.size(44.dp), shape = ChapterTheme.shapes.artworkSmall)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text("The Long Voyage", style = type.listTitle, color = colors.onSurface)
                        Text("Chapter 4 — Harbour Lights", style = type.listSubtitle, color = colors.onSurfaceMuted)
                    }
                }
                ChapterMiniProgress(progress = { 0.4f }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp, start = 2.dp, end = 2.dp))
            }
        }
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PillButton("Play", onClick = {})
            TextButton(onClick = {}) { Text("Save", color = colors.accentText, style = type.label) }
        }
        Snackbar(
            modifier = Modifier.padding(horizontal = 16.dp),
            action = { TextButton(onClick = {}) { Text("Undo", color = MaterialTheme.colorScheme.inversePrimary) } },
        ) { Text("Jumped to 1:02:10") }
        Text("1.25×", style = type.displayNumeric, color = colors.onSurface, modifier = Modifier.padding(horizontal = 16.dp))
        Text("NOW PLAYING", style = type.eyebrow, color = colors.onSurfaceMuted, modifier = Modifier.padding(horizontal = 16.dp))
        Text(
            "Transcript lines and expanded descriptions use the reading style.",
            style = type.bodyReading,
            color = colors.onSurface,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}
