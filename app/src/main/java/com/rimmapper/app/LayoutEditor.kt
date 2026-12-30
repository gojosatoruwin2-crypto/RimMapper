
package com.rimmapper.app

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject

private val EditorBackground = Color(0xFF101014)
private val EditorSurface = Color(0xFF1B1B23)
private val EditorPurple = Color(0xFF8B5CF6)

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
                val keys = obj.getJSONArray("keys")

                MappingItem(
                    id = obj.getLong("id"),
                    type = MappingType.valueOf(
                        obj.getString("type")
                    ),
                    name = obj.getString("name"),
                    keys = List(keys.length()) {
                        keys.getString(it)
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

@Composable
fun LayoutEditorScreen(
    profileName: String,
    context: Context
) {
    var items by remember(profileName) {
        mutableStateOf(
            LayoutStorage.load(context, profileName)
        )
    }

    var editingItem by remember {
        mutableStateOf<MappingItem?>(null)
    }

    var showDialog by remember {
        mutableStateOf(false)
    }

    fun saveItems(updated: List<MappingItem>) {
        items = updated
        LayoutStorage.save(context, profileName, updated)
    }

    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            "Редактор управления",
            color = Color.White,
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(6.dp))

        Text(
            "Профиль: $profileName",
            color = EditorPurple,
            fontSize = 13.sp
        )

        Spacer(Modifier.height(16.dp))

        EditorAddButton("＋ Добавить джойстик") {
            editingItem = MappingItem(
                id = System.currentTimeMillis(),
                type = MappingType.JOYSTICK,
                name = "Джойстик",
                keys = listOf("W", "A", "S", "D")
            )
            showDialog = true
        }

        EditorAddButton("＋ Добавить кнопку") {
            editingItem = MappingItem(
                id = System.currentTimeMillis(),
                type = MappingType.BUTTON,
                name = "Кнопка",
                keys = listOf("SPACE")
            )
            showDialog = true
        }

        EditorAddButton("＋ Добавить свайп") {
            editingItem = MappingItem(
                id = System.currentTimeMillis(),
                type = MappingType.SWIPE,
                name = "Свайп",
                keys = listOf("F")
            )
            showDialog = true
        }

        Spacer(Modifier.height(18.dp))

        Text(
            "Элементы раскладки (${items.size})",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp
        )

        Spacer(Modifier.height(10.dp))

        if (items.isEmpty()) {
            Text(
                "Раскладка пока пустая",
                color = Color(0xFF92929F)
            )
        }

        items.forEach { item ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 9.dp),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = EditorSurface
                )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp)
                ) {
                    Text(
                        item.name,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        when (item.type) {
                            MappingType.JOYSTICK -> "Виртуальный джойстик"
                            MappingType.BUTTON -> "Обычная кнопка"
                            MappingType.SWIPE -> "Свайп"
                        },
                        color = EditorPurple,
                        fontSize = 12.sp
                    )

                    Text(
                        "Клавиши: ${item.keys.joinToString(", ")}",
                        color = Color(0xFF92929F),
                        fontSize = 12.sp
                    )

                    Spacer(Modifier.height(8.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextButton(
                            onClick = {
                                editingItem = item
                                showDialog = true
                            }
                        ) {
                            Text("Изменить", color = EditorPurple)
                        }

                        TextButton(
                            onClick = {
                                saveItems(
                                    items.filterNot { it.id == item.id }
                                )
                            }
                        ) {
                            Text(
                                "Удалить",
                                color = Color(0xFFFF6B6B)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDialog && editingItem != null) {
        MappingEditDialog(
            item = editingItem!!,
            onDismiss = {
                showDialog = false
                editingItem = null
            },
            onSave = { updated ->
                val newItems = if (
                    items.any { it.id == updated.id }
                ) {
                    items.map {
                        if (it.id == updated.id) updated else it
                    }
                } else {
                    items + updated
                }

                saveItems(newItems)
                showDialog = false
                editingItem = null
            }
        )
    }
}

@Composable
private fun EditorAddButton(
    title: String,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .height(48.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = EditorSurface
        )
    ) {
        Text(title, color = Color.White)
    }
}

@Composable
private fun MappingEditDialog(
    item: MappingItem,
    onDismiss: () -> Unit,
    onSave: (MappingItem) -> Unit
) {
    var name by remember(item.id) {
        mutableStateOf(item.name)
    }

    var keys by remember(item.id) {
        mutableStateOf(item.keys.joinToString(", "))
    }

    var size by remember(item.id) {
        mutableStateOf(item.size.toString())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EditorSurface,
        title = {
            Text("Настройка элемента", color = Color.White)
        },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Название") },
                    singleLine = true
                )

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = keys,
                    onValueChange = { keys = it },
                    label = { Text("Клавиши через запятую") },
                    supportingText = {
                        Text("Например: W, A, S, D или I, J, K, L")
                    }
                )

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = size,
                    onValueChange = { size = it },
                    label = { Text("Размер") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val parsedKeys = keys
                        .split(",")
                        .map { it.trim().uppercase() }
                        .filter { it.isNotEmpty() }
                        .distinct()

                    onSave(
                        item.copy(
                            name = name.trim().ifEmpty {
                                item.name
                            },
                            keys = parsedKeys,
                            size = size.toFloatOrNull()
                                ?.coerceIn(30f, 300f)
                                ?: item.size
                        )
                    )
                }
            ) {
                Text("Сохранить", color = EditorPurple)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = Color.Gray)
            }
        }
    )
}
