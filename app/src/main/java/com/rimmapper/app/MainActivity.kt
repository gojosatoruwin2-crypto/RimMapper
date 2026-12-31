package com.rimmapper.app

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import rikka.shizuku.Shizuku

private val Background = Color(0xFF101014)
private val SurfaceDark = Color(0xFF1B1B23)
private val Purple = Color(0xFF8B5CF6)
private val White = Color.White
private val Muted = Color(0xFF92929F)

data class AppEntry(
    val name: String,
    val packageName: String,
    val isGame: Boolean
)

data class GameProfile(
    val name: String,
    val gameName: String,
    val packageName: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { RimMapperApp() }
    }
}

fun getInstalledApps(context: Context): List<AppEntry> {
    val intent = Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_LAUNCHER)
    }

    return context.packageManager
        .queryIntentActivities(intent, 0)
        .mapNotNull { info ->
            val appInfo = info.activityInfo.applicationInfo
            AppEntry(
                name = info.loadLabel(context.packageManager).toString(),
                packageName = appInfo.packageName,
                isGame = appInfo.flags and ApplicationInfo.FLAG_IS_GAME != 0
            )
        }
        .distinctBy { it.packageName }
        .sortedBy { it.name.lowercase() }
}

fun loadProfiles(context: Context): List<GameProfile> {
    return try {
        val saved = context.getSharedPreferences(
            "rimmapper_profiles",
            Context.MODE_PRIVATE
        ).getString("profiles", "[]") ?: "[]"

        val array = JSONArray(saved)

        List(array.length()) { index ->
            val item = array.getJSONObject(index)
            GameProfile(
                name = item.getString("name"),
                gameName = item.getString("gameName"),
                packageName = item.getString("packageName")
            )
        }
    } catch (e: Exception) {
        emptyList()
    }
}

fun saveProfiles(context: Context, profiles: List<GameProfile>) {
    val array = JSONArray()

    profiles.forEach { profile ->
        array.put(
            JSONObject().apply {
                put("name", profile.name)
                put("gameName", profile.gameName)
                put("packageName", profile.packageName)
            }
        )
    }

    context.getSharedPreferences(
        "rimmapper_profiles",
        Context.MODE_PRIVATE
    ).edit()
        .putString("profiles", array.toString())
        .apply()
}

fun loadActiveProfile(context: Context): String? {
    return context.getSharedPreferences(
        "rimmapper_profiles",
        Context.MODE_PRIVATE
    ).getString("active_profile", null)
}

fun saveActiveProfile(context: Context, name: String?) {
    context.getSharedPreferences(
        "rimmapper_profiles",
        Context.MODE_PRIVATE
    ).edit()
        .putString("active_profile", name)
        .apply()
}

@Composable
fun RimMapperApp() {
    var selectedTab by remember { mutableIntStateOf(0) }

    var shizukuStatus by remember {
        mutableStateOf("Нажмите «Проверить»")
    }

    var inputStatus by remember {
        mutableStateOf("InputService не подключён")
    }

    var overlayStatus by remember {
        mutableStateOf("")
    }

    val context = LocalContext.current

    var apps by remember {
        mutableStateOf<List<AppEntry>>(emptyList())
    }

    var selectedApp by remember {
        mutableStateOf<AppEntry?>(null)
    }

    var profiles by remember {
        mutableStateOf(loadProfiles(context))
    }

    var activeProfile by remember {
        mutableStateOf(loadActiveProfile(context))
    }

    var showProfileDialog by remember {
        mutableStateOf(false)
    }

    var profileName by remember {
        mutableStateOf("")
    }

    var editingProfile by remember {
        mutableStateOf<GameProfile?>(null)
    }

    var detailsProfile by remember {
        mutableStateOf<GameProfile?>(null)
    }

    var deletingProfile by remember {
        mutableStateOf<GameProfile?>(null)
    }

    fun startMapper() {
        try {
            if (!Settings.canDrawOverlays(context)) {
                overlayStatus =
                    "Разрешите отображение поверх других приложений"

                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}")
                )

                context.startActivity(intent)
                return
            }

            val profile = profiles.find {
                it.name == activeProfile
            }

            if (profile == null) {
                overlayStatus = "Сначала выберите активный профиль"
                return
            }

            val gameIntent =
                context.packageManager.getLaunchIntentForPackage(
                    profile.packageName
                )

            if (gameIntent == null) {
                overlayStatus = "Не удалось найти запуск игры"
                return
            }

            context.startService(
                Intent(context, OverlayService::class.java).apply {
                    action = OverlayService.ACTION_SHOW
                    putExtra(
                        OverlayService.EXTRA_PROFILE_NAME,
                        profile.name
                    )
                }
            )

            gameIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(gameIntent)

            overlayStatus = "Запуск ${profile.gameName}..."

        } catch (e: Exception) {
            overlayStatus =
                "Ошибка запуска: ${e.javaClass.simpleName}"
        }
    }

    DisposableEffect(Unit) {
        val permissionListener =
            Shizuku.OnRequestPermissionResultListener {
                    requestCode, grantResult ->

                if (requestCode == 1000) {
                    shizukuStatus =
                        if (grantResult == PackageManager.PERMISSION_GRANTED)
                            "Shizuku подключён ✓"
                        else
                            "Разрешение отклонено"
                }

                if (requestCode == ShizukuManager.REQUEST_CODE) {
                    if (grantResult == PackageManager.PERMISSION_GRANTED) {
                        ShizukuManager.connect(context) {
                            inputStatus = it
                        }
                    } else {
                        inputStatus = "Разрешение Shizuku отклонено"
                    }
                }
            }

        val binderReceivedListener =
            Shizuku.OnBinderReceivedListener {
                shizukuStatus = "Binder получен ✓"
            }

        val binderDeadListener =
            Shizuku.OnBinderDeadListener {
                shizukuStatus = "Соединение потеряно"
                inputStatus = "Shizuku отключён"
            }

        Shizuku.addRequestPermissionResultListener(permissionListener)
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)

        onDispose {
            Shizuku.removeRequestPermissionResultListener(permissionListener)
            Shizuku.removeBinderReceivedListener(binderReceivedListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
        }
    }

    fun checkShizuku() {
        try {
            if (!Shizuku.pingBinder()) {
                shizukuStatus =
                    "Binder не получен: Provider не подключён"
                return
            }

            if (
                Shizuku.checkSelfPermission() ==
                PackageManager.PERMISSION_GRANTED
            ) {
                shizukuStatus = "Shizuku подключён ✓"
            } else {
                shizukuStatus = "Ожидание разрешения..."
                Shizuku.requestPermission(1000)
            }
        } catch (e: Exception) {
            shizukuStatus = "Ошибка: ${e.javaClass.simpleName}"
        }
    }

    MaterialTheme {
        Scaffold(
            containerColor = Background,
            bottomBar = {
                NavigationBar(containerColor = SurfaceDark) {
                    listOf(
                        "Главная",
                        "Игры",
                        "Раскладки",
                        "Профили",
                        "Настройки"
                    ).forEachIndexed { index, title ->

                        NavigationBarItem(
                            selected = selectedTab == index,
                            onClick = {
                                selectedTab = index

                                if (index == 1) {
                                    apps = getInstalledApps(context)
                                }

                                if (index == 3) {
                                    profiles = loadProfiles(context)
                                    activeProfile = loadActiveProfile(context)
                                }
                            },
                            icon = {},
                            label = {
                                Text(title, fontSize = 10.sp)
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedTextColor = Purple,
                                unselectedTextColor = Muted,
                                indicatorColor = Purple.copy(alpha = 0.15f)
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
                    color = White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    "Control your experience",
                    color = Muted,
                    fontSize = 13.sp
                )

                Spacer(Modifier.height(28.dp))

                when (selectedTab) {

                    0 -> {
                        Text("Shizuku", color = White, fontSize = 20.sp)

                        Spacer(Modifier.height(12.dp))

                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = SurfaceDark
                            ),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(18.dp)) {
                                Text(
                                    "Shizuku",
                                    color = White,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )

                                Text(
                                    "Проверка состояния службы",
                                    color = Muted
                                )

                                Spacer(Modifier.height(12.dp))

                                Text(shizukuStatus, color = Purple)

                                Spacer(Modifier.height(16.dp))

                                Button(
                                    onClick = { checkShizuku() },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Purple
                                    )
                                ) {
                                    Text("Проверить")
                                }

                                Spacer(Modifier.height(10.dp))

                                Button(
                                    onClick = {
                                        ShizukuManager.connect(context) {
                                            inputStatus = it
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Purple
                                    )
                                ) {
                                    Text("Подключить InputService")
                                }

                                Spacer(Modifier.height(8.dp))

                                Text(inputStatus, color = Purple)

                                Spacer(Modifier.height(8.dp))

                                Button(
                                    onClick = {
                                        inputStatus =
                                            if (ShizukuManager.pingInputService())
                                                "PING: успешно ✓"
                                            else
                                                "PING: ошибка соединения"
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SurfaceDark
                                    )
                                ) {
                                    Text("Проверить PING")
                                }
                            }
                        }

                        Spacer(Modifier.height(24.dp))

                        Text(
                            "Mapper",
                            color = White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(Modifier.height(12.dp))

                        Button(
                            onClick = { startMapper() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Purple
                            )
                        ) {
                            Text(
                                "Start",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (overlayStatus.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            Text(overlayStatus, color = Purple)
                        }

                        Spacer(Modifier.height(24.dp))

                        Text(
                            "Быстрые действия",
                            color = White,
                            fontSize = 20.sp
                        )

                        Spacer(Modifier.height(12.dp))

                        listOf(
                            "Добавить игру",
                            "Создать профиль",
                            "Управление раскладками"
                        ).forEach { action ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = SurfaceDark
                                ),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(
                                    action,
                                    color = White,
                                    modifier = Modifier.padding(18.dp)
                                )
                            }
                        }
                    }

                    1 -> {
                        Text(
                            "Игры и приложения",
                            color = White,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(Modifier.height(8.dp))
                        Text("Найдено: ${apps.size}", color = Muted)
                        Spacer(Modifier.height(16.dp))

                        Button(
                            onClick = {
                                apps = getInstalledApps(context)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Purple
                            )
                        ) {
                            Text("Обновить список")
                        }

                        selectedApp?.let { app ->
                            Spacer(Modifier.height(16.dp))

                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = Purple.copy(alpha = 0.15f)
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(16.dp)) {
                                    Text("Выбрано", color = Purple)

                                    Text(
                                        app.name,
                                        color = White,
                                        fontWeight = FontWeight.Bold
                                    )

                                    Text(
                                        app.packageName,
                                        color = Muted,
                                        fontSize = 11.sp
                                    )

                                    Spacer(Modifier.height(12.dp))

                                    Button(
                                        onClick = {
                                            profileName = ""
                                            editingProfile = null
                                            showProfileDialog = true
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Purple
                                        )
                                    ) {
                                        Text("＋ Создать профиль")
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        if (apps.isEmpty()) {
                            Text("Приложения не найдены", color = Muted)
                        }

                        apps.forEach { app ->
                            val isSelected =
                                selectedApp?.packageName == app.packageName

                            Card(
                                onClick = {
                                    selectedApp = app
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 9.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor =
                                        if (isSelected)
                                            Purple.copy(alpha = 0.18f)
                                        else SurfaceDark
                                ),
                                border = if (isSelected)
                                    BorderStroke(1.dp, Purple)
                                else null,
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(Modifier.padding(15.dp)) {
                                    Text(
                                        app.name,
                                        color = White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )

                                    Text(
                                        if (app.isGame) "Игра" else "Приложение",
                                        color = Purple,
                                        fontSize = 12.sp
                                    )

                                    Text(
                                        app.packageName,
                                        color = Muted,
                                        fontSize = 11.sp
                                    )

                                    if (isSelected) {
                                        Spacer(Modifier.height(5.dp))
                                        Text("✓ Выбрано", color = Purple)
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        Text(
                            "Редактор раскладок",
                            color = White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(Modifier.height(8.dp))

                        val currentProfile = profiles.find {
                            it.name == activeProfile
                        }

                        if (currentProfile == null) {
                            Text(
                                "Сначала выберите активный профиль.",
                                color = Muted
                            )

                            Spacer(Modifier.height(12.dp))

                            Button(
                                onClick = {
                                    selectedTab = 3
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Purple
                                )
                            ) {
                                Text("Открыть профили")
                            }
                        } else {
                            Text(
                                "Игра: ${currentProfile.gameName}",
                                color = Purple
                            )

                            Text(
                                "Профиль: ${currentProfile.name}",
                                color = Muted
                            )

                            Spacer(Modifier.height(16.dp))

                            LayoutEditorScreen(
                                profileName = currentProfile.name,
                                context = context
                            )
                        }
                    }

                    3 -> {
                        Text(
                            "Профили",
                            color = White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(Modifier.height(8.dp))

                        Text(
                            "Сохранённые настройки для игр: ${profiles.size}",
                            color = Muted
                        )

                        Spacer(Modifier.height(12.dp))

                        Text(
                            "Активный профиль: ${activeProfile ?: "Не выбран"}",
                            color = Purple
                        )

                        Spacer(Modifier.height(16.dp))

                        if (profiles.isEmpty()) {
                            Text(
                                "Пока нет созданных профилей. Перейдите во вкладку «Игры», чтобы создать профиль.",
                                color = Muted
                            )
                        }

                        profiles.forEach { profile ->
                            val isActive = activeProfile == profile.name

                            Card(
                                onClick = {
                                    detailsProfile = profile
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor =
                                        if (isActive)
                                            Purple.copy(alpha = 0.15f)
                                        else SurfaceDark
                                ),
                                border = if (isActive)
                                    BorderStroke(1.dp, Purple)
                                else null,
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(Modifier.padding(16.dp)) {
                                    Text(
                                        profile.name,
                                        color = White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp
                                    )

                                    Text(
                                        profile.gameName,
                                        color = Purple
                                    )

                                    Text(
                                        profile.packageName,
                                        color = Muted,
                                        fontSize = 11.sp
                                    )

                                    if (isActive) {
                                        Spacer(Modifier.height(5.dp))
                                        Text(
                                            "✓ Активный профиль",
                                            color = Purple
                                        )
                                    }

                                    Spacer(Modifier.height(8.dp))

                                    Text(
                                        "Нажмите для управления",
                                        color = Muted,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }

                    4 -> {
                        Text(
                            "Настройки",
                            color = White,
                            fontSize = 24.sp
                        )
                    }
                }
            }
        }

        if (
            showProfileDialog &&
            selectedApp != null &&
            editingProfile == null
        ) {
            AlertDialog(
                onDismissRequest = {
                    showProfileDialog = false
                },
                containerColor = SurfaceDark,
                title = {
                    Text("Новый профиль", color = White)
                },
                text = {
                    Column {
                        Text(
                            "Игра: ${selectedApp!!.name}",
                            color = Muted
                        )

                        Spacer(Modifier.height(12.dp))

                        OutlinedTextField(
                            value = profileName,
                            onValueChange = { profileName = it },
                            label = { Text("Название профиля") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Purple,
                                focusedLabelColor = Purple,
                                cursorColor = Purple,
                                focusedTextColor = White,
                                unfocusedTextColor = White
                            )
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val app = selectedApp
                            val name = profileName.trim()

                            if (app != null && name.isNotEmpty()) {
                                val profile = GameProfile(
                                    name = name,
                                    gameName = app.name,
                                    packageName = app.packageName
                                )

                                profiles = profiles + profile
                                saveProfiles(context, profiles)
                                showProfileDialog = false
                            }
                        }
                    ) {
                        Text("Создать", color = Purple)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            showProfileDialog = false
                        }
                    ) {
                        Text("Отмена", color = Muted)
                    }
                }
            )
        }

        detailsProfile?.let { profile ->
            AlertDialog(
                onDismissRequest = {
                    detailsProfile = null
                },
                containerColor = SurfaceDark,
                title = {
                    Text(profile.name, color = White)
                },
                text = {
                    Column {
                        Text(
                            "Игра: ${profile.gameName}",
                            color = Purple
                        )

                        Spacer(Modifier.height(6.dp))

                        Text(
                            profile.packageName,
                            color = Muted
                        )

                        Spacer(Modifier.height(12.dp))

                        if (activeProfile == profile.name) {
                            Text(
                                "Этот профиль активен ✓",
                                color = Purple
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            activeProfile = profile.name
                            saveActiveProfile(context, activeProfile)
                            detailsProfile = null
                        }
                    ) {
                        Text(
                            if (activeProfile == profile.name)
                                "Активен"
                            else "Сделать активным",
                            color = Purple
                        )
                    }
                },
                dismissButton = {
                    Row {
                        TextButton(
                            onClick = {
                                profileName = profile.name

                                selectedApp = apps.find {
                                    it.packageName == profile.packageName
                                } ?: AppEntry(
                                    profile.gameName,
                                    profile.packageName,
                                    false
                                )

                                editingProfile = profile
                                detailsProfile = null
                                showProfileDialog = true
                            }
                        ) {
                            Text("Переименовать", color = Purple)
                        }

                        TextButton(
                            onClick = {
                                deletingProfile = profile
                                detailsProfile = null
                            }
                        ) {
                            Text(
                                "Удалить",
                                color = Color(0xFFFF6B6B)
                            )
                        }
                    }
                }
            )
        }

        deletingProfile?.let { profile ->
            AlertDialog(
                onDismissRequest = {
                    deletingProfile = null
                },
                containerColor = SurfaceDark,
                title = {
                    Text("Удалить профиль?", color = White)
                },
                text = {
                    Text(
                        "Профиль «${profile.name}» будет удалён.",
                        color = Muted
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            profiles = profiles.filterNot {
                                it == profile
                            }

                            if (activeProfile == profile.name) {
                                activeProfile = null
                                saveActiveProfile(context, null)
                            }

                            saveProfiles(context, profiles)
                            deletingProfile = null
                        }
                    ) {
                        Text(
                            "Удалить",
                            color = Color(0xFFFF6B6B)
                        )
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            deletingProfile = null
                        }
                    ) {
                        Text("Отмена", color = Muted)
                    }
                }
            )
        }

        if (showProfileDialog && editingProfile != null) {
            AlertDialog(
                onDismissRequest = {
                    showProfileDialog = false
                    editingProfile = null
                },
                containerColor = SurfaceDark,
                title = {
                    Text(
                        "Переименовать профиль",
                        color = White
                    )
                },
                text = {
                    OutlinedTextField(
                        value = profileName,
                        onValueChange = { profileName = it },
                        label = { Text("Новое название") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Purple,
                            focusedLabelColor = Purple,
                            cursorColor = Purple,
                            focusedTextColor = White,
                            unfocusedTextColor = White
                        )
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val old = editingProfile
                            val newName = profileName.trim()

                            if (old != null && newName.isNotEmpty()) {
                                profiles = profiles.map {
                                    if (it == old)
                                        it.copy(name = newName)
                                    else
                                        it
                                }

                                if (activeProfile == old.name) {
                                    activeProfile = newName
                                    saveActiveProfile(context, newName)
                                }

                                saveProfiles(context, profiles)

                                showProfileDialog = false
                                editingProfile = null
                            }
                        }
                    ) {
                        Text("Сохранить", color = Purple)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            showProfileDialog = false
                            editingProfile = null
                        }
                    ) {
                        Text("Отмена", color = Muted)
                    }
                }
            )
        }
    }
}
