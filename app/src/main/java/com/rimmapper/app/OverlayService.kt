
package com.rimmapper.app

import android.app.Service
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.KeyEvent
import android.view.InputDevice
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.EditText
import android.widget.SeekBar

class OverlayService : Service() {

    private lateinit var windowManager: WindowManager

    private var overlay: View? = null
    private var watermark: View? = null
    private var watermarkButton: TextView? = null
    private var editButton: TextView? = null

    private val slotButtons = mutableListOf<TextView>()
    private val itemViews = mutableMapOf<Long, View>()
    private val items = mutableListOf<MappingItem>()

    private lateinit var windowParams: WindowManager.LayoutParams

    private var profileName = "Default"
    private var activeSlot = 1
    private var editMode = false
    private var menuOpen = false
    private var watermarkEnabled = true

    private val handler = Handler(Looper.getMainLooper())

    // Долгое нажатие: 0,35 секунды
    private val longPressTime = 350L

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        createOverlay()
        createWatermark()
        loadCurrentSlot()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {
        profileName = intent?.getStringExtra(EXTRA_PROFILE_NAME)
            ?: profileName

        activeSlot = LayoutStorage.loadActiveSlot(this, profileName)

        if (overlay == null) createOverlay()
        if (watermark == null) createWatermark()

        loadCurrentSlot()
        return START_STICKY
    }

    private fun createOverlay() {
        if (overlay != null) return

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(5, 5, 5, 5)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val logo = TextView(this).apply {
            text = "RM"
            textSize = 18f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = backgroundShape(0xFF292039.toInt(), 12)
            setPadding(15, 12, 15, 12)
            setOnClickListener { toggleMenu() }
        }

        val dragArea = TextView(this).apply {
            text = " ⋮"
            textSize = 20f
            setTextColor(0xFFB9A0FF.toInt())
            gravity = Gravity.CENTER
            setPadding(8, 8, 8, 8)
        }

        dragArea.setOnTouchListener(object : View.OnTouchListener {
            private var startX = 0
            private var startY = 0
            private var touchX = 0f
            private var touchY = 0f

            override fun onTouch(view: View, event: MotionEvent): Boolean {
                if (!editMode) return false

                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = windowParams.x
                        startY = windowParams.y
                        touchX = event.rawX
                        touchY = event.rawY
                        return true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        windowParams.x =
                            startX + (event.rawX - touchX).toInt()
                        windowParams.y =
                            startY + (event.rawY - touchY).toInt()

                        try {
                            windowManager.updateViewLayout(root, windowParams)
                        } catch (_: Exception) {}
                        return true
                    }

                    MotionEvent.ACTION_UP -> return true
                }
                return false
            }
        })

        header.addView(logo)
        header.addView(dragArea)
        root.addView(header)

        val menu = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(10, 8, 10, 8)
            background = backgroundShape(0xEE1B1B23.toInt(), 14)
            visibility = View.GONE
        }

        menu.addView(menuText("RIM MAPPER"))

        editButton = createMenuButton("Режим редактирования: ВЫКЛ") {
            editMode = !editMode
            updateEditMode()
        }
        menu.addView(editButton)

        menu.addView(menuText("РАСКЛАДКИ"))

        val slotsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        slotButtons.clear()

        for (slot in 1..LayoutStorage.SLOT_COUNT) {
            val button = TextView(this).apply {
                text = slot.toString()
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                background = backgroundShape(0xFF292832.toInt(), 9)
                setPadding(13, 10, 13, 10)
                setOnClickListener { switchSlot(slot) }
            }

            val params = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            )
            params.setMargins(3, 0, 3, 0)
            slotsRow.addView(button, params)
            slotButtons.add(button)
        }

        menu.addView(slotsRow)
        menu.addView(menuText("ДОБАВИТЬ ЭЛЕМЕНТ"))

        val addButtons = listOf(
            MappingType.JOYSTICK to "＋ Джойстик",
            MappingType.BUTTON to "＋ Кнопка",
            MappingType.SWIPE to "＋ Свайп",
            MappingType.MOUSE_LEFT to "＋ ЛКМ",
            MappingType.MOUSE_RIGHT to "＋ ПКМ",
            MappingType.SCROLL_UP to "＋ Колесо вверх",
            MappingType.SCROLL_DOWN to "＋ Колесо вниз",
            MappingType.CAMERA_LOCK to "＋ Camera Lock"
        )

        addButtons.forEach { (type, label) ->
            menu.addView(createMenuButton(label) {
                addItem(type)
            })
        }

        watermarkButton = createMenuButton("") {
            watermarkEnabled = !watermarkEnabled
            updateWatermark()
            updateWatermarkButton()
        }

        menu.addView(watermarkButton)
        menu.addView(createMenuButton("Закрыть RimMapper") {
            stopSelf()
        })

        root.addView(menu)

        windowParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 30
            y = 150
        }

        overlay = root

        try {
            windowManager.addView(root, windowParams)
            updateSlotButtons()
            updateWatermarkButton()
        } catch (_: Exception) {
            overlay = null
            stopSelf()
        }
    }

    private fun menuText(value: String): TextView {
        return TextView(this).apply {
            text = value
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFFB99AFF.toInt())
            setPadding(8, 12, 8, 7)
        }
    }

    private fun createMenuButton(
        textValue: String,
        action: () -> Unit
    ): TextView {
        return TextView(this).apply {
            text = textValue
            textSize = 13f
            setTextColor(Color.WHITE)
            setPadding(10, 12, 10, 12)
            background = backgroundShape(0xFF292832.toInt(), 10)
            setOnClickListener { action() }

            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, 3, 0, 3)
            }
        }
    }

    private fun toggleMenu() {
        menuOpen = !menuOpen
        val root = overlay as? LinearLayout ?: return
        val menu = root.getChildAt(1) ?: return
        menu.visibility = if (menuOpen) View.VISIBLE else View.GONE
    }

    private fun switchSlot(slot: Int) {
        if (slot !in 1..LayoutStorage.SLOT_COUNT) return
        if (slot == activeSlot) return

        saveCurrentSlot()
        activeSlot = slot
        LayoutStorage.saveActiveSlot(this, profileName, activeSlot)
        loadCurrentSlot()
        updateSlotButtons()
    }

    private fun updateSlotButtons() {
        slotButtons.forEachIndexed { index, button ->
            button.background = backgroundShape(
                if (index + 1 == activeSlot) 0xFF7045B5.toInt()
                else 0xFF292832.toInt(),
                9
            )
        }
    }

    private fun addItem(type: MappingType) {
        if (!editMode) {
            editMode = true
            updateEditMode()
        }

        val defaults = when (type) {
            MappingType.JOYSTICK ->
                Triple("Джойстик", listOf("W", "A", "S", "D"), 0.25f to 0.65f)

            MappingType.BUTTON ->
                Triple("Кнопка", listOf("SPACE"), 0.75f to 0.65f)

            MappingType.SWIPE ->
                Triple("Свайп", listOf("F"), 0.5f to 0.5f)

            MappingType.MOUSE_LEFT ->
                Triple("ЛКМ", listOf("MOUSE_LEFT"), 0.7f to 0.7f)

            MappingType.MOUSE_RIGHT ->
                Triple("ПКМ", listOf("MOUSE_RIGHT"), 0.8f to 0.7f)

            MappingType.SCROLL_UP ->
                Triple("Колесо вверх", listOf("SCROLL_UP"), 0.5f to 0.4f)

            MappingType.SCROLL_DOWN ->
                Triple("Колесо вниз", listOf("SCROLL_DOWN"), 0.5f to 0.6f)

            MappingType.CAMERA_LOCK ->
                Triple("Camera Lock", listOf("MOUSE_LOOK"), 0.5f to 0.3f)
        }

        val item = MappingItem(
            id = System.nanoTime(),
            type = type,
            name = defaults.first,
            keys = defaults.second,
            x = defaults.third.first,
            y = defaults.third.second
        )

        items.add(item)
        createItemOverlay(item)
        saveCurrentSlot()
    }

    private fun loadCurrentSlot() {
        removeItemOverlays()
        items.clear()

        items.addAll(
            LayoutStorage.load(this, profileName, activeSlot)
        )

        items.forEach { createItemOverlay(it) }
        updateSlotButtons()
    }

    private fun saveCurrentSlot() {
        LayoutStorage.save(this, profileName, activeSlot, items)
    }

    private fun itemDisplayText(item: MappingItem): String {
        val key = item.keys.firstOrNull() ?: item.name

        return when (item.type) {
            MappingType.JOYSTICK ->
                "✥\n${item.keys.joinToString(" ")}"
            MappingType.BUTTON -> key
            MappingType.SWIPE -> "↔\n$key"
            MappingType.MOUSE_LEFT -> "ЛКМ"
            MappingType.MOUSE_RIGHT -> "ПКМ"
            MappingType.SCROLL_UP -> "Колесо ↑"
            MappingType.SCROLL_DOWN -> "Колесо ↓"
            MappingType.CAMERA_LOCK -> "CAM\nLOCK"
        }
    }

    private fun createItemOverlay(item: MappingItem) {
        val view = TextView(this).apply {
            text = itemDisplayText(item)
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = backgroundShape(0xDD292039.toInt(), 14)
            setPadding(12, 12, 12, 12)
            alpha = item.alpha.coerceIn(0.1f, 1f)
        }

        val params = WindowManager.LayoutParams(
            item.size.toInt().coerceAtLeast(55),
            item.size.toInt().coerceAtLeast(55),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (item.x * resources.displayMetrics.widthPixels).toInt()
            y = (item.y * resources.displayMetrics.heightPixels).toInt()
        }

        var longPressed = false
        var moved = false
        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f

        val longPress = Runnable {
            if (!moved) {
                longPressed = true
                showItemSettings(item.id)
            }
        }

        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    longPressed = false
                    moved = false
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY

                    handler.postDelayed(longPress, longPressTime)
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - touchX
                    val dy = event.rawY - touchY

                    if (kotlin.math.abs(dx) > 12 ||
                        kotlin.math.abs(dy) > 12
                    ) {
                        handler.removeCallbacks(longPress)
                        moved = true
                    }

                    if (editMode && moved) {
                        params.x = startX + dx.toInt()
                        params.y = startY + dy.toInt()

                        try {
                            windowManager.updateViewLayout(view, params)
                        } catch (_: Exception) {}
                    }
                    true
                }

                MotionEvent.ACTION_UP,
                MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(longPress)

                    if (editMode && moved && !longPressed) {
                        val newX = (
                            params.x.toFloat() /
                                resources.displayMetrics.widthPixels
                            ).coerceIn(0f, 1f)

                        val newY = (
                            params.y.toFloat() /
                                resources.displayMetrics.heightPixels
                            ).coerceIn(0f, 1f)

                        val index = items.indexOfFirst { it.id == item.id }

                        if (index != -1) {
                            items[index] = items[index].copy(
                                x = newX,
                                y = newY
                            )
                            saveCurrentSlot()
                        }
                    }
                    true
                }

                else -> true
            }
        }

        try {
            windowManager.addView(view, params)
            itemViews[item.id] = view
        } catch (_: Exception) {}
    }

    private fun showItemSettings(id: Long) {
        val index = items.indexOfFirst { it.id == id }
        if (index == -1) return

        val item = items[index]

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 12, 22, 12)
            background = backgroundShape(0xFF191923.toInt(), 16)
        }

        fun styleInput(value: String, hint: String): EditText {
            return EditText(this).apply {
                setText(value)
                this.hint = hint
                setSingleLine(true)
                textSize = 14f
                setTextColor(Color.WHITE)
                setHintTextColor(0xFF9999AA.toInt())
                background = backgroundShape(0xFF292832.toInt(), 9)
                setPadding(12, 8, 12, 8)
            }
        }

        val nameInput = styleInput(item.name, "Название")
        val sizeInput = styleInput(
            item.size.toInt().toString(),
            "Размер 30–300"
        )

        val nameLabel = dialogLabel("НАЗВАНИЕ")
        container.addView(nameLabel)
        container.addView(nameInput)

        val keyLabel = dialogLabel("НАЗНАЧЕНИЕ КЛАВИШИ")

        container.addView(keyLabel)

        var waitingForInput = false
        var capturedKeys = item.keys.toMutableList()

        val captureView = TextView(this).apply {
            text = capturedKeys.joinToString(" + ").ifEmpty {
                "Нажми, чтобы назначить"
            }
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = backgroundShape(0xFF302442.toInt(), 12)
            setPadding(14, 18, 14, 18)
            isFocusable = true
            isFocusableInTouchMode = true
        }

        val captureHint = TextView(this).apply {
            text = "Нажми на квадрат, затем клавишу или кнопку мыши"
            textSize = 11f
            setTextColor(0xFFB9A0FF.toInt())
            setPadding(2, 7, 2, 8)
        }

        fun updateCaptureText() {
            captureView.text = if (waitingForInput) {
                "ОЖИДАНИЕ ВВОДА..."
            } else {
                capturedKeys.joinToString(" + ").ifEmpty {
                    "Нажми, чтобы назначить"
                }
            }
        }

        captureView.setOnClickListener {
            waitingForInput = true
            updateCaptureText()
            captureView.requestFocus()
        }

        fun assignMouseButton(event: MotionEvent): Boolean {
            if (!waitingForInput) return false

            val isMouse =
                event.getToolType(0) == MotionEvent.TOOL_TYPE_MOUSE ||
                (event.source and InputDevice.SOURCE_MOUSE) ==
                InputDevice.SOURCE_MOUSE

            if (!isMouse) return false

            val key = when {
                event.actionButton == MotionEvent.BUTTON_SECONDARY ->
                    "MOUSE_RIGHT"

                event.actionButton == MotionEvent.BUTTON_TERTIARY ->
                    "MOUSE_MIDDLE"

                event.buttonState and MotionEvent.BUTTON_SECONDARY != 0 ->
                    "MOUSE_RIGHT"

                event.buttonState and MotionEvent.BUTTON_TERTIARY != 0 ->
                    "MOUSE_MIDDLE"

                else -> "MOUSE_LEFT"
            }

            capturedKeys = mutableListOf(key)
            waitingForInput = false
            updateCaptureText()
            return true
        }

        captureView.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_DOWN) {
                assignMouseButton(event)
            } else {
                false
            }
        }

        captureView.setOnGenericMotionListener { _, event ->
            if (event.action == MotionEvent.ACTION_BUTTON_PRESS) {
                assignMouseButton(event)
            } else {
                false
            }
        }

        val clearButton = TextView(this).apply {
            text = "Сбросить назначение"
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(0xFFFF9B9B.toInt())
            setPadding(8, 8, 8, 8)
            setOnClickListener {
                capturedKeys.clear()
                waitingForInput = false
                updateCaptureText()
            }
        }

        container.addView(captureView)
        container.addView(captureHint)
        container.addView(clearButton)

        val sizeLabel = dialogLabel("РАЗМЕР")
        container.addView(sizeLabel)
        container.addView(sizeInput)

        val alphaLabel = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 13f
            text = "Прозрачность: ${(item.alpha * 100).toInt()}%"
            setPadding(0, 14, 0, 4)
        }

        val alphaSlider = SeekBar(this).apply {
            max = 90
            progress = ((item.alpha - 0.1f) * 100)
                .toInt().coerceIn(0, 90)

            setOnSeekBarChangeListener(object :
                SeekBar.OnSeekBarChangeListener {

                override fun onProgressChanged(
                    seekBar: SeekBar?,
                    progress: Int,
                    fromUser: Boolean
                ) {
                    alphaLabel.text =
                        "Прозрачность: ${progress + 10}%"
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }

        container.addView(alphaLabel)
        container.addView(alphaSlider)

        val titleView = TextView(this).apply {
            text = "НАСТРОЙКА КНОПКИ"
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFFB99AFF.toInt())
            setPadding(24, 20, 24, 12)
        }

        val dialog = AlertDialog.Builder(
            this,
            android.R.style.Theme_Material_Dialog_Alert
        )
            .setCustomTitle(titleView)
            .setView(container)
            .setPositiveButton("СОХРАНИТЬ", null)
            .setNegativeButton("ОТМЕНА", null)
            .setNeutralButton("УДАЛИТЬ", null)
            .create()

        dialog.setOnKeyListener { _, keyCode, event ->
            if (!waitingForInput) return@setOnKeyListener false

            if (event.action == KeyEvent.ACTION_DOWN &&
                keyCode != KeyEvent.KEYCODE_UNKNOWN
            ) {
                val keyName = KeyEvent.keyCodeToString(keyCode)
                    .removePrefix("KEYCODE_")

                capturedKeys = mutableListOf(keyName)
                waitingForInput = false
                updateCaptureText()
                true
            } else {
                true
            }
        }

        dialog.window?.setType(
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        )

        dialog.setOnShowListener {
            dialog.window?.setBackgroundDrawable(
                backgroundShape(0xFF191923.toInt(), 18)
            )

            dialog.window?.clearFlags(
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            )

            dialog.window?.setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
            )

            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                ?.setTextColor(0xFFB99AFF.toInt())

            dialog.getButton(AlertDialog.BUTTON_NEGATIVE)
                ?.setTextColor(Color.LTGRAY)

            dialog.getButton(AlertDialog.BUTTON_NEUTRAL)
                ?.setTextColor(0xFFFF8585.toInt())

            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                ?.setOnClickListener {
                    val updated = item.copy(
                        name = nameInput.text.toString()
                            .trim().ifEmpty { item.name },
                        keys = capturedKeys.ifEmpty { item.keys },
                        size = sizeInput.text.toString()
                            .toFloatOrNull()?.coerceIn(30f, 300f)
                            ?: item.size,
                        alpha = (alphaSlider.progress + 10) / 100f
                    )

                    items[index] = updated
                    saveCurrentSlot()
                    loadCurrentSlot()
                    dialog.dismiss()
                }

            dialog.getButton(AlertDialog.BUTTON_NEUTRAL)
                ?.setOnClickListener {
                    items.removeAll { it.id == id }
                    saveCurrentSlot()
                    loadCurrentSlot()
                    dialog.dismiss()
                }

            captureView.requestFocus()
        }

        dialog.show()
    }

    private fun dialogLabel(value: String): TextView {
        return TextView(this).apply {
            text = value
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFFB99AFF.toInt())
            setPadding(2, 14, 2, 7)
        }
    }

    private fun updateEditMode() {
        editButton?.text = if (editMode) {
            "Режим редактирования: ВКЛ"
        } else {
            "Режим редактирования: ВЫКЛ"
        }

        items.forEach { item ->
            itemViews[item.id]?.alpha =
                item.alpha.coerceIn(0.1f, 1f)
        }

        saveCurrentSlot()
    }

    private fun removeItemOverlays() {
        itemViews.values.forEach {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {}
        }
        itemViews.clear()
    }

    private fun updateWatermarkButton() {
        watermarkButton?.text = if (watermarkEnabled) {
            "Водяной знак: ВКЛ"
        } else {
            "Водяной знак: ВЫКЛ"
        }
    }

    private fun createWatermark() {
        if (watermark != null) return

        val logo = TextView(this).apply {
            text = "RM"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0x99FFFFFF.toInt())
            gravity = Gravity.CENTER
            setPadding(12, 8, 12, 8)
            background = backgroundShape(0x55292039, 12)
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 20
            y = 30
        }

        watermark = logo

        try {
            windowManager.addView(logo, params)
            updateWatermark()
        } catch (_: Exception) {
            watermark = null
        }
    }

    private fun updateWatermark() {
        watermark?.visibility = if (watermarkEnabled) {
            View.VISIBLE
        } else {
            View.GONE
        }
    }

    private fun backgroundShape(
        color: Int,
        radius: Int
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius.toFloat()
            setStroke(1, 0xFF8B5CF6.toInt())
        }
    }

    override fun onDestroy() {
        saveCurrentSlot()
        removeItemOverlays()
        handler.removeCallbacksAndMessages(null)

        overlay?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {}
        }

        watermark?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {}
        }

        overlay = null
        watermark = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_SHOW = "com.rimmapper.app.SHOW_OVERLAY"
        const val EXTRA_PROFILE_NAME = "com.rimmapper.app.PROFILE_NAME"
    }
}
