package com.arifsdocviewer.app.data

enum class DocumentType(
    val displayName: String,
    val shortBadge: String,
    val extension: String,
    val mimeType: String,
) {
    PDF(
        displayName = "PDF",
        shortBadge = "PDF",
        extension = "pdf",
        mimeType = "application/pdf",
    ),
    DOCX(
        displayName = "Word",
        shortBadge = "DOCX",
        extension = "docx",
        mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    ),
    XLSX(
        displayName = "Excel",
        shortBadge = "XLSX",
        extension = "xlsx",
        mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
    ),
    CSV(
        displayName = "CSV",
        shortBadge = "CSV",
        extension = "csv",
        mimeType = "text/csv",
    ),
    PPTX(
        displayName = "PowerPoint",
        shortBadge = "PPTX",
        extension = "pptx",
        mimeType = "application/vnd.openxmlformats-officedocument.presentationml.presentation",
    ),
    UNKNOWN(
        displayName = "File",
        shortBadge = "FILE",
        extension = "",
        mimeType = "*/*",
    );

    companion object {
        val supportedOpenMimeTypes: Array<String> = arrayOf(
            PDF.mimeType,
            DOCX.mimeType,
            XLSX.mimeType,
            CSV.mimeType,
            "text/comma-separated-values",
            PPTX.mimeType,
        )

        fun fromMimeOrName(mimeType: String?, fileName: String?): DocumentType {
            val mime = mimeType?.lowercase().orEmpty()
            val ext = fileName?.substringAfterLast('.', "")?.lowercase().orEmpty()
            return when {
                mime == PDF.mimeType || ext == "pdf" -> PDF
                mime == DOCX.mimeType || ext == "docx" -> DOCX
                mime == XLSX.mimeType || ext == "xlsx" -> XLSX
                mime == CSV.mimeType || mime == "text/comma-separated-values" || ext == "csv" -> CSV
                mime == PPTX.mimeType || ext == "pptx" -> PPTX
                else -> UNKNOWN
            }
        }
    }
}

data class RecentDocument(
    val uriString: String,
    val displayName: String,
    val type: DocumentType,
    val sizeBytes: Long,
    val lastOpenedEpochMs: Long,
    val modifiedEpochMs: Long = lastOpenedEpochMs,
    val addedEpochMs: Long = lastOpenedEpochMs,
    val isPinned: Boolean = false,
    val lastPageIndex: Int = 0,
)
