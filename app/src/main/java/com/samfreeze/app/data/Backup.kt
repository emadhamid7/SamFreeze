package com.samfreeze.app.data

import com.samfreeze.app.model.Mode
import com.samfreeze.app.model.toStringSet
import org.json.JSONArray
import org.json.JSONObject

/** What a backup file holds. Files from older versions only have the first two lists. */
data class Backup(
    val frozen: Set<String>,
    val quickStop: Set<String>,
    val favorites: Set<String> = emptySet(),
    val modes: List<Mode> = emptyList()
) {
    fun toJson(): String = JSONObject()
        .put("version", 3)
        .put("frozenApps", JSONArray(frozen.sorted()))
        .put("quickStopList", JSONArray(quickStop.sorted()))
        .put("favorites", JSONArray(favorites.sorted()))
        .put("modes", Mode.listToJson(modes))
        .toString(2)

    companion object {
        /** Returns null when [text] is not a SamFreeze backup. */
        fun fromJson(text: String): Backup? = runCatching {
            val root = JSONObject(text)
            if (!root.has("frozenApps") && !root.has("quickStopList")) return null
            Backup(
                frozen = root.optJSONArray("frozenApps").toStringSet(),
                quickStop = root.optJSONArray("quickStopList").toStringSet(),
                favorites = root.optJSONArray("favorites").toStringSet(),
                modes = Mode.listFromJson(root.optJSONArray("modes"))
            )
        }.getOrNull()
    }
}
