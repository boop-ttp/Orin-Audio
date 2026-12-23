package com.orin.hires

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orin.hires.data.OrinRepository
import com.orin.hires.data.OrinTab
import com.orin.hires.data.SystemSubPage
import com.orin.hires.data.ThemeMode
import com.orin.hires.ui.glass.FloatingMiniControlBar
import com.orin.hires.ui.glass.LiquidBackdropState
import com.orin.hires.ui.glass.LiquidFloatingDock
import com.orin.hires.ui.glass.LiquidGlassSurface
import com.orin.hires.ui.glass.LocalLiquidBackdrop
import com.orin.hires.ui.glass.recordLiquidBackdrop
import com.orin.hires.ui.screens.EffectsScreen
import com.orin.hires.ui.screens.EqScreen
import com.orin.hires.ui.screens.OverviewScreen
import com.orin.hires.ui.screens.PresetsScreen
import com.orin.hires.ui.screens.SystemScreen
import com.orin.hires.ui.theme.OrinHiResTheme
import com.orin.hires.ui.theme.OrinTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = (application as OrinApp).repository

        setContent {
            val state by repository.state.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val effectiveDark = when (state.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            LaunchedEffect(effectiveDark) {
                val style = if (effectiveDark) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            OrinHiResTheme(themeMode = state.themeMode) {
                OrinRootApp(repository = repository)
            }
        }
    }
}

private fun requiredBlePermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
    } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }

@Composable
private fun OrinRootApp(repository: OrinRepository) {
    val context = LocalContext.current
    val state by repository.state.collectAsStateWithLifecycle()
    val colors = OrinTheme.colors

    var openScannerFlag by remember { mutableStateOf(false) }

    val blePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result.values.all { it }
        repository.setPermissionsGranted(granted)
        if (!granted) {
            repository.showToast("Vui lòng cấp quyền Bluetooth để kết nối mạch S3")
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) repository.exportPresetsJson(uri)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) repository.importPresetsJson(uri)
    }

    val otaFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) repository.uploadOtaFirmware(uri)
    }

    LaunchedEffect(Unit) {
        val perms = requiredBlePermissions()
        val hasAll = perms.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        repository.setPermissionsGranted(hasAll)
        if (!hasAll) {
            blePermissionLauncher.launch(perms)
        }
    }

    val backdropLayer = rememberGraphicsLayer()
    val backdropState = remember(backdropLayer) {
        LiquidBackdropState(
            layer = backdropLayer,
            rootOffset = mutableStateOf(Offset.Zero),
            size = mutableStateOf(IntSize.Zero)
        )
    }

    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val hideDockForSubPage = state.currentTab == OrinTab.SYSTEM && state.systemSubPage != SystemSubPage.MAIN
    val contentBottomPad = if (hideDockForSubPage) navBottom + 28.dp else navBottom + 162.dp

    CompositionLocalProvider(LocalLiquidBackdrop provides backdropState) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Recorded scrolling backdrop root (no recursion with sibling glass overlays)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.background)
                    .recordLiquidBackdrop(backdropState)
            ) {
                // Restrained neutral ambient shading so glass refraction catches real luminance shifts
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(colors.backgroundGlowA, Color.Transparent),
                            center = Offset(size.width * 0.16f, size.height * 0.14f),
                            radius = size.width * 0.85f
                        ),
                        radius = size.width * 0.85f,
                        center = Offset(size.width * 0.16f, size.height * 0.14f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(colors.backgroundGlowB, Color.Transparent),
                            center = Offset(size.width * 0.88f, size.height * 0.78f),
                            radius = size.width * 0.78f
                        ),
                        radius = size.width * 0.78f,
                        center = Offset(size.width * 0.88f, size.height * 0.78f)
                    )
                }

                Crossfade(targetState = state.currentTab, label = "tabSwitch") { tab ->
                    when (tab) {
                        OrinTab.OVERVIEW -> OverviewScreen(
                            state = state,
                            bottomPadding = contentBottomPad,
                            onToggleRaw = repository::setRawMode,
                            onToggleHpf = { on -> repository.updateHpf(on, state.effects.hpfFreqHz, state.effects.hpfSlopeDb, true) },
                            onToggleLoudness = { on -> repository.updateLoudness(on, state.effects.loudnessPct, true) },
                            onToggleWidener = { on -> repository.updateWidener(on, state.effects.widenerPct, true) },
                            onToggleReverb = { on -> repository.updateReverb(on, state.effects.reverbPct, true) },
                            onToggleLimiter = { on -> repository.updateLimiter(on, state.effects.limiterCeilingDb, true) },
                            onMediaControl = repository::mediaControl,
                            onLoadPreset = repository::loadPreset,
                            onOpenTab = repository::selectTab,
                            onOpenSystemConnect = {
                                openScannerFlag = true
                                repository.selectTab(OrinTab.SYSTEM)
                            }
                        )
                        OrinTab.EQ -> EqScreen(
                            state = state,
                            bottomPadding = contentBottomPad,
                            onSelectBand = repository::selectBand,
                            onUpdateBand = repository::updateEqBand,
                            onResetBand = repository::resetEqBand,
                            onUpdateTestEq = repository::updateTestEq,
                            onApplyTestEq = repository::applyTestEqToNearestBand,
                            onToggleRaw = repository::setRawMode
                        )
                        OrinTab.EFFECTS -> EffectsScreen(
                            state = state,
                            bottomPadding = contentBottomPad,
                            onUpdateHpf = repository::updateHpf,
                            onUpdateLoudness = repository::updateLoudness,
                            onUpdateWidener = repository::updateWidener,
                            onUpdateReverb = repository::updateReverb,
                            onUpdateLimiter = repository::updateLimiter
                        )
                        OrinTab.PRESETS -> PresetsScreen(
                            state = state,
                            bottomPadding = contentBottomPad,
                            onLoadPreset = repository::loadPreset,
                            onSaveNew = repository::saveCurrentAsPreset,
                            onRename = repository::renamePreset,
                            onDelete = repository::deletePreset,
                            onExportBackup = { exportLauncher.launch("orin-audio-presets.json") },
                            onImportBackup = { importLauncher.launch(arrayOf("application/json", "text/plain")) }
                        )
                        OrinTab.SYSTEM -> SystemScreen(
                            state = state,
                            bottomPadding = contentBottomPad,
                            openScannerOnEntry = openScannerFlag,
                            onConsumeOpenScanner = { openScannerFlag = false },
                            onOpenSubPage = repository::openSystemSubPage,
                            onSetThemeMode = repository::setThemeMode,
                            onRequestPermissions = { blePermissionLauncher.launch(requiredBlePermissions()) },
                            onStartScan = repository::startScan,
                            onStopScan = repository::stopScan,
                            onConnectTo = repository::connectTo,
                            onDisconnect = repository::disconnectBle,
                            onForgetSaved = repository::forgetSavedDevice,
                            onSyncAll = repository::requestSyncAll,
                            onRenameAudioBt = repository::renameAudioBt,
                            onRenameBleCtrl = repository::renameBleCtrl,
                            onSetOtaEndpoint = repository::setOtaEndpoint,
                            onEnterOtaMode = repository::enterOtaMode,
                            onPickOtaBinary = { otaFileLauncher.launch(arrayOf("application/octet-stream", "*/*")) },
                            onResetFactory = repository::resetFactory,
                            onToggleDemo = repository::setDemoMode
                        )
                    }
                }
            }

            // Floating Liquid Glass Chrome (Mini Control Bar + 5 Icon-Only Dock)
            AnimatedVisibility(
                visible = !hideDockForSubPage,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 16.dp, end = 16.dp, bottom = navBottom + 10.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    FloatingMiniControlBar(
                        state = state,
                        onPlayPause = { repository.mediaControl(com.orin.hires.core.protocol.OrinProtocol.MEDIA_PLAY_PAUSE) },
                        onNext = { repository.mediaControl(com.orin.hires.core.protocol.OrinProtocol.MEDIA_NEXT) },
                        onTapBar = {
                            if (state.isConnectedOrDemo) repository.selectTab(OrinTab.OVERVIEW)
                            else {
                                openScannerFlag = true
                                repository.selectTab(OrinTab.SYSTEM)
                            }
                        }
                    )
                    Spacer(Modifier.height(10.dp))
                    LiquidFloatingDock(
                        selectedTab = state.currentTab,
                        onSelectTab = repository::selectTab
                    )
                }
            }

            // Transient Liquid Glass Toast Banner
            AnimatedVisibility(
                visible = state.toastMessage != null,
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = topInset + 10.dp, start = 24.dp, end = 24.dp)
            ) {
                LiquidGlassSurface(
                    cornerRadius = 20.dp,
                    tint = colors.surfaceElevated,
                    blurRadius = 20.dp,
                    refraction = 8.dp,
                    elevation = 10.dp,
                    modifier = Modifier.clickable { repository.dismissToast() }
                ) {
                    Text(
                        text = state.toastMessage.orEmpty(),
                        color = colors.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}
