
package com.rimmapper.app

import android.content.pm.PackageManager
import android.os.Bundle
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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            RimMapperApp()
        }
    }
}

private const val SHIZUKU_REQUEST_CODE = 1000

@Composable
fun RimMapperApp() {
    var selectedTab by remember { mutableIntStateOf(0) }
    var shizukuStatus by remember {
        mutableStateOf("Нажмите «Проверить»")
    }

    val background = Color(0xFF101014)
    val surface = Color(0xFF1B1B23)
    val accent = Color(0xFF8B5CF6)
    val text = Color.White
    val muted = Color(0xFF92929F)

    DisposableEffect(Unit) {
        val listener = Shizuku.OnRequestPermissionResultListener {
                requestCode, grantResult ->

            if (requestCode == SHIZUKU_REQUEST_CODE) {
                shizukuStatus =
                    if (grantResult == PackageManager.PERMISSION_GRANTED) {
                        "Разрешение Shizuku получено"
                    } else {
                        "Разрешение отклонено"
                    }
            }
        }

        Shizuku.addRequestPermissionResultListener(listener)

        onDispose {
            Shizuku.removeRequestPermissionResultListener(listener)
        }
    }

    fun checkShizuku() {
        try {
            if (!Shizuku.pingBinder()) {
                shizukuStatus = "Shizuku не запущен"
                return
            }

            if (Shizuku.checkSelfPermission() ==
                PackageManager.PERMISSION_GRANTED
            ) {
                shizukuStatus = "Shizuku подключён ✓"
            } else {
                shizukuStatus = "Ожидание разрешения..."

                Shizuku.requestPermission(
                    SHIZUKU_REQUEST_CODE
                )
            }
        } catch (e: Exception) {
            shizukuStatus = "Ошибка: ${e.message ?: "неизвестная"}"
        }
    }

    MaterialTheme {
        Scaffold(
            containerColor = background,
            bottomBar = {
                NavigationBar(
                    containerColor = surface
                ) {
                    listOf(
                        "Главная",
                        "Игры",
                        "Раскладки",
                        "Настройки"
                    ).forEachIndexed { index, title ->
                        NavigationBarItem(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            icon = {},
                            label = { Text(title) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedTextColor = accent,
                                unselectedTextColor = muted,
                                indicatorColor = accent.copy(alpha = 0.15f)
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
                    .padding(20.dp)
            ) {
                Text(
                    "RimMapper",
                    color = text,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    "Control your experience",
                    color = muted,
                    fontSize = 13.sp
                )

                Spacer(Modifier.height(28.dp))

                when (selectedTab) {
                    0 -> {
                        Text(
                            "Shizuku",
                            color = text,
                            fontSize = 20.sp
                        )

                        Spacer(Modifier.height(12.dp))

                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = surface
                            ),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(18.dp)) {
                                Text(
                                    "Shizuku",
                                    color = text,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )

                                Text(
                                    "Проверка состояния службы",
                                    color = muted
                                )

                                Spacer(Modifier.height(12.dp))

                                Text(
                                    shizukuStatus,
                                    color = accent,
                                    fontSize = 14.sp
                                )

                                Spacer(Modifier.height(16.dp))

                                Button(
                                    onClick = {
                                        checkShizuku()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = accent
                                    )
                                ) {
                                    Text("Проверить")
                                }
                            }
                        }

                        Spacer(Modifier.height(20.dp))

                        Text(
                            "Быстрые действия",
                            color = text,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(Modifier.height(12.dp))

                        listOf(
                            "Добавить игру",
                            "Создать профиль",
                            "Управление раскладками"
                        ).forEach {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = surface
                                ),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(
                                    it,
                                    color = text,
                                    modifier = Modifier.padding(18.dp)
                                )
                            }
                        }
                    }

                    1 -> Text(
                        "Игры",
                        color = text,
                        fontSize = 24.sp
                    )

                    2 -> Text(
                        "Раскладки",
                        color = text,
                        fontSize = 24.sp
                    )

                    3 -> Text(
                        "Настройки",
                        color = text,
                        fontSize = 24.sp
                    )
                }
            }
        }
    }
}
