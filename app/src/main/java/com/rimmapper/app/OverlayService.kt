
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
    private var menuOpen = false
    private var watermarkEnabled = true
    private var watermarkButton: TextView? = null

    private lateinit var windowParams: WindowManager.LayoutParams

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        createOverlay()
        createWatermark()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {
        if (overlay == null) createOverlay()
        if (watermark == null) createWatermark()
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

            setOnClickListener {
                toggleMenu()
            }
        }

        val dragArea = TextView(this).apply {
            text = "  ⋮"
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

        val menuTitle = TextView(this).apply {
            text = "RIM MAPPER"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFFB99AFF.toInt())
            setPadding(8, 5, 8, 10)
        }

        watermarkButton = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.WHITE)
            setPadding(10, 12, 10, 12)
            background = backgroundShape(0xFF292832.toInt(), 10)

            setOnClickListener {
                watermarkEnabled = !watermarkEnabled
                updateWatermark()
                updateWatermarkButton()
            }
        }

        val close = TextView(this).apply {
            text = "Закрыть RimMapper"
            textSize = 13f
            setTextColor(0xFFFF7777.toInt())
            setPadding(10, 12, 10, 12)
            background = backgroundShape(0xFF292832.toInt(), 10)

            setOnClickListener {
                stopSelf()
            }
        }

        menu.addView(menuTitle)
        menu.addView(watermarkButton)
        menu.addView(close)

        root.addView(menu)

        val keysRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(5, 8, 5, 5)
            background = backgroundShape(0xEE1B1B23.toInt(), 14)
        }

        val keys = listOf("W", "A", "S", "D", "SPACE", "LMB", "RMB")

        keys.forEach { key ->
            val button = TextView(this).apply {
                text = key
                textSize = if (key.length > 1) 10f else 14f
                setTextColor(Color.WHITE)
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                background = backgroundShape(0xFF292832.toInt(), 10)
                setPadding(10, 12, 10, 12)
            }

            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )

            params.setMargins(3, 0, 3, 0)
            keysRow.addView(button, params)
        }

        root.addView(keysRow)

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
            updateWatermarkButton()
        } catch (_: Exception) {
            overlay = null
            stopSelf()
        }
    }

    private fun toggleMenu() {
        menuOpen = !menuOpen

        val root = overlay as? LinearLayout ?: return
        val menu = root.getChildAt(1) ?: return

        menu.visibility = if (menuOpen) View.VISIBLE else View.GONE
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
    }
}
