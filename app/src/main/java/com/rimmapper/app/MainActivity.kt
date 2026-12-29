package com.rimmapper.app

import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import rikka.shizuku.Shizuku

private val Background = Color(0xFF111114)
private val Card = Color(0xFF1C1B21)
private val Purple = Color(0xFF9865F5)
private val White = Color(0xFFF5F3F8)
private val Muted = Color(0xFF92909B)
private val Green = Color(0xFF54D68B)
private val Orange = Color(0xFFE5A34C)

class MainActivity : ComponentActivity() {

    private var shizukuRunning by mutableStateOf(false)
    private var shizukuGranted by mutableStateOf(false)

    private fun updateShizukuState() {
        val running = Shizuku.pingBinder()
        shizukuRunning = running

        shizukuGranted = running &&
            Shizuku.checkSelfPermission() ==
            PackageManager.PERMISSION_GRANTED
    }

    private val binderReceivedListener =
        Shizuku.OnBinderReceivedListener {
            updateShizukuState()
        }

    private val binderDeadListener =
        Shizuku.OnBinderDeadListener {
            shizukuRunning = false
            shizukuGranted = false
        }

    private val permissionListener =
        Shizuku.OnRequestPermissionResultListener {
                requestCode, grantResult ->

            if (requestCode == 1001) {
                shizukuGranted =
                    grantResult == PackageManager.PERMISSION_GRANTED
                updateShizukuState()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Shizuku.addRequestPermissionResultListener(permissionListener)
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)

        updateShizukuState()

        setContent {
            RimMapperApp(
                shizukuRunning = shizukuRunning,
                shizukuGranted = shizukuGranted,
                onShizukuAction = {
                    if (!shizukuRunning) {
                        Toast.makeText(
                            this,
                            "Сначала запусти службу Shizuku",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else if (!shizukuGranted) {
                        Shizuku.requestPermission(1001)
                    }
                }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        updateShizukuState()
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permissionListener)
        Shizuku.removeBinderReceivedListener(binderReceivedListener)
        Shizuku.removeBinderDeadListener(binderDeadListener)
        super.onDestroy()
    }
}

@Composable
fun RimMapperApp(
    shizukuRunning: Boolean,
    shizukuGranted: Boolean,
    onShizukuAction: () -> Unit
) {
    var page by remember { mutableStateOf("Главная") }

    MaterialTheme {
        Scaffold(
            containerColor = Background,
            bottomBar = {
                NavigationBar(containerColor = Card) {
                    listOf(
                        "Главная", "Игры",
                        "Раскладки", "Настройки"
                    ).forEach { item ->
                        NavigationBarItem(
                            selected = page == item,
                            onClick = { page = item },
                            icon = {},
                            label = {
                                Text(item, fontSize = 11.sp)
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedTextColor = Purple,
                                indicatorColor = Color(0xFF30233F),
                                unselectedTextColor = Muted
                            )
                        )
                    }
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp)
                    .padding(top = 22.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "RM",
                        color = White,
                        fontSize = 29.sp,
                        fontWeight = FontWeight.Black
                    )

                    Spacer(Modifier.width(12.dp))

                    Column {
                        Text(
                            "RimMapper",
                            color = White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "GAME CONTROL",
                            color = Muted,
                            fontSize = 9.sp,
                            letterSpacing = 2.sp
                        )
                    }
                }

                if (page == "Главная") {
                    Text(
                        "Твой игровой центр",
                        color = White,
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        "Всё управление в одном месте.",
                        color = Muted,
                        fontSize = 14.sp
                    )

                    Surface(
                        color = Card,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            Modifier.padding(18.dp),
                            verticalArrangement =
                                Arrangement.spacedBy(13.dp)
                        ) {
                            Text(
                                "СЛУЖБА SHIZUKU",
                                color = Muted,
                                fontSize = 11.sp,
                                letterSpacing = 1.sp
                            )

                            val status = when {
                                !shizukuRunning -> "Не запущена"
                                shizukuGranted -> "Подключена"
                                else -> "Ожидает разрешения"
                            }

                            val statusColor = when {
                                !shizukuRunning -> Orange
                                shizukuGranted -> Green
                                else -> Orange
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier
                                        .size(9.dp)
                                        .background(
                                            statusColor,
                                            RoundedCornerShape(50)
                                        )
                                )

                                Spacer(Modifier.width(9.dp))

                                Text(
                                    status,
                                    color = White,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Text(
                                when {
                                    !shizukuRunning ->
                                        "Запусти службу в приложении Shizuku."
                                    shizukuGranted ->
                                        "RimMapper получил разрешение Shizuku."
                                    else ->
                                        "Нужно разрешить доступ для RimMapper."
                                },
                                color = Muted,
                                fontSize = 13.sp
                            )

                            Button(
                                onClick = onShizukuAction,
                                enabled = shizukuRunning && !shizukuGranted,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Purple,
                                    disabledContainerColor = Color(0xFF38313F)
                                ),
                                shape = RoundedCornerShape(11.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    when {
                                        !shizukuRunning -> "Shizuku не запущена"
                                        shizukuGranted -> "Разрешение получено"
                                        else -> "Выдать разрешение"
                                    }
                                )
                            }
                        }
                    }

                    Text(
                        "БЫСТРЫЙ ДОСТУП",
                        color = Muted,
                        fontSize = 11.sp,
                        letterSpacing = 1.5.sp
                    )

                    ActionCard(
                        "＋  Создать раскладку",
                        "Настроить управление для игры"
                    ) { page = "Раскладки" }

                    ActionCard(
                        "▣  Мои игры",
                        "Твои игровые профили"
                    ) { page = "Игры" }

                    ActionCard(
                        "⚙  Настройки",
                        "Параметры приложения"
                    ) { page = "Настройки" }

                    Spacer(Modifier.height(10.dp))

                } else {
                    Text(
                        page,
                        color = White,
                        fontSize = 27.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        when (page) {
                            "Игры" ->
                                "Твои игровые профили появятся здесь."
                            "Раскладки" ->
                                "Здесь будут храниться раскладки управления."
                            else ->
                                "Управление приложением и Shizuku."
                        },
                        color = Muted,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
fun ActionCard(
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = Card,
        shape = RoundedCornerShape(15.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    color = White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(Modifier.height(5.dp))

                Text(
                    description,
                    color = Muted,
                    fontSize = 12.sp
                )
            }

            Text("›", color = Purple, fontSize = 28.sp)
        }
    }
}
