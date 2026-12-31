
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONArray
import org.json.JSONObject

private val EditorSurface = Color(0xFF1B1B23)
private val EditorPurple = Color(0xFF8B5CF6)

enum class MappingType {
    JOYSTICK,
    BUTTON,
    SWIPE,
    MOUSE_LEFT,
    MOUSE_RIGHT,
    SCROLL_UP,
    SCROLL_DOWN,
    CAMERA_LOCK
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

    private fun slotKey(profile: String, slot: Int) =
        "${profile}_slot_${slot.coerceIn(1, SLOT_COUNT)}"

    fun save(context: Context, profile: String, items: List<MappingItem>) {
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

    fun load(context: Context, profile: String): List<MappingItem> =
        load(context, profile, 1)

    fun load(
        context: Context,
        profile: String,
        slot: Int
    ): List<MappingItem> {
        return try {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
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
                    type = MappingType.valueOf(obj.getString("type")),
                    name = obj.getString("name"),
                    keys = List(keys.length()) { keys.getString(it) },
                    x = obj.optDouble("x", 0.5).toFloat(),
                    y = obj.optDouble("y", 0.5).toFloat(),
                    size = obj.optDouble("size", 100.0).toFloat(),
                    endX = obj.optDouble("endX", 0.8).toFloat(),
                    endY = obj.optDouble("endY", 0.5).toFloat(),
                    alpha = obj.optDouble("alpha", 0.85)
                        .toFloat().coerceIn(0.1f, 1f)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun loadActiveSlot(context: Context, profile: String): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt("active_$profile", 1)
            .coerceIn(1, SLOT_COUNT)

    fun saveActiveSlot(context: Context, profile: String, slot: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt("active_$profile", slot.coerceIn(1, SLOT_COUNT))
            .apply()
    }
}

private fun defaultItem(type: MappingType): MappingItem {
    val (name, keys) = when (type) {
        MappingType.JOYSTICK -> "Джойстик" to listOf("W", "A", "S", "D")
        MappingType.BUTTON -> "Кнопка" to listOf("SPACE")
        MappingType.SWIPE -> "Свайп" to listOf("F")
        MappingType.MOUSE_LEFT -> "ЛКМ" to listOf("MOUSE_LEFT")
        MappingType.MOUSE_RIGHT -> "ПКМ" to listOf("MOUSE_RIGHT")
        MappingType.SCROLL_UP -> "Колесо вверх" to listOf("SCROLL_UP")
        MappingType.SCROLL_DOWN -> "Колесо вниз" to listOf("SCROLL_DOWN")
        MappingType.CAMERA_LOCK -> "Camera Lock" to listOf("MOUSE_LOOK")
    }

    return MappingItem(
        id = System.currentTimeMillis(),
        type = type,
        name = name,
        keys = keys
    )
}

@Composable
fun LayoutEditorScreen(profileName: String, context: Context) {
    var selectedSlot by remember(profileName) {
        mutableIntStateOf(LayoutStorage.loadActiveSlot(context, profileName))
    }

    var items by remember(profileName, selectedSlot) {
        mutableStateOf(LayoutStorage.load(context, profileName, selectedSlot))
    }

    var editingItem by remember { mutableStateOf<MappingItem?>(null) }
    var showDialog by remember { mutableStateOf(false) }

    fun saveItems(updated: List<MappingItem>) {
        items = updated
        LayoutStorage.save(context, profileName, selectedSlot, updated)
    }

    Column(Modifier.fillMaxWidth()) {
        Text(
            "Редактор управления",
            color = Color.White,
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold
        )

        Text("Профиль: $profileName", color = EditorPurple, fontSize = 13.sp)
        Spacer(Modifier.height(16.dp))

        Text("Слоты раскладки", color = Color.White, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(9.dp))

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            for (slot in 1..LayoutStorage.SLOT_COUNT) {
                val selected = selectedSlot == slot
                Button(
                    onClick = {
                        LayoutStorage.saveActiveSlot(context, profileName, slot)
                        selectedSlot = slot
                    },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(0.dp, 10.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selected) EditorPurple else EditorSurface
                    )
                ) {
                    Text("$slot", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        Text("Добавить элемент", color = Color.White, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))

        val addTypes = listOf(
            MappingType.JOYSTICK to "＋ Джойстик",
            MappingType.BUTTON to "＋ Кнопка",
            MappingType.SWIPE to "＋ Свайп",
            MappingType.MOUSE_LEFT to "＋ ЛКМ",
            MappingType.MOUSE_RIGHT to "＋ ПКМ",
            MappingType.SCROLL_UP to "＋ Колесо вверх",
            MappingType.SCROLL_DOWN to "＋ Колесо вниз",
            MappingType.CAMERA_LOCK to "＋ Camera Lock"
        )

        addTypes.forEach { (type, title) ->
            EditorAddButton(title) {
                editingItem = defaultItem(type)
                showDialog = true
            }
        }

        Spacer(Modifier.height(16.dp))
        Text(
            "Элементы раскладки (${items.size})",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp
        )
        Spacer(Modifier.height(10.dp))

        if (items.isEmpty()) {
            Text("Раскладка пока пустая", color = Color(0xFF92929F))
        }

        items.forEach { item ->
            Card(
                modifier = Modifier.fillMaxWidth().padding(bottom = 9.dp),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = EditorSurface)
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text(item.name, color = Color.White, fontWeight = FontWeight.Bold)
                    Text(
                        item.type.name,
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

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            editingItem = item
                            showDialog = true
                        }) {
                            Text("Изменить", color = EditorPurple)
                        }

                        TextButton(onClick = {
                            saveItems(items.filterNot { it.id == item.id })
                        }) {
                            Text("Удалить", color = Color(0xFFFF6B6B))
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
                val result = if (items.any { it.id == updated.id }) {
                    items.map { if (it.id == updated.id) updated else it }
                } else {
                    items + updated
                }
                saveItems(result)
                showDialog = false
                editingItem = null
            }
        )
    }
}

@Composable
private fun EditorAddButton(title: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).height(48.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = EditorSurface)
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

    var name by remember(item.id) { mutableStateOf(item.name) }
    var keys by remember(item.id) {
        mutableStateOf(
            if (item.type == MappingType.JOYSTICK) {
                (0 until 4).map { item.keys.getOrElse(it) { "" } }
            } else {
                listOf(item.keys.firstOrNull() ?: "")
            }
        )
    }
    var size by remember(item.id) { mutableStateOf(item.size.toString()) }
    var alpha by remember(item.id) {
        mutableFloatStateOf(item.alpha.coerceIn(0.1f, 1f))
    }
    var waitingFor by remember { mutableStateOf<Int?>(null) }

    val directions = listOf("↑", "←", "↓", "→")

    fun keyName(code: Int): String = when (code) {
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
            .removePrefix("KEYCODE_").replace("_", " ")
    }

    val keyCaptureView = remember {
        object : View(context) {
            var onKeyCaptured: ((Int) -> Unit)? = null

            init {
                isFocusable = true
                isFocusableInTouchMode = true
            }

            override fun dispatchKeyEvent(event: AndroidKeyEvent): Boolean {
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
        waitingFor?.let { index ->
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
            Text("Настройка элемента", color = Color.White, fontWeight = FontWeight.Bold)
        },
        text = {
            Column {
                AndroidView(factory = { keyCaptureView }, modifier = Modifier.size(1.dp))

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Название") },
                    singleLine = true
                )

                Spacer(Modifier.height(14.dp))
                Text("Назначение клавиш", color = Color.White, fontWeight = FontWeight.Bold)

                val keyCount = if (item.type == MappingType.JOYSTICK) 4 else 1

                repeat(keyCount) { index ->
                    val label = if (item.type == MappingType.JOYSTICK) {
                        directions[index]
                    } else {
                        "Клавиша"
                    }

                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(label, color = Color.White)
                        OutlinedButton(
                            onClick = {
                                waitingFor = index
                                keyCaptureView.requestFocus()
                            },
                            border = BorderStroke(
                                1.dp,
                                if (waitingFor == index) EditorPurple else Color.Gray
                            )
                        ) {
                            Text(
                                keys.getOrElse(index) { "" }.ifEmpty { "Назначить" },
                                color = EditorPurple
                            )
                        }
                    }
                }

                if (waitingFor != null) {
                    Text(
                        "Нажмите нужную клавишу на физической клавиатуре",
                        color = Color.White
                    )
                    TextButton(onClick = { waitingFor = null }) {
                        Text("Отмена назначения", color = Color.Gray)
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text("Размер кнопки", color = Color.White, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = size,
                    onValueChange = { size = it },
                    label = { Text("Размер (30–300)") },
                    singleLine = true
                )

                Spacer(Modifier.height(12.dp))
                Text(
                    "Прозрачность: ${(alpha * 100).toInt()}%",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Slider(
                    value = alpha,
                    onValueChange = { alpha = it },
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
                onSave(
                    item.copy(
                        name = name.trim().ifEmpty { item.name },
                        keys = keys,
                        size = size.toFloatOrNull()?.coerceIn(30f, 300f) ?: item.size,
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
