package org.compactpocketapps.tramwatcher.ui

import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.compactpocketapps.tramwatcher.TransitStore
import org.compactpocketapps.tramwatcher.model.Station
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FavoritesStateTest {
    @Test
    fun ignoresChangesUntilExistingFavoritesAreLoaded() =
        runBlocking {
            val directory = createTempDirectory().toFile()
            try {
                val store = TransitStore(directory.path, directory.path)
                val saved = Station("12", "Saved")
                val restored = Station("13", "Restored")
                store.saveFavorites(listOf(saved))
                val favorites =
                    coroutineScope {
                        FavoritesState(store, this).also {
                            assertFalse(it.loaded)
                            it.setFavorite(restored, true)
                            assertTrue(it.stations.isEmpty())
                        }
                    }
                favorites.load()
                assertTrue(favorites.loaded)
                assertEquals(mapOf(saved.id to saved), favorites.stations)
            } finally {
                directory.deleteRecursively()
            }
        }

    @Test
    fun rapidChangesPersistTheLastSelection() =
        runBlocking {
            val directory = createTempDirectory().toFile()
            try {
                val store = TransitStore(directory.path, directory.path)
                val first = Station("12", "First")
                val second = Station("13", "Second")
                store.saveFavorites(listOf(first))
                coroutineScope {
                    val favorites = FavoritesState(store, this)
                    favorites.load()
                    assertEquals(first, favorites.stations[first.id])
                    favorites.setFavorite(second, true)
                    favorites.setFavorite(first, false)
                    assertEquals(mapOf(second.id to second), favorites.stations)
                }
                assertEquals(mapOf(second.id to second), store.readFavorites())
            } finally {
                directory.deleteRecursively()
            }
        }

    @Test
    fun saveFailureCanBeDismissedWithoutLosingTheInMemoryChange() =
        runBlocking {
            val file =
                kotlin.io.path
                    .createTempFile()
                    .toFile()
            try {
                val station = Station("12", "First")
                val favorites =
                    coroutineScope {
                        FavoritesState(TransitStore(file.path, file.path), this).also {
                            it.load()
                            it.setFavorite(station, true)
                        }
                    }
                assertTrue(favorites.saveFailed)
                favorites.dismissError()
                assertFalse(favorites.saveFailed)
                assertEquals(station, favorites.stations[station.id])
            } finally {
                file.delete()
            }
        }
}
