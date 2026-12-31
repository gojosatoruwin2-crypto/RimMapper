
package com.rimmapper.app

import android.content.Context
import android.view.KeyEvent as AndroidKeyEvent
import android.view.View
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONArray
import org.json.JSONObject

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
    val endY: Float = 0.5f,
    val alpha: Float = 0.85f
)

object LayoutStorage {
    private const val PREFS = "rimmapper_layouts"
    const val SLOT_COUNT = 5

    private fun slotKey(profile: String, slot: Int): String {
        return "${profile}_slot_${slot.coerceIn(1, SLOT_COUNT)}"
    }

    fun save(
        context: Context,
        profile: String,
        items: List<MappingItem>
    ) {
        save(context, profile, 1, items)
    }

    fun save(
        context: Context,
        profile: String,
        slot: Int,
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
                put("alpha", item.alpha.toDouble())
            })
        }

        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(slotKey(profile, slot), array.toString())
            .apply()
    }

    fun load(
        context: Context,
        profile: String
    ): List<MappingItem> {
        return load(context, profile, 1)
    }

    fun load(
        context: Context,
        profile: String,
        slot: Int
    ): List<MappingItem> {
        return try {
            val prefs = context.getSharedPreferences(
                PREFS,
                Context.MODE_PRIVATE
            )

            val key = slotKey(profile, slot)

            val json = if (prefs.contains(key)) {
                prefs.getString(key, "[]") ?: "[]"
            } else if (slot == 1) {
                prefs.getString(profile, "[]") ?: "[]"
            } else {
                "[]"
            }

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
                    endY = obj.optDouble("endY", 0.5).toFloat(),
                    alpha = obj.optDouble("alpha", 0.85)
                        .toFloat()
                        .coerceIn(0.1f, 1f)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun loadActiveSlot(
        context: Context,
        profile: String
    ): Int {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt("active_$profile", 1)
            .coerceIn(1, SLOT_COUNT)
    }

    fun saveActiveSlot(
        context: Context,
        profile: String,
        slot: Int
    ) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(
                "active_$profile",
                slot.coerceIn(1, SLOT_COUNT)
            )
            .apply()
    }
}

@Composable
fun LayoutEditorScreen(profileName: String, context: Context) {
    var selectedSlot by remember(profileName) {
        mutableIntStateOf(
            LayoutStorage.loadActiveSlot(context, profileName)
        )
    }

    var items by remember(profileName, selectedSlot) {
        mutableStateOf(
            LayoutStorage.load(context, profileName, selectedSlot)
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
        LayoutStorage.save(
            context,
            profileName,
            selectedSlot,
            updated
        )
    }

    Column(Modifier.fillMaxWidth()) {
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

        Text(
            "Слоты раскладки",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp
        )

        Spacer(Modifier.height(9.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            for (slot in 1..LayoutStorage.SLOT_COUNT) {
                val selected = selectedSlot == slot

                Button(
                    onClick = {
                        LayoutStorage.saveActiveSlot(
                            context,
                            profileName,
                            slot
                        )
                        selectedSlot = slot
                    },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(
                        horizontal = 0.dp,
                        vertical = 10.dp
                    ),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selected) {
                            EditorPurple
                        } else {
                            EditorSurface
                        }
                    )
                ) {
                    Text(
                        "$slot",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Text(
            "Выбран слот $selectedSlot",
            color = EditorPurple,
            fontSize = 12.sp
        )

        Spacer(Modifier.height(18.dp))

        EditorAddButton("＋ Добавить джойстик") {
            editingItem = MappingItem(
                System.currentTimeMillis(),
                MappingType.JOYSTICK,
                "Джойстик",
                listOf("W", "A", "S", "D")
            )
            showDialog = true
        }

        EditorAddButton("＋ Добавить кнопку") {
            editingItem = MappingItem(
                System.currentTimeMillis(),
                MappingType.BUTTON,
                "Кнопка",
                listOf("SPACE")
            )
            showDialog = true
        }

        EditorAddButton("＋ Добавить свайп") {
            editingItem = MappingItem(
                System.currentTimeMillis(),
                MappingType.SWIPE,
                "Свайп",
                listOf("F")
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
                Column(Modifier.padding(14.dp)) {
                    Text(
                        item.name,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        when (item.type) {
                            MappingType.JOYSTICK ->
                                "Виртуальный джойстик"

                            MappingType.BUTTON ->
                                "Обычная кнопка"

                            MappingType.SWIPE ->
                                "Свайп"
                        },
                        color = EditorPurple,
                        fontSize = 12.sp
                    )

                    Text(
                        "Клавиши: ${item.keys.joinToString(", ")}",
                        color = Color(0xFF92929F),
                        fontSize = 12.sp
                    )

                    Text(
                        "Размер: ${item.size.toInt()} · Прозрачность: ${(item.alpha * 100).toInt()}%",
                        color = Color(0xFF92929F),
                        fontSize = 12.sp
                    )

                    Spacer(Modifier.height(8.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextButton(onClick = {
                            editingItem = item
                            showDialog = true
                        }) {
                            Text(
                                "Изменить",
                                color = EditorPurple
                            )
                        }

                        TextButton(onClick = {
                            saveItems(
                                items.filterNot {
                                    it.id == item.id
                                }
                            )
                        }) {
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
    val context = LocalContext.current

    var name by remember(item.id) {
        mutableStateOf(item.name)
    }

    var keys by remember(item.id) {
        mutableStateOf(
            if (item.type == MappingType.JOYSTICK) {
                (0 until 4).map {
                    item.keys.getOrElse(it) { "" }
                }
            } else {
                listOf(item.keys.firstOrNull() ?: "")
            }
        )
    }

    var size by remember(item.id) {
        mutableStateOf(item.size.toString())
    }

    var alpha by remember(item.id) {
        mutableFloatStateOf(item.alpha.coerceIn(0.1f, 1f))
    }

    var waitingFor by remember {
        mutableStateOf<Int?>(null)
    }

    val directions = listOf("↑", "←", "↓", "→")

    fun keyName(code: Int): String {
        return when (code) {
            AndroidKeyEvent.KEYCODE_DPAD_UP -> "↑"
            AndroidKeyEvent.KEYCODE_DPAD_LEFT -> "←"
            AndroidKeyEvent.KEYCODE_DPAD_DOWN -> "↓"
            AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> "→"
            AndroidKeyEvent.KEYCODE_SPACE -> "SPACE"
            AndroidKeyEvent.KEYCODE_ENTER -> "ENTER"
            AndroidKeyEvent.KEYCODE_DEL -> "BACKSPACE"
            AndroidKeyEvent.KEYCODE_ESCAPE -> "ESC"
            AndroidKeyEvent.KEYCODE_TAB -> "TAB"
            AndroidKeyEvent.KEYCODE_CTRL_LEFT -> "LCTRL"
            AndroidKeyEvent.KEYCODE_CTRL_RIGHT -> "RCTRL"
            AndroidKeyEvent.KEYCODE_SHIFT_LEFT -> "LSHIFT"
            AndroidKeyEvent.KEYCODE_SHIFT_RIGHT -> "RSHIFT"
            AndroidKeyEvent.KEYCODE_ALT_LEFT -> "LALT"
            AndroidKeyEvent.KEYCODE_ALT_RIGHT -> "RALT"

            else -> AndroidKeyEvent.keyCodeToString(code)
                .removePrefix("KEYCODE_")
                .replace("_", " ")
        }
    }

    val keyCaptureView = remember {
        object : View(context) {
            var onKeyCaptured: ((Int) -> Unit)? = null

            init {
                isFocusable = true
                isFocusableInTouchMode = true
            }

            override fun dispatchKeyEvent(
                event: AndroidKeyEvent
            ): Boolean {
                if (
                    event.action == AndroidKeyEvent.ACTION_DOWN &&
                    event.keyCode != AndroidKeyEvent.KEYCODE_UNKNOWN
                ) {
                    onKeyCaptured?.invoke(event.keyCode)
                    return true
                }

                return super.dispatchKeyEvent(event)
            }
        }
    }

    keyCaptureView.onKeyCaptured = { code ->
        val index = waitingFor

        if (index != null) {
            keys = keys.toMutableList().also {
                while (it.size <= index) it.add("")
                it[index] = keyName(code)
            }

            waitingFor = null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EditorSurface,
        title = {
            Text(
                "Настройка элемента",
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column {
                AndroidView(
                    factory = { keyCaptureView },
                    modifier = Modifier.size(1.dp)
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Название") },
                    singleLine = true
                )

                Spacer(Modifier.height(16.dp))

                Text(
                    "Назначение клавиш",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(8.dp))

                val keyCount =
                    if (item.type == MappingType.JOYSTICK) 4 else 1

                repeat(keyCount) { index ->
                    val label = when (item.type) {
                        MappingType.JOYSTICK -> directions[index]
                        MappingType.BUTTON -> "Клавиша"
                        MappingType.SWIPE -> "Запуск свайпа"
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            label,
                            color = Color.White,
                            fontSize = 16.sp
                        )

                        OutlinedButton(
                            onClick = {
                                waitingFor = index
                                keyCaptureView.requestFocus()
                            },
                            border = BorderStroke(
                                1.dp,
                                if (waitingFor == index) {
                                    EditorPurple
                                } else {
                                    Color(0xFF555560)
                                }
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                keys.getOrElse(index) { "" }
                                    .ifEmpty { "Назначить" },
                                color = EditorPurple
                            )

                            Spacer(Modifier.width(6.dp))
                            Text("✎", color = Color.White)
                        }
                    }
                }

                if (waitingFor != null) {
                    Spacer(Modifier.height(12.dp))

                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor =
                                EditorPurple.copy(alpha = 0.15f)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            "Ожидание ввода\nНажмите нужную клавишу на клавиатуре",
                            color = Color.White,
                            modifier = Modifier.padding(14.dp)
                        )
                    }

                    TextButton(
                        onClick = { waitingFor = null }
                    ) {
                        Text(
                            "Отмена назначения",
                            color = Color.Gray
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                Text(
                    "Размер кнопки",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(6.dp))

                OutlinedTextField(
                    value = size,
                    onValueChange = { size = it },
                    label = { Text("Размер (30–300)") },
                    singleLine = true
                )

                Spacer(Modifier.height(16.dp))

                Text(
                    "Прозрачность: ${(alpha * 100).toInt()}%",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )

                Slider(
                    value = alpha,
                    onValueChange = {
                        alpha = it
                    },
                    valueRange = 0.1f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = EditorPurple,
                        activeTrackColor = EditorPurple
                    )
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                waitingFor = null

                onSave(
                    item.copy(
                        name = name.trim().ifEmpty { item.name },
                        keys = keys,
                        size = size.toFloatOrNull()
                            ?.coerceIn(30f, 300f) ?: item.size,
                        alpha = alpha.coerceIn(0.1f, 1f)
                    )
                )
            }) {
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
