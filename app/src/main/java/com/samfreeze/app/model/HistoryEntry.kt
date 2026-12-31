package com.samfreeze.app.model

import org.json.JSONArray
import org.json.JSONObject

enum class HistoryAction { FREEZE, UNFREEZE, FORCE_STOP, UNINSTALL, RESTORE, CLEAR_CACHE }

/** One thing SamFreeze did, kept so it can be looked up (and undone) later. */
data class HistoryEntry(
    val time: Long,
    val action: HistoryAction,
    val packages: List<String>,
    val label: String
) {
    fun toJson(): JSONObject = JSONObject()
        .put("time", time)
        .put("action", action.name)
        .put("packages", JSONArray(packages))
        .put("label", label)

    companion object {
        const val MAX_ENTRIES = 100

        fun listFromJson(text: String?): List<HistoryEntry> = runCatching {
            val array = JSONArray(text ?: return emptyList())
            (0 until array.length()).mapNotNull { i ->
                val o = array.optJSONObject(i) ?: return@mapNotNull null
                val action = HistoryAction.values().firstOrNull { it.name == o.optString("action") }
                    ?: return@mapNotNull null
                HistoryEntry(o.optLong("time"), action, o.optJSONArray("packages").toStringSet().toList(), o.optString("label"))
            }
        }.getOrDefault(emptyList())
    }
}
