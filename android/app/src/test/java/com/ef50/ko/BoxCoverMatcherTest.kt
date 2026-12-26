package com.ef50.ko

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BoxCoverMatcherTest {
    @Test fun sanitizesLibretroForbiddenCharacters() {
        assertEquals("Legend of Zelda, The_ A Link to the Past", BoxCoverMatcher.sanitizeLibretroName("Legend of Zelda, The: A Link to the Past"))
        assertEquals("R-Type III_ The Third Lightning", BoxCoverMatcher.sanitizeLibretroName("R-Type III: The Third Lightning"))
        assertEquals("Mario _ Luigi - Superstar Saga", BoxCoverMatcher.sanitizeLibretroName("Mario & Luigi - Superstar Saga"))
    }

    @Test fun normalizesTitlesAndLeadingArticles() {
        assertEquals("thelegendofzelda", BoxCoverMatcher.normalizeTitle("Legend of Zelda, The (USA) (Rev 1).nes"))
        assertEquals("thelegendofzelda", BoxCoverMatcher.normalizeTitle("The Legend of Zelda (Europe).sfc"))
        assertEquals("metalSlug".lowercase(), BoxCoverMatcher.normalizeTitle("Metal Slug [!] (World).zip"))
    }

    @Test fun matchesExactSanitizedAndTitleWithRegionPreference() {
        val repo = BoxCoverMatcher.IndexedRepo.fromFileNames(
            listOf(
                "Mario _ Luigi - Superstar Saga (USA).png",
                "Metroid Fusion (Japan).png",
                "Metroid Fusion (Europe).png",
                "Metroid Fusion (USA).png",
                "The Legend of Zelda (USA).png",
                "Metal Slug (World).png",
            )
        )
        assertEquals(
            "Mario _ Luigi - Superstar Saga (USA).png",
            BoxCoverMatcher.match("Mario & Luigi - Superstar Saga (USA).gba", "Mario & Luigi", repo),
        )
        assertEquals(
            "Metroid Fusion (USA).png",
            BoxCoverMatcher.match("Metroid Fusion (USA).gba", "Metroid Fusion", repo),
        )
        assertEquals(
            "Metroid Fusion (Japan).png",
            BoxCoverMatcher.match("Metroid Fusion (Japan) (Rev 1).gba", "Metroid Fusion", repo),
        )
        assertEquals(
            "The Legend of Zelda (USA).png",
            BoxCoverMatcher.match("Legend of Zelda, The (USA).nes", "Legend of Zelda, The", repo),
        )
        // Neo Geo set filename falls back to display title
        assertEquals(
            "Metal Slug (World).png",
            BoxCoverMatcher.match("mslug.zip", "Metal Slug", repo),
        )
        assertNull(BoxCoverMatcher.match("totally_unknown_homebrew_xyz.gba", "Unknown XYZ", repo))
    }
}
