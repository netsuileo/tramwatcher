package org.compactpocketapps.tramwatcher

import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class StationStoreTest {
    private val stops = listOf(Station("701", "Вонсовского", 209), Station("702", "Вонсовского"))

    @Test
    fun expiresCatalogButKeepsFavoritesAcrossRestarts() = runBlocking {
        val directory = createTempDirectory().toFile()
        fun reopen() = StationStore(File(directory, "data").path, File(directory, "cache").path)
        try {
            val now = Instant.parse("2026-12-29T18:00:00Z")
            val store = reopen()
            assertNull(store.readCatalog(now))
            store.saveCatalog(stops, now)
            store.saveFavorites(stops)

            val restored = reopen()
            assertEquals(stops, restored.readCatalog(now + 24.hours - 1.seconds))
            assertNull(restored.readCatalog(now + 24.hours))
            assertNull(restored.readCatalog(now - 1.seconds))
            assertEquals(stops, restored.readFavorites().values.toList())
            restored.saveFavorites(stops.drop(1))
            assertEquals(mapOf("702" to stops.last()), reopen().readFavorites())
            restored.saveFavorites(emptyList())
            assertEquals(emptyMap(), reopen().readFavorites())
        } finally {
            directory.deleteRecursively()
        }
        Unit
    }
}
