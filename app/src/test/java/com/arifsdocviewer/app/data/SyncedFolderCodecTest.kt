package com.arifsdocviewer.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SyncedFolderCodecTest {

    @Test
    fun encodeAndDecode_roundTripsMultipleFoldersAndEscapesDelimiters() {
        val folders = listOf(
            SyncedFolder("content://com.android.externalstorage.documents/tree/primary%3ADocuments", "Documents"),
            SyncedFolder("content://com.android.externalstorage.documents/tree/primary%3AWork%20PDFs", "Work | 100% Done"),
            // Duplicate URI should be deduplicated
            SyncedFolder("content://com.android.externalstorage.documents/tree/primary%3ADocuments", "Duplicate"),
        )
        val encoded = SyncedFolderCodec.encode(folders)
        val decoded = SyncedFolderCodec.decode(encoded)

        assertEquals(2, decoded.size)
        assertEquals("Documents", decoded[0].label)
        assertEquals("content://com.android.externalstorage.documents/tree/primary%3ADocuments", decoded[0].uriString)
        assertEquals("Work | 100% Done", decoded[1].label)
    }

    @Test
    fun decode_handlesNullOrBlankSafely() {
        assertEquals(emptyList<SyncedFolder>(), SyncedFolderCodec.decode(null))
        assertEquals(emptyList<SyncedFolder>(), SyncedFolderCodec.decode("   "))
    }
}
