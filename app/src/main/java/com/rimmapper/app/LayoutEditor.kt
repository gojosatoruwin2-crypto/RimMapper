
package com.rimmapper.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

enum class MappingType {
    JOYSTICK,
    BUTTON,
    SWIPE
}

data class MappingItem(
    val id: Long,
    val type: MappingType,
    val name: String,
    val keys: List<String>,
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val size: Float = 100f,
    val endX: Float = 0.8f,
    val endY: Float = 0.5f
)

object LayoutStorage {

    private const val PREFS = "rimmapper_layouts"

    fun save(
        context: Context,
        profile: String,
        items: List<MappingItem>
    ) {
        val array = JSONArray()

        items.forEach { item ->
            array.put(JSONObject().apply {
                put("id", item.id)
                put("type", item.type.name)
                put("name", item.name)
                put("keys", JSONArray(item.keys))
                put("x", item.x.toDouble())
                put("y", item.y.toDouble())
                put("size", item.size.toDouble())
                put("endX", item.endX.toDouble())
                put("endY", item.endY.toDouble())
            })
        }

        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(profile, array.toString())
            .apply()
    }

    fun load(
        context: Context,
        profile: String
    ): List<MappingItem> {
        return try {
            val json = context.getSharedPreferences(
                PREFS,
                Context.MODE_PRIVATE
            ).getString(profile, "[]") ?: "[]"

            val array = JSONArray(json)

            List(array.length()) { index ->
                val obj = array.getJSONObject(index)
                val keysArray = obj.getJSONArray("keys")

                MappingItem(
                    id = obj.getLong("id"),
                    type = MappingType.valueOf(
                        obj.getString("type")
                    ),
                    name = obj.getString("name"),
                    keys = List(keysArray.length()) {
                        keysArray.getString(it)
                    },
                    x = obj.optDouble("x", 0.5).toFloat(),
                    y = obj.optDouble("y", 0.5).toFloat(),
                    size = obj.optDouble("size", 100.0).toFloat(),
                    endX = obj.optDouble("endX", 0.8).toFloat(),
                    endY = obj.optDouble("endY", 0.5).toFloat()
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }
}
