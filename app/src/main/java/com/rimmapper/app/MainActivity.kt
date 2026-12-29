
package com.rimmapper.app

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

private val Background = Color(0xFF111114)
private val Card = Color(0xFF1C1B21)
private val Purple = Color(0xFF9865F5)
private val White = Color(0xFFF5F3F8)
private val Muted = Color(0xFF92909B)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { RimMapperApp() }
    }
}

@Composable
fun RimMapperApp() {
    var page by remember { mutableStateOf("Главная") }

    MaterialTheme {
        Scaffold(
            containerColor = Background,
            bottomBar = {
                NavigationBar(
                    containerColor = Card
                ) {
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
                                selectedIconColor = Purple,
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

                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier
                                        .size(9.dp)
                                        .background(
                                            Color(0xFFE5A34C),
                                            RoundedCornerShape(50)
                                        )
                                )
                                Spacer(Modifier.width(9.dp))
                                Text(
                                    "Не подключена",
                                    color = White,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Text(
                                "Для работы RimMapper требуется Shizuku.",
                                color = Muted,
                                fontSize = 13.sp
                            )

                            Button(
                                onClick = { page = "Настройки" },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Purple
                                ),
                                shape = RoundedCornerShape(11.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Настроить Shizuku")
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
                            "Игры" -> "Твои игровые профили появятся здесь."
                            "Раскладки" -> "Здесь будут храниться раскладки управления."
                            else -> "Управление приложением и Shizuku."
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
