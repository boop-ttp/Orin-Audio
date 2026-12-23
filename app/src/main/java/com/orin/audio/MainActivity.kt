package com.orin.audio

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.util.Locale
import kotlin.math.roundToInt

private const val LIQUID_GLASS_AGSL = """
uniform shader content;
uniform float2 size;
uniform float cornerRadius;
half4 main(float2 fragCoord) {
    float2 center = size * 0.5;
    float2 d = abs(fragCoord - center) - (center - float2(cornerRadius));
    float sdf = length(max(d, 0.0)) + min(max(d.x, d.y), 0.0) - cornerRadius;
    float edge = clamp(1.0 + sdf / 18.0, 0.0, 1.0);
    float2 dir = normalize(fragCoord - center + float2(0.0001));
    float2 offset = dir * edge * edge * 3.0;
    half4 col = content.eval(clamp(fragCoord - offset, float2(0.0), size));
    float rim = smoothstep(-2.0, 0.0, sdf) * (1.0 - smoothstep(0.0, 1.5, sdf));
    col.rgb += half3(0.20 * rim);
    return col;
}
"""

data class EqBand(
    val hz: Float,
    val q: Float,
    val gainDb: Float
)

private val DEFAULT_30_HZ = floatArrayOf(
    20f, 25f, 31.5f, 40f, 50f, 63f, 80f, 100f, 125f, 160f,
    200f, 250f, 315f, 400f, 500f, 630f, 800f, 1000f, 1250f, 1600f,
    2000f, 2500f, 3150f, 4000f, 5000f, 6300f, 8000f, 10000f, 12500f, 16000f
)

private fun formatHz(hz: Float): String {
    return if (hz >= 1000f) {
        val k = hz / 1000f
        if (k % 1f == 0f) "${k.toInt()}k" else String.format(Locale.US, "%.1fk", k)
    } else {
        hz.roundToInt().toString()
    }
}

class MainActivity : ComponentActivity() {
    private lateinit var bleManager: OrinBleManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        bleManager = OrinBleManager(applicationContext)

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Color(0xFF090C12),
                    surface = Color(0xFF111722),
                    primary = Color(0xFF8AB4F8),
                    onPrimary = Color(0xFF08101C),
                    onSurface = Color(0xFFEAF0F7)
                )
            ) {
                OrinAppScreen(bleManager = bleManager)
            }
        }
    }

    override fun onDestroy() {
        bleManager.disconnect()
        super.onDestroy()
    }
}

@Composable
private fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val density = LocalDensity.current
    val cornerPx = with(density) { cornerRadius.toPx() }
    var cardSize by remember { mutableStateOf(IntSize.Zero) }

    val glassModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        cardSize.width > 2 && cardSize.height > 2
    ) {
        val shader = remember(cardSize, cornerPx) {
            RuntimeShader(LIQUID_GLASS_AGSL).apply {
                setFloatUniform("size", cardSize.width.toFloat(), cardSize.height.toFloat())
                setFloatUniform("cornerRadius", cornerPx)
            }
        }
        Modifier.graphicsLayer {
            this.shape = shape
            clip = true
            renderEffect = AndroidRenderEffect
                .createRuntimeShaderEffect(shader, "content")
                .asComposeRenderEffect()
        }
    } else {
        Modifier.clip(shape)
    }

    Box(
        modifier = modifier
            .onSizeChanged { cardSize = it }
            .then(glassModifier)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.08f),
                        Color.White.copy(alpha = 0.03f)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.24f),
                        Color.White.copy(alpha = 0.05f)
                    )
                ),
                shape = shape
            )
            .padding(14.dp)
    ) {
        content()
    }
}

@Composable
private fun OrinPillButton(
    label: String,
    active: Boolean = false,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bg = when {
        !enabled -> Color.White.copy(alpha = 0.03f)
        active -> Color(0xFF8AB4F8).copy(alpha = 0.25f)
        else -> Color.White.copy(alpha = 0.08f)
    }
    val borderColor = when {
        !enabled -> Color.White.copy(alpha = 0.06f)
        active -> Color(0xFF8AB4F8).copy(alpha = 0.65f)
        else -> Color.White.copy(alpha = 0.16f)
    }
    val txtColor = when {
        !enabled -> Color(0xFF6B778C)
        active -> Color(0xFFEAF3FF)
        else -> Color(0xFFD5DFEE)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            color = txtColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun EqCurveDisplay(bands: List<EqBand>, selectedIndex: Int) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF070A0F).copy(alpha = 0.7f))
            .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(14.dp))
            .padding(horizontal = 8.dp, vertical = 10.dp)
    ) {
        val w = size.width
        val h = size.height
        val zeroY = h * (15f / 27f)

        drawLine(
            color = Color.White.copy(alpha = 0.15f),
            start = Offset(0f, zeroY),
            end = Offset(w, zeroY),
            strokeWidth = 1.5f
        )

        val step = if (bands.size > 1) w / (bands.size - 1) else w
        val path = Path()
        bands.forEachIndexed { idx, band ->
            val x = idx * step
            val norm = ((15f - band.gainDb) / 27f).coerceIn(0f, 1f)
            val y = norm * h
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = Color(0xFF8AB4F8),
            style = Stroke(width = 3f, cap = StrokeCap.Round)
        )

        val sel = bands[selectedIndex]
        val sx = selectedIndex * step
        val sy = (((15f - sel.gainDb) / 27f).coerceIn(0f, 1f)) * h
        drawCircle(color = Color.White, radius = 6f, center = Offset(sx, sy))
    }
}

@Composable
private fun OrinAppScreen(bleManager: OrinBleManager) {
    val context = LocalContext.current
    val bleUi by bleManager.uiState.collectAsState()
    val connected = bleUi.state == BleConnState.CONNECTED

    val bands = remember {
        mutableStateListOf<EqBand>().apply {
            DEFAULT_30_HZ.forEach { add(EqBand(hz = it, q = 1.4f, gainDb = 0f)) }
        }
    }
    var selectedBand by remember { mutableIntStateOf(4) }
    var subLevel by remember { mutableFloatStateOf(0f) }
    var xoFreq by remember { mutableFloatStateOf(80f) }
    var bassBoost by remember { mutableStateOf(false) }
    var surround3d by remember { mutableStateOf(false) }
    var wifiOtaOn by remember { mutableStateOf(false) }

    val requiredPermissions = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT
            )
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.all { it }) {
            bleManager.startScanAndConnect()
        }
    }

    fun requestOrConnect() {
        if (connected || bleUi.state == BleConnState.SCANNING || bleUi.state == BleConnState.CONNECTING) {
            bleManager.disconnect()
            return
        }
        val missing = requiredPermissions.any {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing) {
            permissionLauncher.launch(requiredPermissions)
        } else {
            bleManager.startScanAndConnect()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF172235), Color(0xFF090C12)),
                    radius = 900f
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header + BLE 1-1
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Orin Audio",
                            color = Color(0xFFF0F5FC),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val dotColor = when (bleUi.state) {
                                BleConnState.CONNECTED -> Color(0xFF4ADE80)
                                BleConnState.SCANNING, BleConnState.CONNECTING -> Color(0xFFFBBF24)
                                BleConnState.DISCONNECTED -> Color(0xFF64748B)
                            }
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                            Text(
                                text = bleUi.statusNote,
                                color = Color(0xFF9FB0C9),
                                fontSize = 12.sp
                            )
                        }
                        if (bleUi.lastTelemetry.isNotBlank()) {
                            Text(
                                text = bleUi.lastTelemetry,
                                color = Color(0xFF8AB4F8),
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }

                    Spacer(Modifier.width(8.dp))
                    OrinPillButton(
                        label = when (bleUi.state) {
                            BleConnState.CONNECTED -> "Ngắt"
                            BleConnState.SCANNING, BleConnState.CONNECTING -> "Hủy"
                            BleConnState.DISCONNECTED -> "Kết nối"
                        },
                        active = connected,
                        onClick = { requestOrConnect() }
                    )
                }
            }

            // 30-Band EQ Card (read-only curve + 30 selector buttons + Hz/Q/Gain editor)
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "EQ 30 băng",
                            color = Color(0xFFEAF0F7),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                        OrinPillButton(
                            label = "Reset",
                            enabled = connected,
                            onClick = {
                                DEFAULT_30_HZ.forEachIndexed { idx, hz ->
                                    bands[idx] = EqBand(hz = hz, q = 1.4f, gainDb = 0f)
                                }
                                bleManager.sendCommand("EQ:RESET")
                            }
                        )
                    }

                    EqCurveDisplay(bands = bands, selectedIndex = selectedBand)

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        itemsIndexed(bands) { index, band ->
                            val isSel = index == selectedBand
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(46.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (isSel) Color(0xFF8AB4F8).copy(alpha = 0.25f)
                                        else Color.White.copy(alpha = 0.05f)
                                    )
                                    .border(
                                        1.dp,
                                        if (isSel) Color(0xFF8AB4F8).copy(alpha = 0.65f)
                                        else Color.White.copy(alpha = 0.08f),
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { selectedBand = index }
                                    .padding(vertical = 6.dp)
                            ) {
                                Text(
                                    text = formatHz(band.hz),
                                    color = Color(0xFFD5DFEE),
                                    fontSize = 10.sp
                                )
                                Text(
                                    text = String.format(Locale.US, "%+.1f", band.gainDb),
                                    color = if (band.gainDb == 0f) Color(0xFF7D8FA8) else Color(0xFF8AB4F8),
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }

                    val cur = bands[selectedBand]
                    Text(
                        text = "Băng #${selectedBand + 1}  •  ${formatHz(cur.hz)} Hz  •  Q ${String.format(Locale.US, "%.1f", cur.q)}  •  ${String.format(Locale.US, "%+.1f", cur.gainDb)} dB",
                        color = Color(0xFFBFD0E8),
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )

                    Text("Gain (-12 .. +15 dB)", color = Color(0xFF8FA2BD), fontSize = 11.sp)
                    Slider(
                        value = cur.gainDb,
                        onValueChange = { g ->
                            bands[selectedBand] = cur.copy(gainDb = g)
                            if (connected) {
                                bleManager.sendCommand(
                                    "EQ:$selectedBand:${cur.hz.roundToInt()}:${String.format(Locale.US, "%.1f", cur.q)}:${String.format(Locale.US, "%.1f", g)}"
                                )
                            }
                        },
                        valueRange = -12f..15f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color(0xFFEAF3FF),
                            activeTrackColor = Color(0xFF8AB4F8),
                            inactiveTrackColor = Color.White.copy(alpha = 0.14f)
                        )
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Q (${String.format(Locale.US, "%.1f", cur.q)})", color = Color(0xFF8FA2BD), fontSize = 11.sp)
                            Slider(
                                value = cur.q,
                                onValueChange = { q ->
                                    bands[selectedBand] = cur.copy(q = q)
                                    if (connected) {
                                        bleManager.sendCommand(
                                            "EQ:$selectedBand:${cur.hz.roundToInt()}:${String.format(Locale.US, "%.1f", q)}:${String.format(Locale.US, "%.1f", cur.gainDb)}"
                                        )
                                    }
                                },
                                valueRange = 0.4f..8.0f
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Hz (${cur.hz.roundToInt()})", color = Color(0xFF8FA2BD), fontSize = 11.sp)
                            Slider(
                                value = cur.hz,
                                onValueChange = { hz ->
                                    bands[selectedBand] = cur.copy(hz = hz)
                                    if (connected) {
                                        bleManager.sendCommand(
                                            "EQ:$selectedBand:${hz.roundToInt()}:${String.format(Locale.US, "%.1f", cur.q)}:${String.format(Locale.US, "%.1f", cur.gainDb)}"
                                        )
                                    }
                                },
                                valueRange = 20f..20000f
                            )
                        }
                    }
                }
            }

            // 2.1 Crossover & Effects
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Crossover & Hiệu ứng",
                        color = Color(0xFFEAF0F7),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text("Sub Trim: ${String.format(Locale.US, "%+.1f", subLevel)} dB", color = Color(0xFF8FA2BD), fontSize = 12.sp)
                    Slider(
                        value = subLevel,
                        onValueChange = {
                            subLevel = it
                            if (connected) bleManager.sendCommand("SUB:${String.format(Locale.US, "%.1f", it)}")
                        },
                        valueRange = -12f..12f
                    )
                    Text("Crossover: ${xoFreq.roundToInt()} Hz", color = Color(0xFF8FA2BD), fontSize = 12.sp)
                    Slider(
                        value = xoFreq,
                        onValueChange = {
                            xoFreq = it
                            if (connected) bleManager.sendCommand("XO:${it.roundToInt()}")
                        },
                        valueRange = 50f..180f
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OrinPillButton(
                            label = "Bass",
                            active = bassBoost,
                            enabled = connected,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                bassBoost = !bassBoost
                                bleManager.sendCommand("BASS:${if (bassBoost) 1 else 0}")
                            }
                        )
                        OrinPillButton(
                            label = "3D",
                            active = surround3d,
                            enabled = connected,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                surround3d = !surround3d
                                bleManager.sendCommand("3D:${if (surround3d) 1 else 0}")
                            }
                        )
                        OrinPillButton(
                            label = if (wifiOtaOn) "OTA: Bật" else "Wi-Fi OTA",
                            active = wifiOtaOn,
                            enabled = connected,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                wifiOtaOn = !wifiOtaOn
                                bleManager.sendCommand("OTA:${if (wifiOtaOn) "ON" else "OFF"}")
                            }
                        )
                    }
                }
            }

            // Playback controls
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OrinPillButton(
                        label = "Trước",
                        enabled = connected,
                        modifier = Modifier.weight(1f),
                        onClick = { bleManager.sendCommand("CMD:PREV") }
                    )
                    OrinPillButton(
                        label = "Phát / Dừng",
                        enabled = connected,
                        modifier = Modifier.weight(1.3f),
                        onClick = { bleManager.sendCommand("CMD:PLAY") }
                    )
                    OrinPillButton(
                        label = "Sau",
                        enabled = connected,
                        modifier = Modifier.weight(1f),
                        onClick = { bleManager.sendCommand("CMD:NEXT") }
                    )
                }
            }
        }
    }
}
