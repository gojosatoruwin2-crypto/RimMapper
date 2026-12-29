package com.rimmapper.app

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku

object ShizukuManager {

    const val REQUEST_CODE = 1001

    fun isRunning(): Boolean {
        return Shizuku.pingBinder()
    }

    fun hasPermission(): Boolean {
        return isRunning() &&
            Shizuku.checkSelfPermission() ==
            PackageManager.PERMISSION_GRANTED
    }

    fun requestPermission() {
        if (isRunning() && !hasPermission()) {
            Shizuku.requestPermission(REQUEST_CODE)
        }
    }
}
