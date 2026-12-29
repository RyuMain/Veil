package com.example.veil

import com.example.veil.data.catalog.CatalogRepository
import com.example.veil.data.launch.AmCommandParser
import com.example.veil.data.launch.EmulatorLauncher
import com.example.veil.data.scan.RomScanner
import com.example.veil.data.scan.TitleCleaner
import com.example.veil.data.scrape.titleScore
import com.example.veil.data.scrape.yearFrom
import com.example.veil.domain.model.ExtraType
import com.example.veil.domain.model.PlatformDefinition
import com.example.veil.domain.model.PlayerDefinition
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TitleCleanerTest {
    @Test fun stripsTagsAndMovesArticle() {
        assertEquals(
            "The Legend of Zelda - A Link to the Past",
            TitleCleaner.clean("Legend of Zelda, The - A Link to the Past (USA) [!].sfc"),
        )
    }

    @Test fun underscoresBecomeSpaces() {
        assertEquals("Super Mario World", TitleCleaner.clean("Super_Mario_World.smc"))
    }

    @Test fun keepsDotsInNamesWithSpaces() {
        assertEquals("Dr. Mario", TitleCleaner.clean("Dr. Mario (World).nes"))
    }

    @Test fun sortKeyIgnoresArticles() {
        assertEquals("legend of zelda", TitleCleaner.sortKey("The Legend of Zelda"))
    }

    @Test fun extensionAndRegion() {
        assertEquals("chd", TitleCleaner.extension("Game (Europe).CHD"))
        assertEquals("eu", TitleCleaner.region("Game (Europe).CHD"))
        assertEquals("", TitleCleaner.extension("noext"))
    }

    @Test fun genericDiscNamesUseTheirFolder() {
        // ROMS/Xbox360/Angry Birds Trilogy/DVD.iso
        val dvd = com.example.veil.data.scan.ScannedFile("uri", "DVD.iso", 0, 0, "Angry Birds Trilogy", inSubfolder = true)
        assertEquals("Angry Birds Trilogy", TitleCleaner.clean(dvd.gameName))
        assertTrue(TitleCleaner.isGenericName("default.xex"))
        assertTrue(TitleCleaner.isGenericName("Disc 1.iso"))
        // A real file name, or a generic file directly in the ROM folder, keeps its own name.
        assertEquals("Halo 3.iso", TitleCleaner.gameName("Halo 3.iso", "Halo 3 Folder"))
        assertEquals("DVD.iso", dvd.copy(inSubfolder = false).gameName)
        assertFalse(TitleCleaner.isGenericName("Discworld.iso"))
    }
}

class AmCommandParserTest {
    @Test fun parsesComponentExtrasAndFlags() {
        val p = AmCommandParser.parse(
            "adb shell am start -n me.magnum.melonds/.ui.emulator.EmulatorActivity -a android.intent.action.MAIN " +
                "--es uri content://x/y --ez fast true --activity-clear-task"
        )
        assertEquals("me.magnum.melonds", p.packageName)
        assertEquals("me.magnum.melonds.ui.emulator.EmulatorActivity", p.template.activity)
        assertEquals("android.intent.action.MAIN", p.template.action)
        assertEquals(2, p.template.extras.size)
        assertEquals(ExtraType.BOOL, p.template.extras[1].type)
        assertTrue("CLEAR_TASK" in p.template.flags)
        assertTrue("NEW_TASK" in p.template.flags)
    }

    @Test fun quotedValuesKeepSpaces() {
        val p = AmCommandParser.parse("""-n a.b/.C --es PATH "/storage/emulated/0/Roms/My Game.nds"""")
        assertEquals("/storage/emulated/0/Roms/My Game.nds", p.template.extras.single().value)
    }
}

class LauncherTemplateTest {
    @Test fun substitutesKnownPlaceholdersOnly() {
        val out = EmulatorLauncher.substitute(
            "/data/data/{package}/cores/{core}_libretro_android.so {unknown}",
            mapOf("package" to "com.retroarch", "core" to "snes9x"),
        )
        assertEquals("/data/data/com.retroarch/cores/snes9x_libretro_android.so {unknown}", out)
    }
}

class ScraperHelpersTest {
    @Test fun yearParsing() {
        assertEquals(1991, yearFrom("1991-08-23"))
        assertNull(yearFrom("unknown"))
    }

    @Test fun titleSimilarity() {
        assertTrue(titleScore("Super Mario World", "Super Mario World") == 100)
        assertTrue(titleScore("Super Mario World", "Mario Kart") < 50)
    }

    @Test fun globIgnore() {
        assertTrue(RomScanner.globToRegex("*(beta)*").matches("game (beta).sfc"))
        assertFalse(RomScanner.globToRegex("bios").matches("biosphere"))
    }
}

/** Guards the bundled, data-driven catalogs against typos. */
class CatalogTest {
    private val json = Json { ignoreUnknownKeys = true }
    private fun asset(name: String) = File("src/main/assets/catalog/$name").readText()

    @Test fun catalogsParseAndReferenceKnownPlatforms() {
        val platforms = json.decodeFromString<List<PlatformDefinition>>(asset("platforms.json"))
        val players = json.decodeFromString<List<PlayerDefinition>>(asset("players.json"))
        val ids = platforms.map { it.id }.toSet()
        assertEquals("duplicate platform ids", platforms.size, ids.size)
        assertEquals("duplicate player ids", players.size, players.map { it.id }.toSet().size)
        players.forEach { pl ->
            pl.platforms.filter { it != "*" }.forEach { assertTrue("${pl.id} references unknown platform $it", it in ids) }
        }
        listOf("eden", "retroarch", "melonds", "duckstation", "m64plusfz", "dolphin", "azahar", "citra", "ppsspp", "vita3k", "nethersx2")
            .forEach { id -> assertTrue("missing profile $id", players.any { it.id == id }) }
    }

    @Test fun folderNamesMatchPlatforms() {
        val platforms = json.decodeFromString<List<PlatformDefinition>>(asset("platforms.json"))
        fun match(name: String) = CatalogRepository.matchFolder(platforms, name)?.id
        assertEquals("switch", match("NS"))
        assertEquals("switch", match("ns"))
        assertEquals("switch", match("N.S."))
        assertEquals("switch", match("Nintendo Switch"))
        assertEquals("nes", match("NES"))
        assertEquals("snes", match("SNES"))
        assertEquals("psx", match("PS1"))
        assertNull(match("Saves"))
    }
}
