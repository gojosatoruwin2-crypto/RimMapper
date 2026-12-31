
package com.rimmapper.app

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.os.IBinder
import android.os.Parcel
import rikka.shizuku.Shizuku

object ShizukuManager {

    const val REQUEST_CODE = 1001

    private var serviceBinder: IBinder? = null
    private var serviceArgs: Shizuku.UserServiceArgs? = null
    private var serviceConnection: ServiceConnection? = null

    var isServiceConnected: Boolean = false
        private set

    fun isRunning(): Boolean {
        return try {
            Shizuku.pingBinder()
        } catch (_: Exception) {
            false
        }
    }

    fun hasPermission(): Boolean {
        return try {
            isRunning() &&
                Shizuku.checkSelfPermission() ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
        } catch (_: Exception) {
            false
        }
    }

    fun requestPermission() {
        if (isRunning() && !hasPermission()) {
            Shizuku.requestPermission(REQUEST_CODE)
        }
    }

    fun connect(context: Context, onStatus: (String) -> Unit) {
        if (!isRunning()) {
            onStatus("Shizuku не запущен")
            return
        }

        if (!hasPermission()) {
            onStatus("Нет разрешения Shizuku")
            requestPermission()
            return
        }

        if (isServiceConnected && serviceBinder?.isBinderAlive == true) {
            onStatus("InputService уже подключён")
            return
        }

        val args = Shizuku.UserServiceArgs(
            ComponentName(context, InputService::class.java)
        )
            .daemon(false)
            .tag("rimmapper-input")
            .processNameSuffix("input")
            .version(1)

        val connection = object : ServiceConnection {

            override fun onServiceConnected(
                name: ComponentName?,
                service: IBinder?
            ) {
                serviceBinder = service
                isServiceConnected = service?.isBinderAlive == true

                onStatus(
                    if (isServiceConnected)
                        "InputService подключён ✓"
                    else
                        "Не удалось получить Binder"
                )
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                serviceBinder = null
                isServiceConnected = false
                onStatus("InputService отключён")
            }
        }

        serviceArgs = args
        serviceConnection = connection

        try {
            Shizuku.bindUserService(args, connection)
            onStatus("Запуск InputService...")
        } catch (e: Exception) {
            serviceBinder = null
            isServiceConnected = false
            onStatus("Ошибка запуска: ${e.message}")
        }
    }

    fun pingInputService(): Boolean {
        val binder = serviceBinder ?: return false
        if (!binder.isBinderAlive) return false

        val data = Parcel.obtain()
        val reply = Parcel.obtain()

        return try {
            binder.transact(
                InputService.TRANSACTION_PING,
                data,
                reply,
                0
            )
            reply.readException()
            reply.readInt() == 1
        } catch (_: Exception) {
            false
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    fun disconnect() {
        val args = serviceArgs
        val connection = serviceConnection

        if (args != null && connection != null) {
            try {
                Shizuku.unbindUserService(args, connection, true)
            } catch (_: Exception) {
            }
        }

        serviceBinder = null
        serviceArgs = null
        serviceConnection = null
        isServiceConnected = false
    }
}
