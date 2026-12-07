import os

files = {
    ".github/workflows/build.yml": """name: Build Debug APK
on:
  push:
    branches: [ main ]
  workflow_dispatch:

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - name: Checkout repository
        uses: actions/checkout@v4

      - name: Set up JDK 17
        uses: actions/setup-java@v4
        with:
          java-version: '17'
          distribution: 'temurin'

      - name: Setup Gradle
        uses: gradle/actions/setup-gradle@v3
        with:
          gradle-version: '8.7'

      - name: Build Debug APK
        run: gradle assembleDebug --stacktrace

      - name: Upload APK artifact
        uses: actions/upload-artifact@v4
        with:
          name: KillManager-krdrx-debug
          path: app/build/outputs/apk/debug/*.apk
""",
    "settings.gradle.kts": """pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "Kill_manager_krdrx"
include(":app")
""",
    "build.gradle.kts": """plugins {
    id("com.android.application") version "8.5.2" apply false
    id("org.jetbrains.kotlin.android") version "1.9.24" apply false
}
""",
    "gradle.properties": """org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
android.useAndroidX=true
kotlin.code.style=official
android.nonTransitiveRClass=true
""",
    "app/build.gradle.kts": """plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.krdrx.killmanager"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.krdrx.killmanager"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0-alpha"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("androidx.activity:activity-compose:1.9.1")
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
}
""",
    "app/proguard-rules.pro": """# Keep Shizuku classes
-keep class rikka.shizuku.** { *; }
""",
    "app/src/main/AndroidManifest.xml": """<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:tools="http://schemas.android.com/tools">

    <uses-permission android:name="android.permission.QUERY_ALL_PACKAGES"
        tools:ignore="QueryAllPackagesPermission" />
    <uses-permission android:name="android.permission.KILL_BACKGROUND_PROCESSES" />

    <application
        android:allowBackup="true"
        android:label="Kill Manager"
        android:supportsRtl="true"
        android:theme="@android:style/Theme.Material.Light.NoActionBar">

        <activity
            android:name=".MainActivity"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>

        <provider
            android:name="rikka.shizuku.ShizukuProvider"
            android:authorities="${applicationId}.shizuku"
            android:multiprocess="false"
            android:enabled="true"
            android:exported="true"
            android:permission="android.permission.INTERACT_ACROSS_USERS_FULL" />
    </application>
</manifest>
""",
    "app/src/main/java/com/krdrx/killmanager/ShellExecutor.kt": """package com.krdrx.killmanager

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.InputStreamReader

object ShellExecutor {
    fun isShizukuReady(): Boolean {
        return try {
            Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (e: Exception) {
            false
        }
    }

    fun requestShizukuPermission(requestCode: Int = 1001) {
        if (Shizuku.pingBinder() && Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            Shizuku.requestPermission(requestCode)
        }
    }

    fun runCommand(cmd: String): Pair<Boolean, String> {
        if (!isShizukuReady()) return Pair(false, "Shizuku belum aktif atau izin ditolak")
        return try {
            val process = Shizuku.newProcess(arrayOf("sh", "-c", cmd), null, null)
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            val output = reader.readText()
            val exitCode = process.waitFor()
            Pair(exitCode == 0, output.trim())
        } catch (e: Exception) {
            Pair(false, e.message ?: "Error eksekusi shell")
        }
    }

    fun forceStop(pkg: String) = runCommand("am force-stop $pkg")
    fun suspendApp(pkg: String, suspend: Boolean) = runCommand("pm suspend ${if (suspend) "" else "--unsuspend "}$pkg")
    fun disableApp(pkg: String, disable: Boolean) = runCommand("pm ${if (disable) "disable-user --user 0" else "enable"} $pkg")
    fun lockBackground(pkg: String, lock: Boolean) = runCommand("cmd appops set $pkg RUN_IN_BACKGROUND ${if (lock) "ignore" else "allow"}")
}
""",
    "app/src/main/java/com/krdrx/killmanager/MainActivity.kt": """package com.krdrx.killmanager

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

data class AppProcessItem(
    val name: String,
    val packageName: String,
    val icon: Drawable,
    val isSystem: Boolean,
    val isSuspended: Boolean
)

class MainActivity : ComponentActivity() {
    private val permissionListener = Shizuku.OnRequestPermissionResultListener { _, grantResult ->
        val msg = if (grantResult == PackageManager.PERMISSION_GRANTED) "Shizuku Diizinkan" else "Izin Shizuku Ditolak"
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
    var selectedTab by remember { mutableIntStateOf(1) } // 0: Resources, 1: Processes
    var searchQuery by remember { mutableStateOf("") }
    var showMenu by remember { mutableStateOf(false) }
    var showSystemApps by remember { mutableStateOf(false) }
    var appList by remember { mutableStateOf<List<AppProcessItem>>(emptyList()) }
    var selectedAppForSheet by remember { mutableStateOf<AppProcessItem?>(null) }
    var whitelist by remember { mutableStateOf(setOf("com.krdrx.killmanager", "moe.shizuku.privileged.api")) }

    fun loadApps() {
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                val pm = context.packageManager
                pm.getInstalledApplications(PackageManager.GET_META_DATA)
                    .mapNotNull { info ->
                        val isSys = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                        if (!showSystemApps && isSys) return@mapNotNull null
                        val isSusp = (info.flags and ApplicationInfo.FLAG_SUSPENDED) != 0
                        AppProcessItem(
                            name = info.loadLabel(pm).toString(),
                            packageName = info.packageName,
                            icon = info.loadIcon(pm),
                            isSystem = isSys,
                            isSuspended = isSusp
                        )
                    }
                    .sortedBy { it.name.lowercase() }
            }
            appList = loaded
        }
    }

    LaunchedEffect(showSystemApps) { loadApps() }

    val filteredApps = remember(appList, searchQuery) {
        if (searchQuery.isBlank()) appList
        else appList.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
            it.packageName.contains(searchQuery, ignoreCase = true)
        }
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
                            focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                            unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent
                        )
                    )
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Menu")
                        }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Cek / Minta Izin Shizuku") },
                                onClick = {
                                    showMenu = false
                                    ShellExecutor.requestShizukuPermission()
                                    val status = if (ShellExecutor.isShizukuReady()) "Shizuku Aktif" else "Shizuku Belum Siap"
                                    Toast.makeText(context, status, Toast.LENGTH_SHORT).show()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (showSystemApps) "Sembunyikan App Sistem" else "Tampilkan App Sistem") },
                                onClick = {
                                    showMenu = false
                                    showSystemApps = !showSystemApps
                                }
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Outlined.Speed, contentDescription = "Resources") },
                    label = { Text("Resources") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Outlined.PlayArrow, contentDescription = "Processes") },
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
                    val isProtected = app.isSystem || whitelist.contains(app.packageName)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = {},
                                onLongClick = { selectedAppForSheet = app }
                            )
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val bmp = remember(app.packageName) { app.icon.toBitmap(96, 96).asImageBitmap() }
                        Image(bitmap = bmp, contentDescription = app.name, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.name, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = if (app.isSuspended) "Status: Frozen (Suspended)" else app.packageName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!isProtected) {
                            IconButton(onClick = {
                                scope.launch(Dispatchers.IO) {
                                    val (ok, msg) = ShellExecutor.forceStop(app.packageName)
                                    withContext(Dispatchers.Main) {
                                        Toast.makeText(context, if (ok) "Killed: ${app.name}" else msg, Toast.LENGTH_SHORT).show()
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
            ResourcesScreen(modifier = Modifier.padding(innerPadding), totalApps = appList.size)
        }

        selectedAppForSheet?.let { target ->
            ModalBottomSheet(onDismissRequest = { selectedAppForSheet = null }) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(target.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(target.packageName, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(16.dp))
                    ListItem(
                        headlineContent = { Text("Force Stop (Kill Proses)") },
                        leadingContent = { Icon(Icons.Default.Close, null) },
                        modifier = Modifier.combinedClickable(onClick = {
                            scope.launch(Dispatchers.IO) { ShellExecutor.forceStop(target.packageName) }
                            selectedAppForSheet = null
                        })
                    )
                    ListItem(
                        headlineContent = { Text(if (target.isSuspended) "Unfreeze (Cairkan App)" else "Freeze (Suspend App ala Hail)") },
                        leadingContent = { Icon(Icons.Default.AcUnit, null) },
                        modifier = Modifier.combinedClickable(onClick = {
                            scope.launch(Dispatchers.IO) {
                                ShellExecutor.suspendApp(target.packageName, !target.isSuspended)
                                loadApps()
                            }
                            selectedAppForSheet = null
                        })
                    )
                    ListItem(
                        headlineContent = { Text("Lock Background (AppOps ala Appzuku)") },
                        leadingContent = { Icon(Icons.Default.Lock, null) },
                        modifier = Modifier.combinedClickable(onClick = {
                            scope.launch(Dispatchers.IO) {
                                ShellExecutor.forceStop(target.packageName)
                                ShellExecutor.lockBackground(target.packageName, true)
                            }
                            selectedAppForSheet = null
                        })
                    )
                    ListItem(
                        headlineContent = { Text(if (whitelist.contains(target.packageName)) "Hapus dari Whitelist" else "Lindungi (Whitelist ala KillMyApps)") },
                        leadingContent = { Icon(Icons.Default.Shield, null) },
                        modifier = Modifier.combinedClickable(onClick = {
                            whitelist = if (whitelist.contains(target.packageName)) whitelist - target.packageName else whitelist + target.packageName
                            selectedAppForSheet = null
                        })
                    )
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
fun ResourcesScreen(modifier: Modifier = Modifier, totalApps: Int) {
    val runtime = Runtime.getRuntime()
    val usedMemMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)
    Column(modifier = modifier.fillMaxSize().padding(20.dp)) {
        Text("Ringkasan Sistem", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Aplikasi Terpantau: $totalApps")
                Text("Alokasi Heap Aplikasi: $usedMemMb MB")
                Text("Status Shizuku: ${if (ShellExecutor.isShizukuReady()) "Terhubung (Siap Eksekusi)" else "Belum Terhubung"}")
            }
        }
    }
}
"""
}

for path, content in files.items():
    dir_name = os.path.dirname(path)
    if dir_name:
        os.makedirs(dir_name, exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        f.write(content.lstrip("\n"))

print("Struktur proyek Kill_manager_krdrx berhasil dibuat.")
