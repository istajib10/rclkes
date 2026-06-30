package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.zIndex
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.*
import com.example.ui.*
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme(darkTheme = viewModel.isDarkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppContent(viewModel = viewModel)
                }
            }
        }
    }
}

// Keeping a simple Greeting composable so that existing screenshot and layout tests continue to compile successfully.
@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text = "Hello $name!", color = MaterialTheme.colorScheme.onBackground)
    }
}

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun AppContent(viewModel: MainViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Observables from Database
    val patientList by viewModel.patients.collectAsStateWithLifecycle()
    val medicineList by viewModel.medicines.collectAsStateWithLifecycle()
    val memberList by viewModel.members.collectAsStateWithLifecycle()
    val notificationList by viewModel.notifications.collectAsStateWithLifecycle()
    val engagementLogsList by viewModel.engagementLogs.collectAsStateWithLifecycle()

    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val isTablet = screenWidth > 600.dp

    // Navigation state
    val isLoggedIn = viewModel.isLoggedIn

    Box(modifier = Modifier.fillMaxSize()) {
        if (!isLoggedIn) {
            LoginScreen(viewModel = viewModel)
        } else {
            Row(modifier = Modifier.fillMaxSize()) {
                // Persistent Sidebar Navigation Drawer on Tablet screens
                if (isTablet) {
                    SidebarMenu(
                        viewModel = viewModel,
                        activeScreen = viewModel.currentScreen,
                        isTablet = true
                    )
                    VerticalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                }

                // Main Content Viewport
                Box(modifier = Modifier.weight(1f)) {
                    Scaffold(
                        topBar = {
                            TopBar(
                                viewModel = viewModel,
                                isTablet = isTablet,
                                notificationCount = notificationList.size
                            )
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            AnimatedContent(
                                targetState = viewModel.currentScreen,
                                transitionSpec = {
                                    fadeIn(animationSpec = tween(250)) with fadeOut(animationSpec = tween(200))
                                }
                            ) { screen ->
                                when (screen) {
                                    Screen.Dashboard -> DashboardScreen(
                                        viewModel = viewModel,
                                        patients = patientList,
                                        medicines = medicineList,
                                        members = memberList
                                    )
                                    Screen.Patients -> PatientsScreen(
                                        viewModel = viewModel,
                                        patients = patientList
                                    )
                                    Screen.Medicines -> MedicinesScreen(
                                        viewModel = viewModel,
                                        medicines = medicineList
                                    )
                                    Screen.Members -> MembersScreen(
                                        viewModel = viewModel,
                                        members = memberList
                                    )
                                    Screen.EngagementAnalytics -> EngagementAnalyticsScreen(
                                        viewModel = viewModel,
                                        logs = engagementLogsList
                                    )
                                    else -> {}
                                }
                            }
                        }
                    }
                }
            }
        }

        // --- INTERACTIVE SYSTEM ALERTS OVERLAY (Sliding Banner from Top) ---
        AnimatedVisibility(
            visible = viewModel.activeLiveAlert != null,
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 80.dp)
                .padding(horizontal = 16.dp)
                .zIndex(9999f)
        ) {
            viewModel.activeLiveAlert?.let { alert ->
                LiveAlertBanner(
                    alert = alert,
                    onDismiss = { viewModel.dismissAlert() },
                    onHandle = { viewModel.handleAlert() }
                )
            }
        }

        // --- REAL-TIME CUSTOM TOAST FEEDBACK ---
        AnimatedVisibility(
            visible = viewModel.activeToast != null,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 32.dp)
                .zIndex(10000f)
        ) {
            viewModel.activeToast?.let { toast ->
                ToastCard(toast = toast)
            }
        }
    }
}

// ==================== LOGIN SCREEN ====================
@Composable
fun LoginScreen(viewModel: MainViewModel) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isPasswordVisible by remember { mutableStateOf(false) }

    val infiniteTransition = rememberInfiniteTransition()

    // Animated heart scale
    val heartScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        )
    )

    // Animated hand float
    val handFloatY by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -6f,
        animationSpec = infiniteRepeatable(
            animation = tween(1250, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        )
    )
    val handRotation by infiniteTransition.animateFloat(
        initialValue = -8f,
        targetValue = -4f,
        animationSpec = infiniteRepeatable(
            animation = tween(1250, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        )
    )

    val backgroundGradient = Brush.linearGradient(
        colors = listOf(Slate900, Teal700, Slate950),
        start = Offset(0f, 0f),
        end = Offset(1000f, 1000f)
    )

    Row(modifier = Modifier.fillMaxSize()) {
        // Left Column: Modern Adaptive Login Form
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .weight(1f)
                .background(if (viewModel.isDarkTheme) Slate900 else Color.White)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.Start
            ) {
                // Brand Header Row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 30.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .padding(bottom = 4.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = "Pulsating Heart",
                            tint = Color.Red,
                            modifier = Modifier
                                .size(24.dp)
                                .align(Alignment.TopCenter)
                                .scale(heartScale)
                        )
                        Icon(
                            imageVector = Icons.Default.TouchApp,
                            contentDescription = "Floating Hand",
                            tint = if (viewModel.isDarkTheme) Color.White else Slate900,
                            modifier = Modifier
                                .size(32.dp)
                                .offset(y = handFloatY.dp)
                                .rotate(handRotation)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Ritma Care Link",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (viewModel.isDarkTheme) Color.White else Slate900,
                            fontFamily = FontFamily.SansSerif
                        )
                        Text(
                            text = "Sistem Kesehatan RITMA MTA",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Teal500,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }

                Text(
                    text = "Selamat Datang 👋",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (viewModel.isDarkTheme) Color.White else Slate900
                )
                Text(
                    text = "Masuk ke dashboard admin divisi kesehatan Anda",
                    fontSize = 14.sp,
                    color = if (viewModel.isDarkTheme) Slate400 else Slate600,
                    modifier = Modifier.padding(top = 4.dp, bottom = 24.dp)
                )

                // Username Field
                Text(
                    text = "USERNAME / EMAIL",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (viewModel.isDarkTheme) Slate400 else Slate600,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    placeholder = { Text("Masukkan username", color = Slate500, fontSize = 14.sp) },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = Slate500) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Teal500,
                        unfocusedBorderColor = if (viewModel.isDarkTheme) Slate800 else Slate300,
                        focusedTextColor = if (viewModel.isDarkTheme) Color.White else Slate900,
                        unfocusedTextColor = if (viewModel.isDarkTheme) Color.White else Slate900,
                        focusedContainerColor = if (viewModel.isDarkTheme) Slate850 else Slate100,
                        unfocusedContainerColor = if (viewModel.isDarkTheme) Slate850 else Slate100
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 18.dp)
                )

                // Password Field
                Text(
                    text = "PASSWORD",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (viewModel.isDarkTheme) Slate400 else Slate600,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    placeholder = { Text("Masukkan password", color = Slate500, fontSize = 14.sp) },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = Slate500) },
                    trailingIcon = {
                        IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                            Icon(
                                imageVector = if (isPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = null,
                                tint = Slate500
                            )
                        }
                    },
                    visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Teal500,
                        unfocusedBorderColor = if (viewModel.isDarkTheme) Slate800 else Slate300,
                        focusedTextColor = if (viewModel.isDarkTheme) Color.White else Slate900,
                        unfocusedTextColor = if (viewModel.isDarkTheme) Color.White else Slate900,
                        focusedContainerColor = if (viewModel.isDarkTheme) Slate850 else Slate100,
                        unfocusedContainerColor = if (viewModel.isDarkTheme) Slate850 else Slate100
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 24.dp)
                )

                // Login Button
                Button(
                    onClick = { viewModel.login(username, password) },
                    colors = ButtonDefaults.buttonColors(containerColor = Teal600),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Login, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Masuk Dashboard", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }

                // Quick Autofill for testing
                TextButton(
                    onClick = {
                        username = "admin"
                        password = "ritmacare2026"
                        viewModel.login(username, password)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Text("Demo Cepat (Autofill & Login)", color = if (viewModel.isDarkTheme) Teal300 else Teal700, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(36.dp))
                Text(
                    text = "© 2026 Ritma Care Link. Hak Cipta Dilindungi.",
                    fontSize = 11.sp,
                    color = Slate500,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Right Column: Premium Slate/Teal Gradient Branding Background (on large screens)
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .weight(1.2f)
                .background(backgroundGradient)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                // Large Glassmorphic Logo Container
                Box(
                    modifier = Modifier
                        .size(160.dp)
                        .background(Color.White.copy(alpha = 0.12f), shape = CircleShape)
                        .border(2.dp, Color.White.copy(alpha = 0.2f), shape = CircleShape)
                        .padding(16.dp),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Icon(
                        imageVector = Icons.Default.Favorite,
                        contentDescription = null,
                        tint = Teal400,
                        modifier = Modifier
                            .size(64.dp)
                            .align(Alignment.TopCenter)
                            .scale(heartScale)
                    )
                    Icon(
                        imageVector = Icons.Default.TouchApp,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier
                            .size(76.dp)
                            .offset(y = handFloatY.dp * 1.5f)
                            .rotate(handRotation)
                    )
                }

                Spacer(modifier = Modifier.height(28.dp))
                Text(
                    text = "Ritma Care Link",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    letterSpacing = (-0.5).sp
                )
                Text(
                    text = "Platform manajemen divisi kesehatan RITMA MTA UIN BANDUNG",
                    fontSize = 14.sp,
                    color = Color.White.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(top = 10.dp)
                        .widthIn(max = 420.dp)
                )
            }
        }
    }
}

// ==================== SIDEBAR / DRAWER MENU ====================
@Composable
fun SidebarMenu(
    viewModel: MainViewModel,
    activeScreen: Screen,
    isTablet: Boolean,
    onCloseDrawer: () -> Unit = {}
) {
    val navItems = listOf<Triple<Screen, ImageVector, String>>(
        Triple(Screen.Dashboard, Icons.Default.Dashboard, "Dashboard"),
        Triple(Screen.Patients, Icons.Default.FolderShared, "Data Pasien"),
        Triple(Screen.Medicines, Icons.Default.Medication, "Data Obat"),
        Triple(Screen.Members, Icons.Default.People, "Anggota"),
        Triple(Screen.EngagementAnalytics, Icons.Default.QueryStats, "Engagement")
    )

    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(260.dp)
            .background(if (viewModel.isDarkTheme) Slate900 else Color.White)
    ) {
        // Sidebar Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp)
        ) {
            Box(
                modifier = Modifier.size(42.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = null,
                    tint = Rose500,
                    modifier = Modifier
                        .size(16.dp)
                        .align(Alignment.TopCenter)
                )
                Icon(
                    imageVector = Icons.Default.TouchApp,
                    contentDescription = null,
                    tint = if (viewModel.isDarkTheme) Slate200 else Slate900,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(11.dp))
            Column {
                Text(
                    text = "Ritma Care",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (viewModel.isDarkTheme) Color.White else Slate900
                )
                Text(
                    text = "Link System",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Teal500
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))

        Text(
            text = "MENU UTAMA",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = Slate500,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
        )

        // Menu items
        LazyColumn(modifier = Modifier.weight(1f)) {
            items(navItems) { item: Triple<Screen, ImageVector, String> ->
                val selected = activeScreen == item.first
                val bg = if (selected) Teal600.copy(alpha = 0.15f) else Color.Transparent
                val tc = if (selected) Teal400 else if (viewModel.isDarkTheme) Slate300 else Slate700
                val borderBrush = if (selected) Teal500 else Color.Transparent

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(bg)
                        .clickable {
                            viewModel.navigateTo(item.first)
                            onCloseDrawer()
                        }
                        .drawBehind {
                            if (selected) {
                                drawLine(
                                    color = borderBrush,
                                    start = Offset(0f, 0f),
                                    end = Offset(0f, size.height),
                                    strokeWidth = 3.dp.toPx()
                                )
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = item.second,
                        contentDescription = null,
                        tint = tc,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = item.third,
                        fontSize = 14.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = tc
                    )
                }
            }
        }

        // Sidebar Footer
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Rose500.copy(alpha = 0.1f))
                    .clickable {
                        viewModel.logout()
                        onCloseDrawer()
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                    contentDescription = null,
                    tint = Rose400,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Log Out",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Rose400
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "${viewModel.loggedInUser} · Divisi v1.6",
                fontSize = 11.sp,
                color = Slate500,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

// ==================== HEADER / TOP BAR ====================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopBar(viewModel: MainViewModel, isTablet: Boolean, notificationCount: Int) {
    var showNotifDropdown by remember { mutableStateOf(false) }
    var isDrawerOpen by remember { mutableStateOf(false) }

    val notificationsList by viewModel.notifications.collectAsStateWithLifecycle()

    val screenTitle = when (viewModel.currentScreen) {
        Screen.Dashboard -> "Dashboard Analisis"
        Screen.Patients -> "Registrasi & Rekam Pasien"
        Screen.Medicines -> "Apotek & Inventori Obat"
        Screen.Members -> "Manajemen Anggota Kesehatan"
        Screen.EngagementAnalytics -> "Keterlibatan & Analitik"
        else -> "Ritma Care Link"
    }

    if (isDrawerOpen && !isTablet) {
        Dialog(onDismissRequest = { isDrawerOpen = false }) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(260.dp)
                        .clip(RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp))
                        .align(Alignment.CenterStart)
                ) {
                    SidebarMenu(
                        viewModel = viewModel,
                        activeScreen = viewModel.currentScreen,
                        isTablet = false,
                        onCloseDrawer = { isDrawerOpen = false }
                    )
                }
            }
        }
    }

    TopAppBar(
        title = {
            Column {
                Text(
                    text = screenTitle,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (viewModel.isDarkTheme) Color.White else Slate900
                )
            }
        },
        navigationIcon = {
            if (!isTablet) {
                IconButton(onClick = { isDrawerOpen = true }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.List,
                        contentDescription = "Open Drawer",
                        tint = if (viewModel.isDarkTheme) Slate300 else Slate900
                    )
                }
            }
        },
        actions = {
            // Connectivity simulation dot indicator
            Box(
                modifier = Modifier
                    .padding(end = 8.dp)
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        when (viewModel.syncStatus) {
                            "online" -> Color.Green.copy(alpha = 0.1f)
                            "connecting" -> Color.Cyan.copy(alpha = 0.1f)
                            else -> Color.Yellow.copy(alpha = 0.1f)
                        }
                    )
                    .border(
                        width = 1.dp,
                        color = when (viewModel.syncStatus) {
                            "online" -> Color.Green.copy(alpha = 0.2f)
                            "connecting" -> Color.Cyan.copy(alpha = 0.2f)
                            else -> Color.Yellow.copy(alpha = 0.2f)
                        },
                        shape = RoundedCornerShape(12.dp)
                    )
                    .clickable { viewModel.simulateCloudSync() },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(
                            color = when (viewModel.syncStatus) {
                                "online" -> Color.Green
                                "connecting" -> Color.Cyan
                                else -> Color.Yellow
                            },
                            shape = CircleShape
                        )
                )
            }

            // Dark/Light Theme toggle
            IconButton(
                onClick = { viewModel.isDarkTheme = !viewModel.isDarkTheme },
                modifier = Modifier
                    .padding(end = 8.dp)
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(12.dp))
            ) {
                Icon(
                    imageVector = if (viewModel.isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                    contentDescription = "Toggle Theme",
                    tint = if (viewModel.isDarkTheme) Amber400 else Slate500,
                    modifier = Modifier.size(18.dp)
                )
            }

            // Notification alert center icon with animated red dot
            Box {
                IconButton(
                    onClick = { showNotifDropdown = !showNotifDropdown },
                    modifier = Modifier
                        .padding(end = 12.dp)
                        .size(40.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(12.dp))
                ) {
                    Icon(
                        imageVector = Icons.Default.Notifications,
                        contentDescription = "Notifications",
                        tint = if (viewModel.isDarkTheme) Slate300 else Slate700,
                        modifier = Modifier.size(20.dp)
                    )
                }

                if (notificationCount > 0) {
                    Box(
                        modifier = Modifier
                            .offset(x = (-16).dp, y = 6.dp)
                            .size(10.dp)
                            .background(Color.Red, shape = CircleShape)
                            .border(1.dp, MaterialTheme.colorScheme.background, shape = CircleShape)
                    )
                }

                // Notification Dropdown Drawer Content Overlay
                DropdownMenu(
                    expanded = showNotifDropdown,
                    onDismissRequest = { showNotifDropdown = false },
                    modifier = Modifier
                        .width(320.dp)
                        .background(if (viewModel.isDarkTheme) Slate850 else Color.White)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = Teal500, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Pemberitahuan", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                            TextButton(onClick = { viewModel.clearNotifications() }) {
                                Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Bersihkan", fontSize = 11.sp, color = Teal500)
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f), modifier = Modifier.padding(vertical = 8.dp))

                        if (notificationsList.isEmpty()) {
                            Text(
                                "Tidak ada notifikasi aktivitas baru.",
                                fontSize = 12.sp,
                                color = Slate500,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp)
                            )
                        } else {
                            Box(modifier = Modifier.heightIn(max = 240.dp)) {
                                LazyColumn {
                                    items(notificationsList) { notif ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 6.dp)
                                        ) {
                                            Icon(
                                                imageVector = when (notif.type) {
                                                    "success" -> Icons.Default.CheckCircle
                                                    "error" -> Icons.Default.Error
                                                    "warning" -> Icons.Default.Warning
                                                    else -> Icons.Default.Info
                                                },
                                                contentDescription = null,
                                                tint = when (notif.type) {
                                                    "success" -> Color.Green
                                                    "error" -> Color.Red
                                                    "warning" -> Amber500
                                                    else -> Color.Cyan
                                                },
                                                modifier = Modifier
                                                    .size(18.dp)
                                                    .padding(top = 2.dp)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(notif.message, fontSize = 12.sp, color = if (viewModel.isDarkTheme) Slate200 else Slate800, lineHeight = 16.sp)
                                                Text(notif.time, fontSize = 10.sp, color = Slate500, modifier = Modifier.padding(top = 2.dp))
                                            }
                                        }
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.05f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Small Profile Header Section
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(end = 16.dp)
                    .height(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .background(
                            brush = Brush.linearGradient(listOf(Teal700, Teal500)),
                            shape = RoundedCornerShape(8.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text("A", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(verticalArrangement = Arrangement.Center) {
                    Text("Admin", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text("Administrator", fontSize = 8.sp, color = Slate500)
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = if (viewModel.isDarkTheme) Slate900 else Color.White
        )
    )
}

// ==================== DASHBOARD SCREEN ====================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    viewModel: MainViewModel,
    patients: List<Patient>,
    medicines: List<Medicine>,
    members: List<Member>
) {
    val context = LocalContext.current

    // Metrics calculation
    val patientPutra = patients.count { it.tipe == "Putra" }
    val patientPutri = patients.count { it.tipe == "Putri" }

    val medicinePutra = medicines.count { it.tipe == "Putra" }
    val medicinePutri = medicines.count { it.tipe == "Putri" }

    val activeMembers = members.count { it.status == "Aktif" }

    val lowStockMeds = medicines.filter { it.stok < 10 }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        // Welcome and Core Action controls header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Selamat Datang di Admin Center Ritma Care 🏥",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (viewModel.isDarkTheme) Color.White else Slate900
                )
                Text(
                    text = "Pantau aktivitas rekam medis, inventori obat, dan keanggotaan real-time",
                    fontSize = 12.sp,
                    color = Slate500
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Grid of action buttons exactly like the HTML dashboard controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    // Simulating a dynamic report generation and sharing via text
                    val sdf = SimpleDateFormat("dd MMMM yyyy, HH:mm", Locale.getDefault())
                    val reportText = """
                        === LAPORAN DIVISI KESEHATAN RITMA CARE LINK ===
                        Tanggal Cetak: ${sdf.format(Date())}
                        
                        I. PENANGANAN PASIEN:
                        - Total Pasien Terdaftar: ${patients.size}
                        - Pasien Putra: $patientPutra
                        - Pasien Putri: $patientPutri
                        
                        II. INVENTORI APOTEK OBAT:
                        - Total Katalog Sediaan: ${medicines.size}
                        - Sektor Putra: $medicinePutra
                        - Sektor Putri: $medicinePutri
                        
                        III. REKAPITULASI PIKET ANGGOTA:
                        - Total Anggota Aktif: $activeMembers
                        
                        === Ritma Care Link System - UIN Bandung ===
                    """.trimIndent()
                    val sendIntent = Intent().apply {
                        action = Intent.ACTION_SEND
                        putExtra(Intent.EXTRA_TEXT, reportText)
                        type = "text/plain"
                    }
                    val shareIntent = Intent.createChooser(sendIntent, "Cetak Laporan Bulanan")
                    context.startActivity(shareIntent)
                    viewModel.logEngagement("DB_WRITE", "Mengekspor laporan kesehatan bulanan", 15)
                },
                colors = ButtonDefaults.buttonColors(containerColor = Teal600),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Cetak Laporan", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = { viewModel.simulateCloudSync() },
                border = BorderStroke(1.dp, Slate700),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Teal500),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Sinkronkan", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }

            // Quick import action
            val importLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.GetContent()
            ) { uri: Uri? ->
                uri?.let {
                    try {
                        val inputStream = context.contentResolver.openInputStream(it)
                        val content = inputStream?.bufferedReader()?.use { reader -> reader.readText() } ?: ""
                        viewModel.parseAndImportData(content, it.lastPathSegment ?: "berkas_eksternal")
                    } catch (e: Exception) {
                        viewModel.showToast("Gagal membaca berkas.", "error")
                    }
                }
            }

            OutlinedButton(
                onClick = { importLauncher.launch("*/*") },
                border = BorderStroke(1.dp, Teal500.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Teal500),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Unggah Berkas", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = { viewModel.resetToDefaults() },
                border = BorderStroke(1.dp, Rose500.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Rose400),
                modifier = Modifier.weight(0.8f)
            ) {
                Icon(Icons.Default.SettingsBackupRestore, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Reset", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Real-Time Stats Grid (Double Row)
        LazyVerticalGrid(
            columns = GridCells.Fixed(if (LocalConfiguration.current.screenWidthDp > 600) 3 else 1),
            modifier = Modifier
                .heightIn(max = 300.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                StatCard(
                    title = "Total Pasien",
                    count = patients.size,
                    subtext = "$patientPutra Putra · $patientPutri Putri",
                    icon = Icons.Default.FolderShared,
                    iconTint = Teal500,
                    onClick = { viewModel.navigateTo(Screen.Patients) }
                )
            }
            item {
                StatCard(
                    title = "Katalog Obat Apotek",
                    count = medicines.size,
                    subtext = "$medicinePutra Putra · $medicinePutri Putri",
                    icon = Icons.Default.Medication,
                    iconTint = Indigo400,
                    onClick = { viewModel.navigateTo(Screen.Medicines) }
                )
            }
            item {
                StatCard(
                    title = "Staf Keanggotaan",
                    count = activeMembers,
                    subtext = "Pengurus & Staf Terdaftar",
                    icon = Icons.Default.People,
                    iconTint = Amber500,
                    onClick = { viewModel.navigateTo(Screen.Members) }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Stock alert notification banner
        if (lowStockMeds.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(32.dp))
                    .background(Slate850)
                    .border(1.dp, Slate800, RoundedCornerShape(32.dp))
                    .padding(20.dp)
            ) {
                // Pulse indicator at top right of the notification box
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(Amber500, CircleShape)
                        .align(Alignment.TopEnd)
                )

                Row(verticalAlignment = Alignment.Top) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Amber500.copy(alpha = 0.12f))
                            .border(1.dp, Amber500.copy(alpha = 0.25f), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = Amber500,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(
                            text = "STOK APOTEK MENIPIS",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp,
                            color = Amber500,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "Perhatian: Beberapa sediaan obat memiliki jumlah sisa kurang dari 10 unit. Mohon lakukan pengadaan obat segera.",
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            color = Slate300,
                            modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
                        )
                        // Display badges of low stock meds
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            lowStockMeds.forEach { med ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Slate900)
                                        .border(1.dp, Slate800, RoundedCornerShape(10.dp))
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        "${med.namaObat} (${med.tipe}) · ${med.stok} unit",
                                        fontSize = 11.sp,
                                        color = Amber400,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }

        // --- REAL-TIME CUSTOM CHARTS SECTION ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Chart 1: Patient Distribution by Floor
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (viewModel.isDarkTheme) Slate850 else Color.White)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), RoundedCornerShape(20.dp))
                    .padding(16.dp)
            ) {
                Column {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Text(
                                "Diagram Sebaran Pasien",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = if (viewModel.isDarkTheme) Color.White else Slate900
                            )
                            Text(
                                "Berdasarkan Lantai Kamar (${viewModel.patientGenderTab})",
                                fontSize = 10.sp,
                                color = Slate500
                            )
                        }

                        // Tab filter
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.background)
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
                                .padding(2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (viewModel.patientGenderTab == "Putra") Teal600 else Color.Transparent)
                                    .clickable { viewModel.patientGenderTab = "Putra" }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text("Putra", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = if (viewModel.patientGenderTab == "Putra") Color.White else Slate500)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (viewModel.patientGenderTab == "Putri") Teal600 else Color.Transparent)
                                    .clickable { viewModel.patientGenderTab = "Putri" }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text("Putri", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = if (viewModel.patientGenderTab == "Putri") Color.White else Slate500)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Group patients by floor
                    val genderPatients = patients.filter { it.tipe == viewModel.patientGenderTab }
                    val floorMap = mutableMapOf<String, Int>()
                    genderPatients.forEach { p ->
                        val floor = getPatientFloor(p.noKamar)
                        floorMap[floor] = (floorMap[floor] ?: 0) + 1
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (genderPatients.isEmpty()) {
                            Text("Belum ada data pasien", fontSize = 12.sp, color = Slate500)
                        } else {
                            PieChartDrawing(floorMap)
                        }
                    }
                }
            }

            // Chart 2: Medicine Inventory Quantities Bar Chart
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (viewModel.isDarkTheme) Slate850 else Color.White)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), RoundedCornerShape(20.dp))
                    .padding(16.dp)
            ) {
                Column {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Text(
                                "Diagram Kuantitas Obat",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = if (viewModel.isDarkTheme) Color.White else Slate900
                            )
                            Text(
                                "Sediaan Fisik Stok (${viewModel.medicineGenderTab})",
                                fontSize = 10.sp,
                                color = Slate500
                            )
                        }

                        // Tab filter
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.background)
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
                                .padding(2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (viewModel.medicineGenderTab == "Putra") Indigo500 else Color.Transparent)
                                    .clickable { viewModel.medicineGenderTab = "Putra" }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text("Putra", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = if (viewModel.medicineGenderTab == "Putra") Color.White else Slate500)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (viewModel.medicineGenderTab == "Putri") Indigo500 else Color.Transparent)
                                    .clickable { viewModel.medicineGenderTab = "Putri" }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text("Putri", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = if (viewModel.medicineGenderTab == "Putri") Color.White else Slate500)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    val genderMeds = medicines.filter { it.tipe == viewModel.medicineGenderTab }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (genderMeds.isEmpty()) {
                            Text("Belum ada data obat", fontSize = 12.sp, color = Slate500)
                        } else {
                            BarChartDrawing(genderMeds)
                        }
                    }
                }
            }
        }
    }
}

// Simple floor detector matching HTML logic
fun getPatientFloor(room: String): String {
    val clean = room.trim().lowercase()
    val match = Regex("\\d+").find(clean)
    return if (match != null) {
        val numStr = match.value
        if (numStr.length >= 3) {
            "Lantai ${numStr[0]}"
        } else {
            "Lantai 1"
        }
    } else {
        "Lantai 1"
    }
}

// Custom DrawScope Pie Chart component
@Composable
fun PieChartDrawing(data: Map<String, Int>) {
    val total = data.values.sum().toFloat()
    val slices = data.toList().sortedBy { it.first }
    val colors = listOf(Teal500, Indigo400, Amber500, Rose400, Teal300)

    val animFactor = remember { Animatable(0f) }
    LaunchedEffect(data) {
        animFactor.animateTo(1f, animationSpec = tween(1200, easing = FastOutSlowInEasing))
    }

    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // SVG Pie Drawing
        Canvas(
            modifier = Modifier
                .size(110.dp)
                .weight(1f)
        ) {
            var startAngle = 0f
            slices.forEachIndexed { index, slice ->
                val sweepAngle = (slice.second / total) * 360f
                drawArc(
                    color = colors[index % colors.size],
                    startAngle = startAngle,
                    sweepAngle = sweepAngle * animFactor.value,
                    useCenter = true,
                    size = Size(size.width, size.height)
                )
                startAngle += sweepAngle
            }
        }

        Spacer(modifier = Modifier.width(16.dp))

        // Legenda list
        Column(
            modifier = Modifier.weight(1.2f),
            verticalArrangement = Arrangement.Center
        ) {
            slices.forEachIndexed { index, slice ->
                val pct = ((slice.second / total) * 100).toInt()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(vertical = 2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(colors[index % colors.size], shape = CircleShape)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${slice.first}: ${slice.second} Pa ($pct%)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = Slate500,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

// Custom DrawScope Column / Bar Chart component
@Composable
fun BarChartDrawing(medicines: List<Medicine>) {
    val limitMeds = medicines.take(6)
    val maxStock = limitMeds.maxOfOrNull { it.stok }?.coerceAtLeast(1) ?: 1
    val colors = listOf(Indigo400, Teal500, Amber400, Rose400, Indigo500, Teal300)

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        limitMeds.forEachIndexed { index, med ->
            val stockFraction = med.stok.toFloat() / maxStock.toFloat()
            val animatedHeight = remember { Animatable(0f) }

            LaunchedEffect(med.stok) {
                animatedHeight.animateTo(
                    targetValue = stockFraction,
                    animationSpec = tween(1000, easing = FastOutSlowInEasing)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight(0.8f)
                        .weight(1f),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    // Column Bar
                    Box(
                        modifier = Modifier
                            .width(16.dp)
                            .fillMaxHeight(animatedHeight.value)
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            .background(colors[index % colors.size])
                    )
                }
                Text(
                    text = "${med.stok}",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors[index % colors.size],
                    modifier = Modifier.padding(top = 2.dp)
                )
                Text(
                    text = med.namaObat.split(" ")[0],
                    fontSize = 8.sp,
                    color = Slate500,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 48.dp)
                )
            }
        }
    }
}

@Composable
fun StatCard(
    title: String,
    count: Int,
    subtext: String,
    icon: ImageVector,
    iconTint: Color,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(
            containerColor = Slate850 // #1E2025
        ),
        shape = RoundedCornerShape(28.dp), // modern 3xl rounded corner
        border = BorderStroke(1.dp, Slate800), // thin crisp border (#33353A)
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(iconTint.copy(alpha = 0.12f))
                    .border(1.dp, iconTint.copy(alpha = 0.25f), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title.uppercase(),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Slate500,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "$count",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Slate300 // High contrast text (#E2E2E6)
                )
                Text(
                    text = subtext,
                    fontSize = 11.sp,
                    color = Slate500
                )
            }
        }
    }
}

// ==================== PATIENTS SCREEN ====================
@Composable
fun PatientsScreen(viewModel: MainViewModel, patients: List<Patient>) {
    var nama by remember { mutableStateOf("") }
    var gedung by remember { mutableStateOf("") }
    var kamar by remember { mutableStateOf("") }
    var semester by remember { mutableStateOf("") }
    var obat by remember { mutableStateOf("") }
    var pj by remember { mutableStateOf("") }

    val editingId = viewModel.editingPatientId

    // Populate form if editing
    LaunchedEffect(editingId) {
        if (editingId != null) {
            val p = patients.find { it.id == editingId }
            if (p != null) {
                nama = p.namaLengkap
                gedung = p.gedung
                kamar = p.noKamar
                semester = p.semester
                obat = p.obat
                pj = p.namaPJ
            }
        } else {
            nama = ""
            gedung = ""
            kamar = ""
            semester = ""
            obat = ""
            pj = ""
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Left Column: Entry Form Card
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(24.dp))
                .background(if (viewModel.isDarkTheme) Slate850 else Color.White)
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), RoundedCornerShape(24.dp))
                .padding(20.dp)
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = if (editingId == null) "INPUT PASIEN BARU" else "UBAH DATA PASIEN",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Teal500,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(16.dp))

                // Kategori select button
                Text("Kategori Pasien", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Slate500)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                ) {
                    Button(
                        onClick = { viewModel.patientGenderTab = "Putra" },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (viewModel.patientGenderTab == "Putra") Teal600 else MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Mahasantri Putra", color = if (viewModel.patientGenderTab == "Putra") Color.White else Slate500, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { viewModel.patientGenderTab = "Putri" },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (viewModel.patientGenderTab == "Putri") Teal600 else MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Mahasantri Putri", color = if (viewModel.patientGenderTab == "Putri") Color.White else Slate500, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                FormTextField(label = "Nama Lengkap Pasien", value = nama, onValueChange = { nama = it }, placeholder = "Nama lengkap pasien", icon = Icons.Default.Person)
                FormTextField(label = "Gedung / Asrama", value = gedung, onValueChange = { gedung = it }, placeholder = "Contoh: Gedung A", icon = Icons.Default.Business)
                FormTextField(label = "No Kamar Mahasantri", value = kamar, onValueChange = { kamar = it }, placeholder = "Contoh: Kamar 102", icon = Icons.Default.MeetingRoom)
                FormTextField(label = "Semester", value = semester, onValueChange = { semester = it }, placeholder = "Contoh: Semester 4", icon = Icons.Default.School)
                FormTextField(label = "Obat Yang Dibutuhkan", value = obat, onValueChange = { obat = it }, placeholder = "Contoh: Paracetamol, Vitamin C", icon = Icons.Default.Medication)
                FormTextField(label = "Penanggung Jawab Obat (PJ)", value = pj, onValueChange = { pj = it }, placeholder = "Nama PJ / Apoteker", icon = Icons.Default.AssignmentInd)

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            viewModel.editingPatientId = null
                            nama = ""
                            gedung = ""
                            kamar = ""
                            semester = ""
                            obat = ""
                            pj = ""
                        },
                        border = BorderStroke(1.dp, Slate600),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Batal", color = if (viewModel.isDarkTheme) Color.White else Slate900)
                    }

                    Button(
                        onClick = {
                            if (nama.trim().isEmpty()) {
                                viewModel.showToast("Nama lengkap wajib diisi!", "error")
                            } else {
                                viewModel.savePatient(
                                    id = editingId,
                                    nama = nama,
                                    gedung = gedung,
                                    kamar = kamar,
                                    semester = semester,
                                    obat = obat,
                                    pj = pj,
                                    tipe = viewModel.patientGenderTab
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Teal600),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1.5f)
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Simpan", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Right Column: List & Filter view
        Box(
            modifier = Modifier
                .weight(1.8f)
                .clip(RoundedCornerShape(24.dp))
                .background(if (viewModel.isDarkTheme) Slate850 else Color.White)
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), RoundedCornerShape(24.dp))
                .padding(20.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            "REKAM PASIEN TERDAFTAR",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = if (viewModel.isDarkTheme) Color.White else Slate900
                        )
                        Text(
                            "Gunakan tab untuk melihat Sektor Putra / Putri",
                            fontSize = 11.sp,
                            color = Slate500
                        )
                    }

                    // Search input
                    OutlinedTextField(
                        value = viewModel.patientSearchQuery,
                        onValueChange = {
                            viewModel.patientSearchQuery = it
                            viewModel.logEngagement("SEARCH", "Mencari pasien: $it", 1)
                        },
                        placeholder = { Text("Cari...", fontSize = 11.sp, color = Slate500) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Slate500, modifier = Modifier.size(16.dp)) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Teal500,
                            unfocusedBorderColor = Slate700,
                            focusedTextColor = if (viewModel.isDarkTheme) Color.White else Slate900,
                            unfocusedTextColor = if (viewModel.isDarkTheme) Color.White else Slate900,
                            focusedContainerColor = MaterialTheme.colorScheme.background,
                            unfocusedContainerColor = MaterialTheme.colorScheme.background
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .width(180.dp)
                            .height(44.dp)
                    )
                }

                // Row of category tabs (Putra / Putri)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                        .background(MaterialTheme.colorScheme.background, shape = RoundedCornerShape(10.dp))
                        .padding(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (viewModel.patientGenderTab == "Putra") Teal600.copy(alpha = 0.15f) else Color.Transparent)
                            .border(
                                width = if (viewModel.patientGenderTab == "Putra") 1.dp else 0.dp,
                                color = if (viewModel.patientGenderTab == "Putra") Teal500 else Color.Transparent,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { viewModel.patientGenderTab = "Putra" }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Male, contentDescription = null, tint = if (viewModel.patientGenderTab == "Putra") Teal400 else Slate500, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pasien Putra", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (viewModel.patientGenderTab == "Putra") Teal400 else Slate500)
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (viewModel.patientGenderTab == "Putri") Teal600.copy(alpha = 0.15f) else Color.Transparent)
                            .border(
                                width = if (viewModel.patientGenderTab == "Putri") 1.dp else 0.dp,
                                color = if (viewModel.patientGenderTab == "Putri") Teal500 else Color.Transparent,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { viewModel.patientGenderTab = "Putri" }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Female, contentDescription = null, tint = if (viewModel.patientGenderTab == "Putri") Teal400 else Slate500, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pasien Putri", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (viewModel.patientGenderTab == "Putri") Teal400 else Slate500)
                        }
                    }
                }

                // Patients scrolling list filtered
                val filteredPatients = patients.filter {
                    val matchesTab = it.tipe == viewModel.patientGenderTab
                    val query = viewModel.patientSearchQuery.lowercase()
                    val matchesQuery = it.namaLengkap.lowercase().contains(query) ||
                            it.gedung.lowercase().contains(query) ||
                            it.noKamar.lowercase().contains(query) ||
                            it.noRM.lowercase().contains(query)
                    matchesTab && matchesQuery
                }

                if (filteredPatients.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(imageVector = Icons.Default.Inbox, contentDescription = null, modifier = Modifier.size(48.dp), tint = Slate600)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Belum ada rekam medis terdaftar.", color = Slate500, fontSize = 12.sp)
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        items(filteredPatients) { p ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(if (viewModel.isDarkTheme) Slate850 else Color.White)
                                    .border(1.dp, if (viewModel.isDarkTheme) Slate800 else Slate300, RoundedCornerShape(20.dp))
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Teal500.copy(alpha = 0.15f))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(p.noRM, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Teal400)
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(p.namaLengkap, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                                        Text("${p.gedung} · ${p.noKamar}", fontSize = 11.sp, color = Slate500)
                                    }
                                    Text("Obat: ${p.obat}", fontSize = 11.sp, color = Slate600, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                IconButton(onClick = { viewModel.editingPatientId = p.id }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit", tint = Teal400, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { viewModel.deletePatient(p) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Slate600, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==================== MEDICINES SCREEN ====================
@Composable
fun MedicinesScreen(viewModel: MainViewModel, medicines: List<Medicine>) {
    var kode by remember { mutableStateOf("") }
    var nama by remember { mutableStateOf("") }
    var kategori by remember { mutableStateOf("") }
    var stok by remember { mutableStateOf(0) }
    var exp by remember { mutableStateOf("") }

    val editingId = viewModel.editingMedicineId

    LaunchedEffect(editingId) {
        if (editingId != null) {
            val o = medicines.find { it.id == editingId }
            if (o != null) {
                kode = o.kodeObat
                nama = o.namaObat
                kategori = o.kategori
                stok = o.stok
                exp = if (o.kadaluarsa == "—") "" else o.kadaluarsa
            }
        } else {
            kode = ""
            nama = ""
            kategori = ""
            stok = 0
            exp = ""
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Left Column: Entry Form Card
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(24.dp))
                .background(if (viewModel.isDarkTheme) Slate850 else Color.White)
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), RoundedCornerShape(24.dp))
                .padding(20.dp)
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = "TAMBAH / EDIT OBAT",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Teal500,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(16.dp))

                Text("Kategori Apotek", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Slate500)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                ) {
                    Button(
                        onClick = { viewModel.medicineGenderTab = "Putra" },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (viewModel.medicineGenderTab == "Putra") Indigo500 else MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Apotek Putra", color = if (viewModel.medicineGenderTab == "Putra") Color.White else Slate500, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { viewModel.medicineGenderTab = "Putri" },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (viewModel.medicineGenderTab == "Putri") Indigo500 else MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Apotek Putri", color = if (viewModel.medicineGenderTab == "Putri") Color.White else Slate500, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                FormTextField(label = "Kode Obat", value = kode, onValueChange = { kode = it }, placeholder = "Contoh: OBT-101", icon = Icons.Default.QrCode)
                FormTextField(label = "Nama Obat", value = nama, onValueChange = { nama = it }, placeholder = "Nama sediaan obat", icon = Icons.Default.Medication)
                FormTextField(label = "Kategori Bentuk Sediaan", value = kategori, onValueChange = { kategori = it }, placeholder = "Contoh: Tablet / Kapsul / Sirup", icon = Icons.Default.Category)

                Text("Jumlah Stok", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Slate500, modifier = Modifier.padding(bottom = 6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.background)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.1f), RoundedCornerShape(10.dp))
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { stok = (stok - 1).coerceAtLeast(0) },
                        modifier = Modifier
                            .size(36.dp)
                            .background(Slate800, shape = RoundedCornerShape(8.dp))
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = null, tint = Color.White)
                    }
                    Text(
                        "$stok",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (viewModel.isDarkTheme) Color.White else Slate900
                    )
                    IconButton(
                        onClick = { stok++ },
                        modifier = Modifier
                            .size(36.dp)
                            .background(Teal600, shape = RoundedCornerShape(8.dp))
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = Color.White)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                FormTextField(label = "Tanggal Kadaluarsa", value = exp, onValueChange = { exp = it }, placeholder = "YYYY-MM-DD", icon = Icons.Default.CalendarMonth)

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            viewModel.editingMedicineId = null
                            kode = ""
                            nama = ""
                            kategori = ""
                            stok = 0
                            exp = ""
                        },
                        border = BorderStroke(1.dp, Slate600),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Batal", color = if (viewModel.isDarkTheme) Color.White else Slate900)
                    }

                    Button(
                        onClick = {
                            if (kode.trim().isEmpty() || nama.trim().isEmpty()) {
                                viewModel.showToast("Kode dan nama obat wajib diisi!", "error")
                            } else {
                                viewModel.saveMedicine(
                                    id = editingId,
                                    kode = kode,
                                    nama = nama,
                                    kategori = kategori,
                                    stok = stok,
                                    kadaluarsa = exp,
                                    tipe = viewModel.medicineGenderTab
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Teal600),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1.5f)
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Simpan Obat", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Right Column: List & Filter view
        Box(
            modifier = Modifier
                .weight(1.8f)
                .clip(RoundedCornerShape(24.dp))
                .background(if (viewModel.isDarkTheme) Slate850 else Color.White)
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), RoundedCornerShape(24.dp))
                .padding(20.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            "PERSEDIAAN OBAT REAL-TIME",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = if (viewModel.isDarkTheme) Color.White else Slate900
                        )
                        Text(
                            "Atur stok langsung menggunakan tombol aksi cepat",
                            fontSize = 11.sp,
                            color = Slate500
                        )
                    }

                    // Search input
                    OutlinedTextField(
                        value = viewModel.medicineSearchQuery,
                        onValueChange = {
                            viewModel.medicineSearchQuery = it
                            viewModel.logEngagement("SEARCH", "Mencari obat: $it", 1)
                        },
                        placeholder = { Text("Cari...", fontSize = 11.sp, color = Slate500) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Slate500, modifier = Modifier.size(16.dp)) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Teal500,
                            unfocusedBorderColor = Slate700,
                            focusedTextColor = if (viewModel.isDarkTheme) Color.White else Slate900,
                            unfocusedTextColor = if (viewModel.isDarkTheme) Color.White else Slate900,
                            focusedContainerColor = MaterialTheme.colorScheme.background,
                            unfocusedContainerColor = MaterialTheme.colorScheme.background
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .width(180.dp)
                            .height(44.dp)
                    )
                }

                // Row of category tabs (Putra / Putri)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                        .background(MaterialTheme.colorScheme.background, shape = RoundedCornerShape(10.dp))
                        .padding(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (viewModel.medicineGenderTab == "Putra") Indigo400.copy(alpha = 0.15f) else Color.Transparent)
                            .border(
                                width = if (viewModel.medicineGenderTab == "Putra") 1.dp else 0.dp,
                                color = if (viewModel.medicineGenderTab == "Putra") Indigo400 else Color.Transparent,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { viewModel.medicineGenderTab = "Putra" }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Male, contentDescription = null, tint = if (viewModel.medicineGenderTab == "Putra") Indigo400 else Slate500, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Apotek Putra", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (viewModel.medicineGenderTab == "Putra") Indigo400 else Slate500)
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (viewModel.medicineGenderTab == "Putri") Indigo400.copy(alpha = 0.15f) else Color.Transparent)
                            .border(
                                width = if (viewModel.medicineGenderTab == "Putri") 1.dp else 0.dp,
                                color = if (viewModel.medicineGenderTab == "Putri") Indigo400 else Color.Transparent,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { viewModel.medicineGenderTab = "Putri" }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Female, contentDescription = null, tint = if (viewModel.medicineGenderTab == "Putri") Indigo400 else Slate500, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Apotek Putri", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (viewModel.medicineGenderTab == "Putri") Indigo400 else Slate500)
                        }
                    }
                }

                // Medicines scrolling list filtered
                val filteredMedicines = medicines.filter {
                    val matchesTab = it.tipe == viewModel.medicineGenderTab
                    val query = viewModel.medicineSearchQuery.lowercase()
                    val matchesQuery = it.namaObat.lowercase().contains(query) ||
                            it.kodeObat.lowercase().contains(query)
                    matchesTab && matchesQuery
                }

                val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

                if (filteredMedicines.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(imageVector = Icons.Default.Inbox, contentDescription = null, modifier = Modifier.size(48.dp), tint = Slate600)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Belum ada data obat terdaftar.", color = Slate500, fontSize = 12.sp)
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        items(filteredMedicines) { o ->
                            val isExpired = o.kadaluarsa != "—" && o.kadaluarsa < todayStr
                            val isLow = o.stok < 10

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(if (isExpired) Rose500.copy(alpha = 0.05f) else (if (viewModel.isDarkTheme) Slate850 else Color.White))
                                    .border(1.dp, if (isExpired) Rose500.copy(alpha = 0.2f) else (if (viewModel.isDarkTheme) Slate800 else Slate300), RoundedCornerShape(20.dp))
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Indigo500.copy(alpha = 0.15f))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(o.kodeObat, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Indigo400)
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(o.namaObat, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                                        Text(o.kategori, fontSize = 11.sp, color = Slate500)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        if (isExpired) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(Color.Red.copy(alpha = 0.15f))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text("EXPIRED", fontSize = 8.sp, color = Color.Red, fontWeight = FontWeight.Bold)
                                            }
                                        } else {
                                            Text("Exp: ${o.kadaluarsa}", fontSize = 11.sp, color = Slate600)
                                        }
                                    }
                                }

                                // Interactive Quick +/- Stock adjusters
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    IconButton(
                                        onClick = { viewModel.adjustStock(o, -1) },
                                        modifier = Modifier
                                            .size(28.dp)
                                            .background(Slate800, shape = RoundedCornerShape(6.dp))
                                    ) {
                                        Icon(Icons.Default.Remove, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                    }

                                    Text(
                                        "${o.stok}",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isLow) Color.Red else Color.Green,
                                        modifier = Modifier.width(24.dp),
                                        textAlign = TextAlign.Center
                                    )

                                    IconButton(
                                        onClick = { viewModel.adjustStock(o, 1) },
                                        modifier = Modifier
                                            .size(28.dp)
                                            .background(Teal600, shape = RoundedCornerShape(6.dp))
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                    }
                                }

                                Spacer(modifier = Modifier.width(8.dp))
                                IconButton(onClick = { viewModel.editingMedicineId = o.id }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit", tint = Slate600, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { viewModel.deleteMedicine(o) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Slate600, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==================== MEMBERS SCREEN ====================
@Composable
fun MembersScreen(viewModel: MainViewModel, members: List<Member>) {
    var showAddDialog by remember { mutableStateOf(false) }

    var mId by remember { mutableStateOf<String?>(null) }
    var nama by remember { mutableStateOf("") }
    var jabatan by remember { mutableStateOf("") }
    var departemen by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var telepon by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Aktif") }

    val editId = viewModel.editingMemberId

    LaunchedEffect(editId) {
        if (editId != null) {
            val a = members.find { it.id == editId }
            if (a != null) {
                mId = a.id
                nama = a.nama
                jabatan = a.jabatan
                departemen = a.departemen
                email = a.email
                telepon = a.telepon
                status = a.status
                showAddDialog = true
            }
        } else {
            mId = null
            nama = ""
            jabatan = ""
            departemen = ""
            email = ""
            telepon = ""
            status = "Aktif"
        }
    }

    if (showAddDialog) {
        Dialog(onDismissRequest = {
            showAddDialog = false
            viewModel.editingMemberId = null
        }) {
            Card(
                colors = CardDefaults.cardColors(containerColor = if (viewModel.isDarkTheme) Slate850 else Color.White),
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(1.dp, if (viewModel.isDarkTheme) Slate800 else Slate300),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .padding(24.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = if (mId == null) "TAMBAH ANGGOTA BARU" else "EDIT DATA ANGGOTA",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Teal500
                    )
                    Text("Isi seluruh informasi anggota secara akurat", fontSize = 11.sp, color = Slate500, modifier = Modifier.padding(top = 2.dp, bottom = 16.dp))

                    FormTextField(label = "Nama Lengkap", value = nama, onValueChange = { nama = it }, placeholder = "Nama lengkap anggota", icon = Icons.Default.Person)
                    FormTextField(label = "Jabatan / Peran", value = jabatan, onValueChange = { jabatan = it }, placeholder = "Contoh: Perawat Jaga / Apoteker", icon = Icons.Default.Work)
                    FormTextField(label = "Departemen", value = departemen, onValueChange = { departemen = it }, placeholder = "Contoh: Farmasi / IGD / Poli Umum", icon = Icons.Default.LocalHospital)
                    FormTextField(label = "Email", value = email, onValueChange = { email = it }, placeholder = "email@klinik.com", icon = Icons.Default.Mail)
                    FormTextField(label = "Telepon", value = telepon, onValueChange = { telepon = it }, placeholder = "08xxxxxxxxxx", icon = Icons.Default.Phone)

                    Text("Status Anggota", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Slate500, modifier = Modifier.padding(bottom = 6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { status = "Aktif" }
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            RadioButton(selected = status == "Aktif", onClick = { status = "Aktif" }, colors = RadioButtonDefaults.colors(selectedColor = Teal500))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Aktif", fontSize = 13.sp, color = if (viewModel.isDarkTheme) Color.White else Slate900)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { status = "Non-aktif" }
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            RadioButton(selected = status == "Non-aktif", onClick = { status = "Non-aktif" }, colors = RadioButtonDefaults.colors(selectedColor = Teal500))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Non-aktif", fontSize = 13.sp, color = if (viewModel.isDarkTheme) Color.White else Slate900)
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = {
                            showAddDialog = false
                            viewModel.editingMemberId = null
                        }) {
                            Text("Batal", color = Slate500)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Button(
                            onClick = {
                                if (nama.trim().isEmpty()) {
                                    viewModel.showToast("Nama anggota wajib diisi!", "error")
                                } else {
                                    viewModel.saveMember(
                                        id = mId,
                                        nama = nama,
                                        jabatan = jabatan,
                                        departemen = departemen,
                                        email = email,
                                        telepon = telepon,
                                        status = status
                                    )
                                    showAddDialog = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Teal600),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Simpan", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    "Registrasi & Tim Kesehatan",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (viewModel.isDarkTheme) Color.White else Slate900
                )
                Text(
                    "Kelola pengurus, apoteker, dan staf piket divisi",
                    fontSize = 12.sp,
                    color = Slate500
                )
            }

            Button(
                onClick = { showAddDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = Teal600),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Tambah Anggota", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Search bar & count indicator
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(if (viewModel.isDarkTheme) Slate850 else Color.White)
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), RoundedCornerShape(16.dp))
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = viewModel.memberSearchQuery,
                onValueChange = {
                    viewModel.memberSearchQuery = it
                    viewModel.logEngagement("SEARCH", "Mencari anggota: $it", 1)
                },
                placeholder = { Text("Cari nama, jabatan, departemen...", fontSize = 13.sp, color = Slate500) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Slate500) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Teal500,
                    unfocusedBorderColor = Slate700,
                    focusedTextColor = if (viewModel.isDarkTheme) Color.White else Slate900,
                    unfocusedTextColor = if (viewModel.isDarkTheme) Color.White else Slate900,
                    focusedContainerColor = MaterialTheme.colorScheme.background,
                    unfocusedContainerColor = MaterialTheme.colorScheme.background
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            )

            Spacer(modifier = Modifier.width(16.dp))

            Text(
                "Menampilkan ${members.size} anggota",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Slate500
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Grid List of health members
        val filteredMembers = members.filter {
            val query = viewModel.memberSearchQuery.lowercase()
            it.nama.lowercase().contains(query) ||
                    it.jabatan.lowercase().contains(query) ||
                    it.departemen.lowercase().contains(query)
        }

        if (filteredMembers.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(imageVector = Icons.Default.Group, contentDescription = null, modifier = Modifier.size(48.dp), tint = Slate600)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Belum ada data anggota terdaftar.", color = Slate500, fontSize = 12.sp)
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(if (LocalConfiguration.current.screenWidthDp > 600) 2 else 1),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(filteredMembers) { m ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = if (viewModel.isDarkTheme) Slate850 else Color.White),
                        border = BorderStroke(1.dp, if (viewModel.isDarkTheme) Slate800 else Slate300),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Avatar initials
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        brush = Brush.linearGradient(listOf(Teal600, Teal400))
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = m.nama.take(2).uppercase(),
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Spacer(modifier = Modifier.width(16.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(m.nama, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(m.jabatan, fontSize = 11.sp, color = Slate500)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(top = 4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Indigo500.copy(alpha = 0.1f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(m.departemen, fontSize = 9.sp, color = Indigo400, fontWeight = FontWeight.Bold)
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                if (m.status == "Aktif") Color.Green.copy(alpha = 0.1f) else Color.Red.copy(alpha = 0.1f)
                                            )
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = m.status,
                                            fontSize = 9.sp,
                                            color = if (m.status == "Aktif") Color.Green else Color.Red,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            // Actions
                            Row {
                                IconButton(onClick = { viewModel.editingMemberId = m.id }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit", tint = Teal400, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { viewModel.deleteMember(m) }) {
                                    Icon(Icons.Default.PersonRemove, contentDescription = "Remove", tint = Slate600, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==================== REAL-TIME USER ENGAGEMENT ANALYTICS SCREEN ====================
@Composable
fun EngagementAnalyticsScreen(viewModel: MainViewModel, logs: List<EngagementLog>) {
    val totalActions = logs.size
    val activeSessionTime = viewModel.sessionSeconds

    // Progression Level logic based on score
    val score = viewModel.engagementScore
    val rankTitle = when {
        score > 200 -> "Komandan Ritma Care"
        score > 100 -> "Kapten Apotek"
        score > 40 -> "Sersan Medis"
        else -> "Kadet Medis"
    }
    val progressFraction = (score.toFloat() / 250f).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    "Dashboard Analitik Keterlibatan Pengguna",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (viewModel.isDarkTheme) Color.White else Slate900
                )
                Text(
                    "Pantau performa interaksi, durasi sesi, dan penyelesaian misi darurat",
                    fontSize = 12.sp,
                    color = Slate500
                )
            }

            // Quick live simulator button (engagement generator!)
            Button(
                onClick = {
                    viewModel.startLiveAlertSimulation()
                    viewModel.showToast("Memicu Kejadian Darurat Baru...", "info")
                    viewModel.logEngagement("ALERT_RESOLVED", "Memicu simulasi alert darurat manual", 5)
                },
                colors = ButtonDefaults.buttonColors(containerColor = Indigo500),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.FlashOn, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Simulasikan Kejadian Darurat", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Core Real-Time Performance stats row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Stats Panel: Engagement Metrics Card
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (viewModel.isDarkTheme) Slate850 else Color.White)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), RoundedCornerShape(20.dp))
                    .padding(20.dp)
            ) {
                Column {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Text("RANK KETERLIBATAN", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Slate500)
                            Text(rankTitle, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Teal400)
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Teal500.copy(alpha = 0.15f))
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("Skor: $score", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Teal400)
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Progress bar
                    LinearProgressIndicator(
                        progress = progressFraction,
                        color = Teal500,
                        trackColor = Slate800,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Progres ke level berikutnya: ${ (progressFraction * 100).toInt() }%", fontSize = 11.sp, color = Slate500)

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("WAKTU AKTIF SESI", fontSize = 10.sp, color = Slate500, fontWeight = FontWeight.Bold)
                            Text(
                                text = String.format("%02d:%02d", activeSessionTime / 60, activeSessionTime % 60),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (viewModel.isDarkTheme) Color.White else Slate900
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("TOTAL INTERAKSI", fontSize = 10.sp, color = Slate500, fontWeight = FontWeight.Bold)
                            Text("$totalActions", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = if (viewModel.isDarkTheme) Color.White else Slate900)
                        }
                    }
                }
            }

            // Stats Panel: Distribution Chart
            Box(
                modifier = Modifier
                    .weight(1.2f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (viewModel.isDarkTheme) Slate850 else Color.White)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), RoundedCornerShape(20.dp))
                    .padding(16.dp)
            ) {
                Column {
                    Text("AKTIVITAS BERDASARKAN EVENT TYPE", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(12.dp))

                    val typesMap = logs.groupBy { it.eventType }.mapValues { it.value.size }
                    if (typesMap.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Belum ada logs aktivitas.", fontSize = 11.sp, color = Slate500)
                        }
                    } else {
                        LazyColumn(modifier = Modifier.height(100.dp)) {
                            items(typesMap.toList()) { entry ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(entry.first, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Slate300)
                                    Text("${entry.second} kali", fontSize = 11.sp, color = Slate500)
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Scrolling Live Terminal Logs
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(20.dp))
                .background(Slate950)
                .border(1.dp, Slate800, RoundedCornerShape(20.dp))
                .padding(16.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "LIVE REAL-TIME TERMINAL INTERAKSI",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Teal500
                    )
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(Color.Green, shape = CircleShape)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (logs.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Mulai jelajahi sistem untuk streaming log interaksi di sini...", color = Slate600, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(logs) { log ->
                            val sdf = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                            val timeStr = sdf.format(Date(log.timestamp))

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = "[$timeStr] ",
                                    color = Slate600,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(
                                            when (log.eventType) {
                                                "DB_WRITE" -> Teal700
                                                "TAB_SWITCH" -> Slate800
                                                "ALERT_RESOLVED" -> Indigo500
                                                else -> Slate700
                                            }
                                        )
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = log.eventType,
                                        color = Color.White,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = log.description,
                                    color = Slate300,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "+${log.scoreWeight} XP",
                                    color = Color.Green,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==================== CORE FORM FIELDS ====================
@Composable
fun FormTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    icon: ImageVector
) {
    Text(
        text = label.uppercase(),
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        color = Slate500,
        modifier = Modifier.padding(bottom = 6.dp)
    )
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, fontSize = 13.sp, color = Slate500) },
        leadingIcon = { Icon(icon, contentDescription = null, tint = Slate500, modifier = Modifier.size(18.dp)) },
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Teal500,
            unfocusedBorderColor = Slate700,
            focusedTextColor = if (isSystemInDarkTheme()) Color.White else Slate900,
            unfocusedTextColor = if (isSystemInDarkTheme()) Color.White else Slate900,
            focusedContainerColor = MaterialTheme.colorScheme.background,
            unfocusedContainerColor = MaterialTheme.colorScheme.background
        ),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
    )
}

// ==================== INTERACTIVE ALERTS BANNER ====================
@Composable
fun LiveAlertBanner(alert: LiveAlert, onDismiss: () -> Unit, onHandle: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = when (alert.type) {
                "danger" -> Rose600
                "warning" -> Amber600
                else -> Indigo500
            }
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = when (alert.type) {
                        "danger" -> Icons.Default.Dangerous
                        "warning" -> Icons.Default.Warning
                        else -> Icons.Default.Info
                    },
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = alert.message,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 18.sp,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Tolak", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onHandle,
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.TaskAlt, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Tindak Lanjut", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// ==================== TOAST COMPONENT ====================
@Composable
fun ToastCard(toast: ToastMessage) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = when (toast.type) {
                "success" -> Teal600
                "error" -> Color.Red
                "warning" -> Amber600
                else -> Indigo500
            }
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .padding(horizontal = 24.dp)
            .widthIn(max = 320.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = when (toast.type) {
                    "success" -> Icons.Default.CheckCircle
                    "error" -> Icons.Default.Error
                    "warning" -> Icons.Default.Warning
                    else -> Icons.Default.Info
                },
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = toast.message,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FlowRow(
    modifier: Modifier = Modifier,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable FlowRowScope.() -> Unit
) {
    androidx.compose.foundation.layout.FlowRow(
        modifier = modifier,
        horizontalArrangement = horizontalArrangement,
        verticalArrangement = verticalArrangement,
        content = content
    )
}
