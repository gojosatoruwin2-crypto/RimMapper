
package com.rimmapper.app

import android.os.Binder
import android.os.IBinder
import android.os.Parcel

class InputService : Binder() {

    companion object {
        const val TRANSACTION_PING = IBinder.FIRST_CALL_TRANSACTION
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
}
