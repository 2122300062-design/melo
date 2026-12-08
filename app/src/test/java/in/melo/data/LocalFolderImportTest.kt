package `in`.melo.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LocalFolderImportTest {
    private val storage = "com.android.externalstorage.documents"
    private val downloads = "com.android.providers.downloads.documents"

    @Test fun primaryStorageFolderKeepsItsPathWithATrailingSlash() {
        assertEquals(MediaStoreFolder("external_primary", "Music/Rock/"), mediaStoreFolder(storage, "primary:Music/Rock"))
        assertEquals("Rock", mediaStoreFolder(storage, "primary:Music/Rock")?.name)
    }

    @Test fun volumeRootMatchesTheWholeVolume() {
        val root = mediaStoreFolder(storage, "primary:")
        assertEquals(MediaStoreFolder("external_primary", ""), root)
        assertNull(root?.name)
    }

    @Test fun sdCardVolumeIsLowercasedLikeMediaStoreNamesIt() {
        assertEquals(MediaStoreFolder("1234-abcd", "Albums/"), mediaStoreFolder(storage, "1234-ABCD:Albums"))
    }

    @Test fun downloadsProviderFoldersMapToPrimaryStorage() {
        assertEquals(MediaStoreFolder("external_primary", "Download/"), mediaStoreFolder(downloads, "downloads"))
        assertEquals(MediaStoreFolder("external_primary", "Download/Mix/"), mediaStoreFolder(downloads, "raw:/storage/emulated/0/Download/Mix"))
        assertNull(mediaStoreFolder(downloads, "msf:42"))
    }

    @Test fun otherProvidersAreRefused() {
        assertNull(mediaStoreFolder("com.google.android.apps.docs.storage", "acc=1;doc=abc"))
        assertNull(mediaStoreFolder(storage, "no-separator"))
    }

    @Test fun likeWildcardsInFolderNamesAreEscaped() {
        assertEquals("""Music/50\%\_off\\/""", likeEscape("""Music/50%_off\/"""))
        assertEquals("Music/Rock/", likeEscape("Music/Rock/"))
    }

    @Test fun sdCardFolderIsQueriedAndAddressedOnItsOwnVolume() {
        val query = folderQuery(mediaStoreFolder(storage, "1234-ABCD:Albums")!!, sdk = 29)
        assertEquals("content://media/1234-abcd/audio/media", query.collection)
        assertEquals("content://media/1234-abcd/audio/media/42", query.trackUri(42))
        assertEquals(listOf("Albums/%"), query.args)
    }

    @Test fun primaryFolderIsQueriedOnThePrimaryVolume() {
        val query = folderQuery(mediaStoreFolder(storage, "primary:Music")!!, sdk = 29)
        assertEquals("content://media/external_primary/audio/media/42", query.trackUri(42))
    }

    @Test fun beforeAndroid10AnSdCardFolderIsSelectedByPathOnTheExternalVolume() {
        val query = folderQuery(mediaStoreFolder(storage, "1234-ABCD:Albums")!!, sdk = 28)
        assertEquals("content://media/external/audio/media/42", query.trackUri(42))
        assertEquals(listOf("/storage/1234-ABCD/Albums/%"), query.args)
        assertNull(query.order)
    }

    @Test fun beforeAndroid10TrackNumberWinsOverFileNameInsideAFolder() {
        fun track(path: String, number: Int) =
            FolderTrack(Music("$LOCAL_TRACK_PREFIX$path", path, "", MusicKind.Track), "/storage/emulated/0/Music/$path", number)
        val sorted = inFolderOrder(listOf(
            track("B/a-first-by-name.mp3", 2),
            track("A/a-last.mp3", 3),
            track("B/z-last-by-name.mp3", 1),
            track("A/z-first.mp3", 1),
            track("A/Same-b.mp3", 2),
            track("A/same-a.mp3", 2),
            track("A/Disc/a.mp3", 1),
        ))
        assertEquals(
            listOf(
                "A/z-first.mp3", "A/same-a.mp3", "A/Same-b.mp3", "A/a-last.mp3", "A/Disc/a.mp3",
                "B/z-last-by-name.mp3", "B/a-first-by-name.mp3",
            ),
            sorted.map(Music::title),
        )
    }
}
