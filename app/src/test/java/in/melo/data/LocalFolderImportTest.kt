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
}
