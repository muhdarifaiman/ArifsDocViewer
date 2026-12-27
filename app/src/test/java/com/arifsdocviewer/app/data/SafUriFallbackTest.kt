package com.arifsdocviewer.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SafUriFallbackTest {

    @Test
    fun parseExternalStorageRelativePath_parsesStandardAndEncodedPrimaryUris() {
        val sample = "content://com.android.externalstorage.documents/document/primary%3ADownload%2Fedited_PARTLIST-QJMotor-SRV250.pdf"
        assertEquals(
            "Download/edited_PARTLIST-QJMotor-SRV250.pdf",
            SafFileHelper.parseExternalStorageRelativePath(sample),
        )

        val withSpacesAndPlus = "content://com.android.externalstorage.documents/document/primary%3ADocuments%2FMy%20File+v2.pdf"
        assertEquals(
            "Documents/My File+v2.pdf",
            SafFileHelper.parseExternalStorageRelativePath(withSpacesAndPlus),
        )
    }

    @Test
    fun parseExternalStorageRelativePath_handlesTreeDocumentUris() {
        val treeDoc = "content://com.android.externalstorage.documents/tree/primary%3ADownload/document/primary%3ADownload%2FReports%2FQ1.xlsx"
        assertEquals(
            "Download/Reports/Q1.xlsx",
            SafFileHelper.parseExternalStorageRelativePath(treeDoc),
        )
    }

    @Test
    fun parseExternalStorageRelativePath_rejectsNonPrimaryTraversalAndOtherProviders() {
        assertNull(
            SafFileHelper.parseExternalStorageRelativePath(
                "content://com.android.externalstorage.documents/document/1234-5678%3ADownload%2Ffile.pdf",
            ),
        )
        assertNull(
            SafFileHelper.parseExternalStorageRelativePath(
                "content://com.android.externalstorage.documents/document/primary%3ADownload%2F..%2Fsecret.pdf",
            ),
        )
        assertNull(
            SafFileHelper.parseExternalStorageRelativePath(
                "content://com.google.android.apps.docs.storage/document/acc%3D1%3Bdoc%3D42",
            ),
        )
    }

    @Test
    fun isPermissionDeniedError_detectsSecurityExceptionsAndNestedCauses() {
        assertTrue(SafFileHelper.isPermissionDeniedError(SecurityException("Permission Denial")))
        assertTrue(SafFileHelper.isPermissionDeniedError(RuntimeException("wrapper", SecurityException("denied"))))
        assertTrue(SafFileHelper.isPermissionDeniedError(IllegalStateException("Permission Denial: reading uri")))
        assertFalse(SafFileHelper.isPermissionDeniedError(java.io.IOException("Corrupt PDF")))
    }
}
