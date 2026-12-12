package com.krdrx.killmanager

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import android.net.Uri
import android.provider.Settings
import androidx.compose.material.icons.filled.Info
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalLifecycleOwner
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import android.os.Bundle
import org.json.JSONObject
import org.json.JSONArray
import androidx.activity.compose.rememberLauncherForActivityResult
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.core.view.WindowCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

private val ToscaLightColors = lightColorScheme(
    primary = Color(0xFF00796B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB2DFDB),
    onPrimaryContainer = Color(0xFF00251A),
    secondary = Color(0xFF00897B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCCE8E4),
    onSecondaryContainer = Color(0xFF05201D),
    tertiary = Color(0xFF00695C),
    background = Color(0xFFF6FAFA),
    onBackground = Color(0xFF101C1B),
    surface = Color(0xFFF6FAFA),
    onSurface = Color(0xFF101C1B),
    surfaceVariant = Color(0xFFE0ECEA),
    onSurfaceVariant = Color(0xFF3A4947),
    outline = Color(0xFF6A7977)
)

private val ToscaDarkColors = darkColorScheme(
    primary = Color(0xFF4DB6AC),
    onPrimary = Color(0xFF003731),
    primaryContainer = Color(0xFF005048),
    onPrimaryContainer = Color(0xFFB2DFDB),
    secondary = Color(0xFF80CBC4),
    onSecondary = Color(0xFF003732),
    secondaryContainer = Color(0xFF1E3533),
    onSecondaryContainer = Color(0xFFCCE8E4),
    tertiary = Color(0xFF80CBC4),
    background = Color(0xFF0E1514),
    onBackground = Color(0xFFE2ECEA),
    surface = Color(0xFF0E1514),
    onSurface = Color(0xFFE2ECEA),
    surfaceVariant = Color(0xFF1E2B2A),
    onSurfaceVariant = Color(0xFFB8C8C5),
    outline = Color(0xFF839390)
)

data class AppProcessItem(
    val name: String,
    val packageName: String,
    val icon: Drawable,
    val isSystem: Boolean,
    val isSuspended: Boolean,
    val ramMb: Int,
    val isRunning: Boolean
)


object WhitelistStorage {
    private const val PREFS_NAME = "killmanager_prefs"
    private const val LEGACY_SET_KEY = "whitelist_pkgs"
    private const val JSON_KEY = "whitelist_pkgs_json"

    private val CORE_PROTECTED = setOf(
        "com.krdrx.killmanager",
        "moe.shizuku.privileged.api"
    )

    fun normalize(raw: String): String = raw.substringBefore(':').trim()

    fun load(context: Context): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val result = linkedSetOf<String>()
        result.addAll(CORE_PROTECTED)

        val jsonStr = prefs.getString(JSON_KEY, null)
        if (!jsonStr.isNullOrBlank()) {
            try {
                val arr = org.json.JSONArray(jsonStr)
                for (i in 0 until arr.length()) {
                    val pkg = normalize(arr.optString(i))
                    if (pkg.isNotEmpty()) result.add(pkg)
                }
                return result
            } catch (_: Exception) {}
        }

        val legacySet = prefs.getStringSet(LEGACY_SET_KEY, emptySet()) ?: emptySet()
        legacySet.map { normalize(it) }.filter { it.isNotEmpty() }.forEach { result.add(it) }
        save(context, result)
        return result
    }

    fun save(context: Context, packages: Set<String>): Set<String> {
        val clean = linkedSetOf<String>()
        clean.addAll(CORE_PROTECTED)
        packages.map { normalize(it) }.filter { it.isNotEmpty() }.forEach { clean.add(it) }

        val arr = org.json.JSONArray(clean.sorted())
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(JSON_KEY, arr.toString())
            .putStringSet(LEGACY_SET_KEY, HashSet(clean))
            .commit()
        return clean
    }

    fun isProtected(processOrPkg: String, whitelist: Set<String>): Boolean {
        val basePkg = normalize(processOrPkg)
        if (basePkg.isEmpty()) return true
        if (basePkg in CORE_PROTECTED) return true
        return whitelist.any { normalize(it) == basePkg }
    }
}

class MainActivity : ComponentActivity() {
    private val permissionListener = Shizuku.OnRequestPermissionResultListener { _, grantResult ->
        val msg = if (grantResult == PackageManager.PERMISSION_GRANTED) {
            "Shizuku Diizinkan"
        } else {
            "Izin Shizuku Ditolak"
        }
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    private val notifPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            syncAutoKillServiceState(this)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Shizuku.addRequestPermissionResultListener(permissionListener)
        ShellExecutor.requestShizukuPermission()
        syncAutoKillServiceState(this)

        setContent {
            val context = LocalContext.current
            val prefs = remember { context.getSharedPreferences("killmanager_prefs", Context.MODE_PRIVATE) }
            var themeMode by remember { mutableIntStateOf(prefs.getInt("theme_mode", 0)) }
            var autoKillOnLock by remember { mutableStateOf(prefs.getBoolean("auto_kill_screen_lock", false)) }

            val systemDark = isSystemInDarkTheme()
            val useDarkTheme = when (themeMode) {
                1 -> false
                2 -> true
                else -> systemDark
            }
            val colorScheme = if (useDarkTheme) ToscaDarkColors else ToscaLightColors

            val view = LocalView.current
            if (!view.isInEditMode) {
                SideEffect {
                    val window = (view.context as Activity).window
                    window.statusBarColor = colorScheme.background.toArgb()
                    window.navigationBarColor = colorScheme.surfaceVariant.toArgb()
                    val insetsController = WindowCompat.getInsetsController(window, view)
                    insetsController.isAppearanceLightStatusBars = !useDarkTheme
                    insetsController.isAppearanceLightNavigationBars = !useDarkTheme
                }
            }

            MaterialTheme(colorScheme = colorScheme) {
                KillManagerApp(
                    themeMode = themeMode,
                    onThemeModeChange = { newMode ->
                        themeMode = newMode
                        prefs.edit().putInt("theme_mode", newMode).apply()
                    },
                    autoKillOnLock = autoKillOnLock,
                    onAutoKillOnLockChange = { enabled ->
                        autoKillOnLock = enabled
                        prefs.edit().putBoolean("auto_kill_screen_lock", enabled).apply()
                        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        ) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            syncAutoKillServiceState(context)
                        }
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        Shizuku.removeRequestPermissionResultListener(permissionListener)
    }

    companion object {
        fun syncAutoKillServiceState(context: Context) {
            val prefs = context.getSharedPreferences("killmanager_prefs", Context.MODE_PRIVATE)
            val enabled = prefs.getBoolean("auto_kill_screen_lock", false)
            val serviceIntent = Intent(context, AutoKillService::class.java)
            if (enabled) {
                ContextCompat.startForegroundService(context, serviceIntent)
            } else {
                context.stopService(serviceIntent)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun KillManagerApp(
    themeMode: Int,
    onThemeModeChange: (Int) -> Unit,
    autoKillOnLock: Boolean,
    onAutoKillOnLockChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("killmanager_prefs", Context.MODE_PRIVATE) }
    val defaultWhitelist = remember {
        setOf("com.krdrx.killmanager", "moe.shizuku.privileged.api", "com.google.android.gms")
    }

    var selectedTab by remember { mutableIntStateOf(1) }
    var searchQuery by remember { mutableStateOf("") }
    var showMenu by remember { mutableStateOf(false) }
    var showSystemApps by remember { mutableStateOf(false) }
    var onlyRunning by remember { mutableStateOf(true) }
    var isKillingAll by remember { mutableStateOf(false) }
    var appList by remember { mutableStateOf<List<AppProcessItem>>(emptyList()) }
    var selectedAppForSheet by remember { mutableStateOf<AppProcessItem?>(null) }
    var whitelist by remember {
        val saved = WhitelistStorage.load(context)
        mutableStateOf(saved ?: defaultWhitelist)
    }

    fun updateWhitelist(newSet: Set<String>) {
        whitelist = newSet
        WhitelistStorage.save(context, newSet)
    }

    fun loadApps() {
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                val pm = context.packageManager
                val runningMap = ShellExecutor.getRunningPackageMemoryMap()
                pm.getInstalledApplications(PackageManager.GET_META_DATA)
                    .mapNotNull { info ->
                        val isSys = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                        if (!showSystemApps && isSys) return@mapNotNull null
                        val freshInfo = try {
                            pm.getApplicationInfo(info.packageName, 0)
                        } catch (_: Exception) {
                            info
                        }
                        val isSusp = (freshInfo.flags and ApplicationInfo.FLAG_SUSPENDED) != 0
                        val ram = runningMap[info.packageName] ?: 0
                        val running = runningMap.containsKey(info.packageName)
                        if (onlyRunning && runningMap.isNotEmpty() && !running && !isSusp) return@mapNotNull null
                        AppProcessItem(
                            name = freshInfo.loadLabel(pm).toString(),
                            packageName = freshInfo.packageName,
                            icon = freshInfo.loadIcon(pm),
                            isSystem = isSys,
                            isSuspended = isSusp,
                            ramMb = ram,
                            isRunning = running
                        )
                    }
                    .sortedWith(compareByDescending<AppProcessItem> { it.isSuspended }.thenByDescending { it.ramMb })
            }
            appList = loaded
        }
    }

    LaunchedEffect(showSystemApps, onlyRunning) {
        loadApps()
    }

    val filteredApps = remember(appList, searchQuery) {
        if (searchQuery.isBlank()) {
            appList
        } else {
            appList.filter {
                it.name.contains(searchQuery, ignoreCase = true) ||
                    it.packageName.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    val killableTargets = remember(appList, whitelist) {
        appList.filter { !it.isSystem && !WhitelistStorage.isProtected(it.packageName, whitelist) && it.isRunning && !it.isSuspended }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(top = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "KRDRX-Kill Manager",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { loadApps() }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Menu",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (onlyRunning) "Tampilkan Semua Terinstal" else "Hanya Proses Aktif + Frozen",
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    onlyRunning = !onlyRunning
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (showSystemApps) "Sembunyikan App Sistem" else "Tampilkan App Sistem",
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    showSystemApps = !showSystemApps
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Cek / Minta Izin Shizuku",
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    ShellExecutor.requestShizukuPermission()
                                    val status = if (ShellExecutor.isShizukuReady()) {
                                        "Shizuku Aktif"
                                    } else {
                                        "Shizuku Belum Siap"
                                    }
                                    Toast.makeText(context, status, Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                }

                if (selectedTab == 1) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.width(12.dp))
                            TextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = {
                                    Text(
                                        text = "Search",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                colors = TextFieldDefaults.colors(
                                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    cursorColor = MaterialTheme.colorScheme.primary,
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent
                                )
                            )
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Clear Search",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            if (selectedTab == 1 && killableTargets.isNotEmpty() && !isKillingAll) {
                ExtendedFloatingActionButton(
                    onClick = {
                        isKillingAll = true
                        scope.launch(Dispatchers.IO) {
                            var killedCount = 0
                            killableTargets.forEach { target ->
                                val (ok, _) = ShellExecutor.forceStop(target.packageName)
                                if (ok) killedCount++
                            }
                            delay(350)
                            withContext(Dispatchers.Main) {
                                isKillingAll = false
                                Toast.makeText(
                                    context,
                                    "Kill All selesai: $killedCount aplikasi dimatikan",
                                    Toast.LENGTH_SHORT
                                ).show()
                                loadApps()
                            }
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    icon = { Icon(Icons.Default.Clear, contentDescription = "Kill All") },
                    text = { Text("Kill All (${killableTargets.size})", fontWeight = FontWeight.SemiBold) }
                )
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
            ) {
                val navColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    colors = navColors,
                    icon = { Icon(Icons.Default.Refresh, contentDescription = "Resources") },
                    label = { Text("Resources") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    colors = navColors,
                    icon = { Icon(Icons.Default.PlayArrow, contentDescription = "Processes") },
                    label = { Text("Processes") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    colors = navColors,
                    icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                    label = { Text("Settings") }
                )
            }
        }
    ) { innerPadding ->
        when (selectedTab) {
            0 -> ResourcesScreen(
                modifier = Modifier.padding(innerPadding),
                totalApps = appList.size,
                whitelistCount = whitelist.size,
                        whitelistPackages = whitelist,
                        onImportWhitelist = { imported -> whitelist = WhitelistStorage.save(context, imported) },
                autoKillEnabled = autoKillOnLock
            )
            1 -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                items(filteredApps, key = { it.packageName }) { app ->
                    val isWhitelisted = whitelist.contains(app.packageName)
                    val isProtected = app.isSystem || isWhitelisted
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = {
                                    if (app.isSuspended) {
                                        selectedAppForSheet = app
                                    }
                                },
                                onLongClick = { selectedAppForSheet = app }
                            )
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val bmp = remember(app.packageName, app.isSuspended) {
                            app.icon.toBitmap(96, 96).asImageBitmap()
                        }
                        Image(
                            bitmap = bmp,
                            contentDescription = app.name,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.name,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            val subText = when {
                                app.isSuspended -> "Frozen (Ketuk untuk Unfreeze)"
                                isWhitelisted && app.isRunning -> "RAM: ${app.ramMb} MB • Whitelisted"
                                app.isRunning -> "RAM: ${app.ramMb} MB"
                                isWhitelisted -> "Whitelisted"
                                else -> "Tidak aktif"
                            }
                            Text(
                                text = subText,
                                style = MaterialTheme.typography.bodySmall,
                                color = when {
                                    app.isSuspended -> MaterialTheme.colorScheme.primary
                                    isWhitelisted -> MaterialTheme.colorScheme.secondary
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        if (!isProtected && app.isRunning && !app.isSuspended) {
                            IconButton(onClick = {
                                scope.launch(Dispatchers.IO) {
                                    val (ok, msg) = ShellExecutor.forceStop(app.packageName)
                                    delay(250)
                                    withContext(Dispatchers.Main) {
                                        Toast.makeText(
                                            context,
                                            if (ok) "Killed: ${app.name}" else "Gagal: $msg",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        if (ok) loadApps()
                                    }
                                }
                            }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Force Stop",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
            2 -> SettingsScreen(
                modifier = Modifier.padding(innerPadding
                    ),
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange,
                autoKillOnLock = autoKillOnLock,
                onAutoKillOnLockChange = onAutoKillOnLockChange,
                        whitelistCount = whitelist.size,
                        onResetWhitelist = {
                            val defSet = setOf("com.krdrx.killmanager", "moe.shizuku.privileged.api")
                            whitelist = defSet
                        },
                        whitelistPackages = whitelist,
                        onImportWhitelist = { imported -> whitelist = imported }
                    )
        }

        selectedAppForSheet?.let { target ->
            ModalBottomSheet(
                onDismissRequest = { selectedAppForSheet = null },
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = target.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = target.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(16.dp))
                                        ActionOptionRow(
                        icon = Icons.Default.Info,
                        title = "Buka App Info Sistem (Tanpa Shizuku)",
                        onClick = {
                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", target.packageName, null)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                            selectedAppForSheet = null
                        }
                    )
ActionOptionRow(
                        icon = Icons.Default.Close,
                        title = "Force Stop (Kill Proses)",
                        onClick = {
                            scope.launch(Dispatchers.IO) {
                                val (ok, msg) = ShellExecutor.forceStop(target.packageName)
                                delay(250)
                                withContext(Dispatchers.Main) {
                                    Toast.makeText(
                                        context,
                                        if (ok) "Killed: ${target.name}" else "Gagal: $msg",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    loadApps()
                                }
                            }
                            selectedAppForSheet = null
                        }
                    )
                    ActionOptionRow(
                        icon = Icons.Default.Refresh,
                        title = if (target.isSuspended) {
                            "Unfreeze (Cairkan App)"
                        } else {
                            "Freeze (Suspend App ala Hail)"
                        },
                        onClick = {
                            val shouldSuspend = !target.isSuspended
                            scope.launch(Dispatchers.IO) {
                                val (ok, msg) = ShellExecutor.suspendApp(target.packageName, shouldSuspend)
                                delay(300)
                                withContext(Dispatchers.Main) {
                                    val label = if (shouldSuspend) "Frozen" else "Unfrozen"
                                    Toast.makeText(
                                        context,
                                        if (ok) "$label: ${target.name}" else "Gagal: $msg",
                                        Toast.LENGTH_LONG
                                    ).show()
                                    loadApps()
                                }
                            }
                            selectedAppForSheet = null
                        }
                    )
                    ActionOptionRow(
                        icon = Icons.Default.Lock,
                        title = "Lock Background (AppOps ala Appzuku)",
                        onClick = {
                            scope.launch(Dispatchers.IO) {
                                ShellExecutor.forceStop(target.packageName)
                                val (ok, msg) = ShellExecutor.lockBackground(target.packageName, true)
                                delay(250)
                                withContext(Dispatchers.Main) {
                                    Toast.makeText(
                                        context,
                                        if (ok) "Background Locked: ${target.name}" else "Gagal: $msg",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    loadApps()
                                }
                            }
                            selectedAppForSheet = null
                        }
                    )
                    ActionOptionRow(
                        icon = Icons.Default.Star,
                        title = if (whitelist.contains(target.packageName)) {
                            "Hapus dari Whitelist"
                        } else {
                            "Lindungi (Whitelist ala KillMyApps)"
                        },
                        onClick = {
                            val updated = if (whitelist.contains(target.packageName)) {
                                whitelist - target.packageName
                            } else {
                                whitelist + target.packageName
                            }
                            updateWhitelist(updated)
                            selectedAppForSheet = null
                        }
                    )
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
fun ActionOptionRow(icon: ImageVector, title: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun ResourcesScreen(
    modifier: Modifier = Modifier,
    totalApps: Int,
    whitelistCount: Int = 0,
    whitelistPackages: Set<String> = emptySet(),
    onImportWhitelist: (Set<String>) -> Unit = {},
    autoKillEnabled: Boolean = false
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefs = remember { context.getSharedPreferences("killmanager_prefs", Context.MODE_PRIVATE) }

    var shizukuBinderAlive by remember { mutableStateOf(ShellExecutor.isShizukuBinderAlive()) }
    var shizukuGranted by remember { mutableStateOf(ShellExecutor.isShizukuReady()) }
    var rootReady by remember { mutableStateOf(ShellExecutor.hasRootAccess()) }

    var lastTime by remember { mutableStateOf(prefs.getString("last_autokill_time", "Belum pernah berjalan") ?: "Belum pernah berjalan") }
    var lastStatus by remember { mutableStateOf(prefs.getString("last_autokill_status", "-") ?: "-") }
    var lastFreedMb by remember { mutableStateOf(prefs.getLong("last_autokill_freed_mb", 0L)) }
    var totalFreedMb by remember { mutableStateOf(prefs.getLong("total_freed_ram_mb", 0L)) }

    fun refreshAllStatus() {
        shizukuBinderAlive = ShellExecutor.isShizukuBinderAlive()
        if (shizukuBinderAlive && !ShellExecutor.isShizukuReady()) {
            ShellExecutor.requestShizukuPermission()
        }
        shizukuGranted = ShellExecutor.isShizukuReady()
        rootReady = ShellExecutor.hasRootAccess()
        lastTime = prefs.getString("last_autokill_time", "Belum pernah berjalan") ?: "Belum pernah berjalan"
        lastStatus = prefs.getString("last_autokill_status", "-") ?: "-"
        lastFreedMb = prefs.getLong("last_autokill_freed_mb", 0L)
        totalFreedMb = prefs.getLong("total_freed_ram_mb", 0L)
    }

    DisposableEffect(lifecycleOwner) {
        val binderListener = Shizuku.OnBinderReceivedListener {
            refreshAllStatus()
        }
        val permListener = Shizuku.OnRequestPermissionResultListener { _, _ ->
            refreshAllStatus()
        }
        Shizuku.addBinderReceivedListenerSticky(binderListener)
        Shizuku.addRequestPermissionResultListener(permListener)

        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshAllStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            Shizuku.removeBinderReceivedListener(binderListener)
            Shizuku.removeRequestPermissionResultListener(permListener)
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val runtime = Runtime.getRuntime()
    val usedMemMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Text(
            text = "Ringkasan Sistem & Akses",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(12.dp))
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Aplikasi Terpantau: $totalApps")
                Text("Aplikasi Whitelist: $whitelistCount")
                Text("Auto Kill Screen Lock: ${if (autoKillEnabled) "Aktif" else "Nonaktif"}")
                Text("Alokasi Heap Aplikasi: $usedMemMb MB")
                Spacer(Modifier.height(6.dp))
                val statusText = when {
                    rootReady -> "Root Aktif (Otomatis Siap Eksekusi)"
                    shizukuGranted -> "Shizuku Terhubung Otomatis (Siap Eksekusi)"
                    shizukuBinderAlive -> "Shizuku Berjalan — Menunggu Izin..."
                    else -> "Layanan Shizuku Belum Berjalan di Latar Belakang"
                }
                Text(
                    text = "Status Eksekutor: $statusText",
                    fontWeight = FontWeight.SemiBold,
                    color = if (rootReady || shizukuGranted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
                if (!rootReady && !shizukuGranted) {
                    Spacer(Modifier.height(10.dp))
                    Row {
                        Button(onClick = {
                            if (shizukuBinderAlive) {
                                ShellExecutor.requestShizukuPermission()
                            } else {
                                val opened = ShellExecutor.openShizukuApp(context)
                                if (!opened) {
                                    Toast.makeText(context, "Aplikasi Shizuku tidak terinstal", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }) {
                            Text(if (shizukuBinderAlive) "Izinkan Shizuku" else "Buka & Jalankan Shizuku")
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = { refreshAllStatus() }) {
                            Text("Segarkan")
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Text(
            text = "Ringkasan RAM & Log Auto Kill",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(12.dp))
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                val logRows = listOf(
                    Triple("RAM Bebas (Sesi Terakhir)", "$lastFreedMb MB", true),
                    Triple("Total Akumulasi RAM Bebas", "$totalFreedMb MB", false),
                    Triple("Waktu Auto Kill Terakhir", lastTime, false),
                    Triple("Status Eksekusi Terakhir", lastStatus, false)
                )

                logRows.forEachIndexed { index, (label, value, highlight) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1.1f)
                        )
                        Text(
                            text = value,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.End,
                            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(0.9f)
                        )
                    }
                    if (index < logRows.lastIndex) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    themeMode: Int = 0,
    onThemeModeChange: (Int) -> Unit = {},
    autoKillOnLock: Boolean = false,
    onAutoKillOnLockChange: (Boolean) -> Unit = {},
    whitelistCount: Int = 0,
    onResetWhitelist: () -> Unit = {},
    whitelistPackages: Set<String> = emptySet(),
    onImportWhitelist: (Set<String>) -> Unit = {}
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp)
    ) {
        Text(
            text = "Tampilan (Tema)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0 to "Sistem", 1 to "Terang", 2 to "Gelap").forEach { (mode, label) ->
                FilterChip(
                    selected = themeMode == mode,
                    onClick = { onThemeModeChange(mode) },
                    label = { Text(label) }
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        Text(
            text = "Pengaturan Otomatisasi",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(12.dp))
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto Kill on Screen Lock",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Otomatis mematikan semua aplikasi non-whitelist 2,5 detik setelah layar dikunci",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    androidx.compose.material3.Switch(
                        checked = autoKillOnLock,
                        onCheckedChange = onAutoKillOnLockChange
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Daftar Whitelist ($whitelistCount aplikasi dilindungi)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                val backupContext = androidx.compose.ui.platform.LocalContext.current

                val exportLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.CreateDocument("application/json")
                ) { uri ->
                    if (uri != null) {
                        try {
                            val root = JSONObject().apply {
                                put("app", "KRDRX-Kill Manager")
                                put("version", 1)
                                put("count", whitelistPackages.size)
                                put("packages", JSONArray(whitelistPackages.sorted()))
                            }
                            backupContext.contentResolver.openOutputStream(uri)?.use { out ->
                                out.write(root.toString(2).toByteArray(Charsets.UTF_8))
                            }
                            Toast.makeText(
                                backupContext,
                                "Backup berhasil (${whitelistPackages.size} aplikasi)",
                                Toast.LENGTH_SHORT
                            ).show()
                        } catch (e: Exception) {
                            Toast.makeText(
                                backupContext,
                                "Gagal export: ${e.message}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }

                val importLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        try {
                            val raw = backupContext.contentResolver.openInputStream(uri)
                                ?.bufferedReader(Charsets.UTF_8)
                                ?.use { it.readText() } ?: ""
                            val json = JSONObject(raw)
                            val arr = json.optJSONArray("packages") ?: JSONArray()
                            val restored = mutableSetOf<String>()
                            for (i in 0 until arr.length()) {
                                val pkg = arr.optString(i).trim()
                                if (pkg.isNotEmpty()) restored.add(pkg)
                            }
                            if (restored.isNotEmpty()) {
                                onImportWhitelist(restored)
                                Toast.makeText(
                                    backupContext,
                                    "Restore berhasil (${restored.size} aplikasi)",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                Toast.makeText(
                                    backupContext,
                                    "File backup kosong atau format tidak valid",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        } catch (e: Exception) {
                            Toast.makeText(
                                backupContext,
                                "Gagal import: ${e.message}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }

                androidx.compose.foundation.layout.Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { exportLauncher.launch("krdrx_whitelist_backup.json") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Export JSON", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Import JSON", maxLines = 1)
                    }
                }

                Spacer(Modifier.height(8.dp))

                OutlinedButton(onClick = onResetWhitelist) {
                    Text("Reset Whitelist ke Default")
                }
            }
        }
    }
}
