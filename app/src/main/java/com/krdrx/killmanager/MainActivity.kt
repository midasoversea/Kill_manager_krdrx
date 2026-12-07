package com.krdrx.killmanager

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

data class AppProcessItem(
    val name: String,
    val packageName: String,
    val icon: Drawable,
    val isSystem: Boolean,
    val isSuspended: Boolean,
    val ramMb: Int,
    val isRunning: Boolean
)

class MainActivity : ComponentActivity() {
    private val permissionListener = Shizuku.OnRequestPermissionResultListener { _, grantResult ->
        val msg = if (grantResult == PackageManager.PERMISSION_GRANTED) {
            "Shizuku Diizinkan"
        } else {
            "Izin Shizuku Ditolak"
        }
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Shizuku.addRequestPermissionResultListener(permissionListener)
        ShellExecutor.requestShizukuPermission()
        setContent {
            MaterialTheme {
                KillManagerApp()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        Shizuku.removeRequestPermissionResultListener(permissionListener)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun KillManagerApp() {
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
        val saved = prefs.getStringSet("whitelist_pkgs", null)
        mutableStateOf(saved ?: defaultWhitelist)
    }

    fun updateWhitelist(newSet: Set<String>) {
        whitelist = newSet
        prefs.edit().putStringSet("whitelist_pkgs", newSet).apply()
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
        appList.filter { !it.isSystem && !whitelist.contains(it.packageName) && it.isRunning && !it.isSuspended }
    }

    Scaffold(
        topBar = {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Search, contentDescription = "Search")
                    Spacer(Modifier.width(12.dp))
                    TextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        )
                    )
                    IconButton(onClick = { loadApps() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Menu")
                        }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = {
                                    Text(if (onlyRunning) "Tampilkan Semua Terinstal" else "Hanya Proses Aktif + Frozen")
                                },
                                onClick = {
                                    showMenu = false
                                    onlyRunning = !onlyRunning
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(if (showSystemApps) "Sembunyikan App Sistem" else "Tampilkan App Sistem")
                                },
                                onClick = {
                                    showMenu = false
                                    showSystemApps = !showSystemApps
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Cek / Minta Izin Shizuku") },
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
                    icon = { Icon(Icons.Default.Clear, contentDescription = "Kill All") },
                    text = { Text("Kill All (${killableTargets.size})") }
                )
            }
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = "Resources") },
                    label = { Text("Resources") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.PlayArrow, contentDescription = "Processes") },
                    label = { Text("Processes") }
                )
            }
        }
    ) { innerPadding ->
        if (selectedTab == 1) {
            LazyColumn(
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
                                style = MaterialTheme.typography.bodyLarge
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
                                    isWhitelisted -> MaterialTheme.colorScheme.tertiary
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
                                Icon(Icons.Default.Close, contentDescription = "Force Stop")
                            }
                        }
                    }
                }
            }
        } else {
            ResourcesScreen(
                modifier = Modifier.padding(innerPadding),
                totalApps = appList.size,
                whitelistCount = whitelist.size
            )
        }

        selectedAppForSheet?.let { target ->
            ModalBottomSheet(onDismissRequest = { selectedAppForSheet = null }) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = target.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = target.packageName,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(16.dp))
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
        Icon(icon, contentDescription = null)
        Spacer(Modifier.width(16.dp))
        Text(title, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
fun ResourcesScreen(modifier: Modifier = Modifier, totalApps: Int, whitelistCount: Int) {
    val runtime = Runtime.getRuntime()
    val usedMemMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp)
    ) {
        Text(
            text = "Ringkasan Sistem",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(12.dp))
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Aplikasi Aktif / Frozen: $totalApps")
                Text("Aplikasi Dilindungi (Whitelist): $whitelistCount")
                Text("Alokasi Heap Aplikasi: $usedMemMb MB")
                Text(
                    text = "Status Shizuku: ${
                        if (ShellExecutor.isShizukuReady()) "Terhubung (Siap Eksekusi)" else "Belum Terhubung"
                    }"
                )
            }
        }
    }
}
