
package com.rimmapper.app

import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.IBinder

class InputService : Service() {

    private val binder = InputBinder()

    inner class InputBinder : Binder() {

        fun ping(): Boolean {
            return true
        }
    }

    override fun onBind(intent: Intent?): IBinder {
        return binder
    }
}
