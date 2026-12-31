package com.samfreeze.app.model

import org.json.JSONArray
import org.json.JSONObject

/** A named set of apps that is frozen or unfrozen together, by hand or on a [schedule]. */
data class Mode(val id: String, val name: String, val packages: Set<String>, val schedule: ModeSchedule? = null) {

    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("packages", JSONArray(packages.sorted()))
        .apply { schedule?.let { put("schedule", it.toJson()) } }

    companion object {
        fun listToJson(modes: List<Mode>): JSONArray = JSONArray().apply { modes.forEach { put(it.toJson()) } }

        fun listFromJson(array: JSONArray?): List<Mode> {
            if (array == null) return emptyList()
            return (0 until array.length()).mapNotNull { i ->
                val o = array.optJSONObject(i) ?: return@mapNotNull null
                val name = o.optString("name").ifBlank { return@mapNotNull null }
                Mode(
                    o.optString("id").ifBlank { name }, name, o.optJSONArray("packages").toStringSet(),
                    ModeSchedule.fromJson(o.optJSONObject("schedule"))
                )
            }
        }
    }
}

fun JSONArray?.toStringSet(): Set<String> {
    if (this == null) return emptySet()
    return (0 until length()).mapNotNullTo(LinkedHashSet()) { i -> optString(i).ifBlank { null } }
}
