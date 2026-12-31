
package com.rimmapper.app

import android.os.Binder
import android.os.IBinder
import android.os.Parcel
import java.util.concurrent.TimeUnit

class InputService : Binder() {

    companion object {
        const val TRANSACTION_PING = IBinder.FIRST_CALL_TRANSACTION
        const val TRANSACTION_KEY_EVENT =
            IBinder.FIRST_CALL_TRANSACTION + 1
        const val TRANSACTION_DESTROY = 16777115
    }

    override fun onTransact(
        code: Int,
        data: Parcel,
        reply: Parcel?,
        flags: Int
    ): Boolean {

        when (code) {

            TRANSACTION_PING -> {
                reply?.writeNoException()
                reply?.writeInt(1)
                return true
            }

            TRANSACTION_KEY_EVENT -> {
                val keyCode = data.readInt()

                val success = if (keyCode in 0..288) {
                    sendKeyEvent(keyCode)
                } else {
                    false
                }

                reply?.writeNoException()
                reply?.writeInt(if (success) 1 else 0)
                return true
            }

            TRANSACTION_DESTROY -> {
                Thread {
                    android.os.SystemClock.sleep(100)
                    System.exit(0)
                }.start()

                return true
            }
        }

        return super.onTransact(code, data, reply, flags)
    }

    private fun sendKeyEvent(keyCode: Int): Boolean {
        return try {
            val process = ProcessBuilder(
                "/system/bin/input",
                "keyevent",
                keyCode.toString()
            )
                .redirectErrorStream(true)
                .start()

            if (!process.waitFor(2, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                return false
            }

            process.exitValue() == 0

        } catch (_: Exception) {
            false
        }
    }
}
