package com.arifsdocviewer.app.data

import android.content.Context
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.recentDocsDataStore: DataStore<Preferences> by preferencesDataStore(name = "recent_docs")

class RecentFilesRepository(private val context: Context) {

    private val recentsKey = stringPreferencesKey("recent_documents_json")

    val recentDocuments: Flow<List<RecentDocument>> = context.recentDocsDataStore.data.map { prefs ->
        decodeRecents(prefs[recentsKey].orEmpty())
    }

    suspend fun recordOpened(uri: Uri): SafFileMetadata {
        SafFileHelper.takePersistablePermissions(context, uri)
        val metadata = SafFileHelper.getMetadata(context, uri)
        val now = System.currentTimeMillis()
        context.recentDocsDataStore.edit { prefs ->
            val current = decodeRecents(prefs[recentsKey].orEmpty()).toMutableList()
            val existing = current.firstOrNull { it.uriString == uri.toString() }
            val existingPinned = existing?.isPinned ?: false
            val preservedAdded = existing?.addedEpochMs?.takeIf { it > 0L }
                ?: metadata.addedEpochMs.takeIf { it > 0L }
                ?: now
            val effectiveMod = metadata.modifiedEpochMs.takeIf { it > 0L }
                ?: existing?.modifiedEpochMs?.takeIf { it > 0L }
                ?: now
            val preservedPage = existing?.lastPageIndex ?: 0
            current.removeAll { it.uriString == uri.toString() }
            current.add(
                0,
                RecentDocument(
                    uriString = uri.toString(),
                    displayName = metadata.displayName,
                    type = metadata.type,
                    sizeBytes = metadata.sizeBytes,
                    lastOpenedEpochMs = now,
                    modifiedEpochMs = effectiveMod,
                    addedEpochMs = preservedAdded,
                    isPinned = existingPinned,
                    lastPageIndex = preservedPage,
                ),
            )
            prefs[recentsKey] = encodeRecents(sortRecents(current).take(50))
        }
        return metadata
    }

    suspend fun getLastPage(uriString: String): Int =
        recentDocuments.first().firstOrNull { it.uriString == uriString }?.lastPageIndex ?: 0

    suspend fun updateLastPage(uriString: String, pageIndex: Int) {
        val safePage = pageIndex.coerceAtLeast(0)
        context.recentDocsDataStore.edit { prefs ->
            val current = decodeRecents(prefs[recentsKey].orEmpty())
            val existing = current.firstOrNull { it.uriString == uriString } ?: return@edit
            if (existing.lastPageIndex == safePage) return@edit
            val updated = current.map { doc ->
                if (doc.uriString == uriString) doc.copy(lastPageIndex = safePage) else doc
            }
            prefs[recentsKey] = encodeRecents(updated)
        }
    }

    suspend fun renameRecent(oldUriString: String, newUriString: String, newDisplayName: String) {
        context.recentDocsDataStore.edit { prefs ->
            val updated = decodeRecents(prefs[recentsKey].orEmpty()).map { doc ->
                if (doc.uriString == oldUriString) {
                    doc.copy(
                        uriString = newUriString,
                        displayName = newDisplayName,
                        modifiedEpochMs = System.currentTimeMillis(),
                    )
                } else doc
            }
            prefs[recentsKey] = encodeRecents(updated)
        }
    }

    suspend fun togglePin(uriString: String) {
        context.recentDocsDataStore.edit { prefs ->
            val updated = decodeRecents(prefs[recentsKey].orEmpty()).map { doc ->
                if (doc.uriString == uriString) doc.copy(isPinned = !doc.isPinned) else doc
            }
            prefs[recentsKey] = encodeRecents(sortRecents(updated))
        }
    }

    suspend fun removeRecent(uriString: String) {
        context.recentDocsDataStore.edit { prefs ->
            val current = decodeRecents(prefs[recentsKey].orEmpty()).filterNot { it.uriString == uriString }
            prefs[recentsKey] = encodeRecents(current)
        }
    }

    suspend fun clearAll() {
        context.recentDocsDataStore.edit { prefs ->
            prefs[recentsKey] = "[]"
        }
    }

    private fun sortRecents(items: List<RecentDocument>): List<RecentDocument> =
        items.sortedWith(
            compareByDescending<RecentDocument> { it.isPinned }
                .thenByDescending { it.lastOpenedEpochMs },
        )

    private fun encodeRecents(items: List<RecentDocument>): String {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject().apply {
                    put("uri", item.uriString)
                    put("name", item.displayName)
                    put("type", item.type.name)
                    put("size", item.sizeBytes)
                    put("ts", item.lastOpenedEpochMs)
                    put("mod", item.modifiedEpochMs)
                    put("added", item.addedEpochMs)
                    put("pinned", item.isPinned)
                    put("page", item.lastPageIndex)
                },
            )
        }
        return array.toString()
    }

    private fun decodeRecents(json: String): List<RecentDocument> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(json)
            sortRecents(
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.getJSONObject(i)
                        val type = runCatching {
                            DocumentType.valueOf(obj.optString("type", DocumentType.UNKNOWN.name))
                        }.getOrDefault(DocumentType.UNKNOWN)
                        val lastOpened = obj.optLong("ts", 0L)
                        val mod = obj.optLong("mod", lastOpened).takeIf { it > 0L } ?: lastOpened
                        val added = obj.optLong("added", mod).takeIf { it > 0L } ?: mod
                        add(
                            RecentDocument(
                                uriString = obj.getString("uri"),
                                displayName = obj.optString("name", "Document"),
                                type = type,
                                sizeBytes = obj.optLong("size", -1L),
                                lastOpenedEpochMs = lastOpened,
                                modifiedEpochMs = mod,
                                addedEpochMs = added,
                                isPinned = obj.optBoolean("pinned", false),
                                lastPageIndex = obj.optInt("page", 0).coerceAtLeast(0),
                            ),
                        )
                    }
                },
            )
        }.getOrDefault(emptyList())
    }
}
