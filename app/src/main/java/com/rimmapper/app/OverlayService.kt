package com.rimmapper.app

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

class OverlayService : Service() {

    private lateinit var windowManager: WindowManager

    private var overlay: View? = null
    private var watermark: View? = null
    private var watermarkButton: TextView? = null
    private var editButton: TextView? = null
    private val slotButtons = mutableListOf<TextView>()

    private lateinit var windowParams: WindowManager.LayoutParams

    private var profileName = "Default"
    private var activeSlot = 1
    private var editMode = false
    private var menuOpen = false
    private var watermarkEnabled = true

    private val itemViews = mutableMapOf<Long, View>()
    private val items = mutableListOf<MappingItem>()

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
                        } catch (_: Exception) {
                        }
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

        val title = TextView(this).apply {
            text = "RIM MAPPER"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFFB99AFF.toInt())
            setPadding(8, 5, 8, 10)
        }

        editButton = createMenuButton("Режим редактирования: ВЫКЛ") {
            editMode = !editMode
            updateEditMode()
        }

        val slotsTitle = TextView(this).apply {
            text = "РАСКЛАДКИ"
            textSize = 12f
            setTextColor(0xFFB99AFF.toInt())
            setPadding(8, 12, 8, 5)
        }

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

        val addTitle = TextView(this).apply {
            text = "ДОБАВИТЬ ЭЛЕМЕНТ"
            textSize = 12f
            setTextColor(0xFFB99AFF.toInt())
            setPadding(8, 12, 8, 5)
        }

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

        menu.addView(title)
        menu.addView(editButton)
        menu.addView(slotsTitle)
        menu.addView(slotsRow)
        menu.addView(addTitle)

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

        val close = createMenuButton("Закрыть RimMapper") {
            stopSelf()
        }

        menu.addView(watermarkButton)
        menu.addView(close)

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
            val selected = index + 1 == activeSlot
            button.background = backgroundShape(
                if (selected) 0xFF7045B5.toInt()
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

        val item = when (type) {
            MappingType.JOYSTICK -> MappingItem(
                id = System.currentTimeMillis(),
                type = type,
                name = "Джойстик",
                keys = listOf("W", "A", "S", "D"),
                x = 0.25f,
                y = 0.65f
            )

            MappingType.BUTTON -> MappingItem(
                id = System.currentTimeMillis(),
                type = type,
                name = "Кнопка",
                keys = listOf("SPACE"),
                x = 0.75f,
                y = 0.65f
            )

            MappingType.SWIPE -> MappingItem(
                id = System.currentTimeMillis(),
                type = type,
                name = "Свайп",
                keys = listOf("F"),
                x = 0.5f,
                y = 0.5f
            )

            MappingType.MOUSE_LEFT -> MappingItem(
                id = System.currentTimeMillis(),
                type = type,
                name = "ЛКМ",
                keys = listOf("MOUSE_LEFT"),
                x = 0.7f,
                y = 0.7f
            )

            MappingType.MOUSE_RIGHT -> MappingItem(
                id = System.currentTimeMillis(),
                type = type,
                name = "ПКМ",
                keys = listOf("MOUSE_RIGHT"),
                x = 0.8f,
                y = 0.7f
            )

            MappingType.SCROLL_UP -> MappingItem(
                id = System.currentTimeMillis(),
                type = type,
                name = "Колесо вверх",
                keys = listOf("SCROLL_UP"),
                x = 0.5f,
                y = 0.4f
            )

            MappingType.SCROLL_DOWN -> MappingItem(
                id = System.currentTimeMillis(),
                type = type,
                name = "Колесо вниз",
                keys = listOf("SCROLL_DOWN"),
                x = 0.5f,
                y = 0.6f
            )

            MappingType.CAMERA_LOCK -> MappingItem(
                id = System.currentTimeMillis(),
                type = type,
                name = "Camera Lock",
                keys = listOf("MOUSE_LOOK"),
                x = 0.5f,
                y = 0.3f
            )
        }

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

            MappingType.SWIPE ->
                "↔\n$key"

            MappingType.MOUSE_LEFT ->
                "ЛКМ"

            MappingType.MOUSE_RIGHT ->
                "ПКМ"

            MappingType.SCROLL_UP ->
                "Колесо ↑"

            MappingType.SCROLL_DOWN ->
                "Колесо ↓"

            MappingType.CAMERA_LOCK ->
                "CAM\nLOCK"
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
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                if (editMode) 0
                else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (
                item.x * resources.displayMetrics.widthPixels
            ).toInt()

            y = (
                item.y * resources.displayMetrics.heightPixels
            ).toInt()
        }

        view.setOnTouchListener(object : View.OnTouchListener {
            private var startX = 0
            private var startY = 0
            private var touchX = 0f
            private var touchY = 0f

            override fun onTouch(v: View, event: MotionEvent): Boolean {
                if (!editMode) return false

                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = params.x
                        startY = params.y
                        touchX = event.rawX
                        touchY = event.rawY
                        return true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        params.x =
                            startX + (event.rawX - touchX).toInt()
                        params.y =
                            startY + (event.rawY - touchY).toInt()

                        try {
                            windowManager.updateViewLayout(view, params)
                        } catch (_: Exception) {
                        }
                        return true
                    }

                    MotionEvent.ACTION_UP -> {
                        val newX = (
                            params.x.toFloat() /
                                resources.displayMetrics.widthPixels
                            ).coerceIn(0f, 1f)

                        val newY = (
                            params.y.toFloat() /
                                resources.displayMetrics.heightPixels
                            ).coerceIn(0f, 1f)

                        val index = items.indexOfFirst {
                            it.id == item.id
                        }

                        if (index != -1) {
                            items[index] = items[index].copy(
                                x = newX,
                                y = newY
                            )
                        }

                        saveCurrentSlot()
                        return true
                    }
                }

                return false
            }
        })

        try {
            windowManager.addView(view, params)
            itemViews[item.id] = view
        } catch (_: Exception) {
        }
    }

    private fun updateEditMode() {
        editButton?.text = if (editMode) {
            "Режим редактирования: ВКЛ"
        } else {
            "Режим редактирования: ВЫКЛ"
        }

        items.forEach { item ->
            val view = itemViews[item.id] ?: return@forEach
            val params = view.layoutParams as?
                WindowManager.LayoutParams ?: return@forEach

            params.flags =
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    if (editMode) 0
                    else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE

            try {
                windowManager.updateViewLayout(view, params)
            } catch (_: Exception) {
            }
        }

        saveCurrentSlot()
    }

    private fun removeItemOverlays() {
        itemViews.values.forEach { view ->
            try {
                windowManager.removeView(view)
            } catch (_: Exception) {
            }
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

        overlay?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }

        watermark?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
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
