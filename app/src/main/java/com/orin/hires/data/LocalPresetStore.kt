package com.orin.hires.data

import android.content.Context
import com.orin.hires.core.protocol.EqBand
import com.orin.hires.core.protocol.OrinProtocol
import org.json.JSONArray
import org.json.JSONObject

class LocalPresetStore(context: Context) {
    private val prefs = context.getSharedPreferences("orin_hires_store", Context.MODE_PRIVATE)

    fun saveLastMac(mac: String?) {
        prefs.edit().apply {
            if (mac.isNullOrBlank()) remove(KEY_MAC) else putString(KEY_MAC, mac)
        }.apply()
    }

    fun getLastMac(): String? = prefs.getString(KEY_MAC, null)

    fun saveThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.name).apply()
    }

    fun getThemeMode(): ThemeMode {
        val raw = prefs.getString(KEY_THEME, ThemeMode.SYSTEM.name)
        return runCatching { ThemeMode.valueOf(raw ?: ThemeMode.SYSTEM.name) }.getOrDefault(ThemeMode.SYSTEM)
    }

    fun saveDemoMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DEMO, enabled).apply()
    }

    fun getDemoMode(): Boolean = prefs.getBoolean(KEY_DEMO, false)

    fun saveOtaEndpoint(url: String) {
        prefs.edit().putString(KEY_OTA_URL, url.trim()).apply()
    }

    fun getOtaEndpoint(): String = prefs.getString(KEY_OTA_URL, "http://192.168.4.1/update") ?: "http://192.168.4.1/update"

    fun loadPresets(): List<PresetRecord> {
        val raw = prefs.getString(KEY_PRESETS, null) ?: return defaultSeedPresets()
        return runCatching { parsePresetsJson(raw) }.getOrElse { defaultSeedPresets() }
    }

    fun savePresets(presets: List<PresetRecord>) {
        prefs.edit().putString(KEY_PRESETS, encodePresetsJson(presets)).apply()
    }

    fun encodePresetsJson(presets: List<PresetRecord>): String {
        val root = JSONObject()
        root.put("app", "ORIN HI-RES")
        root.put("schema", 1)
        val arr = JSONArray()
        for (p in presets) {
            val obj = JSONObject()
            obj.put("id", p.id)
            obj.put("name", p.name)
            obj.put("note", p.note)
            val bandsArr = JSONArray()
            for (b in p.bands) {
                bandsArr.put(
                    JSONObject()
                        .put("i", b.index)
                        .put("f", b.freqHz.toDouble())
                        .put("q", b.q.toDouble())
                        .put("g", b.gainDb.toDouble())
                        .put("e", b.enabled)
                )
            }
            obj.put("bands", bandsArr)
            obj.put(
                "effects",
                JSONObject()
                    .put("hpfOn", p.effects.hpfEnabled)
                    .put("hpfHz", p.effects.hpfFreqHz)
                    .put("hpfSlope", p.effects.hpfSlopeDb)
                    .put("loudOn", p.effects.loudnessEnabled)
                    .put("loudPct", p.effects.loudnessPct)
                    .put("widOn", p.effects.widenerEnabled)
                    .put("widPct", p.effects.widenerPct)
                    .put("revOn", p.effects.reverbEnabled)
                    .put("revPct", p.effects.reverbPct)
                    .put("limOn", p.effects.limiterEnabled)
                    .put("limCeil", p.effects.limiterCeilingDb.toDouble())
            )
            arr.put(obj)
        }
        root.put("presets", arr)
        return root.toString(2)
    }

    fun parsePresetsJson(raw: String): List<PresetRecord> {
        val root = JSONObject(raw)
        val arr = root.getJSONArray("presets")
        val out = ArrayList<PresetRecord>(arr.length())
        for (k in 0 until arr.length()) {
            val obj = arr.getJSONObject(k)
            val defaults = OrinProtocol.defaultBands().toMutableList()
            val bArr = obj.optJSONArray("bands")
            if (bArr != null) {
                for (j in 0 until bArr.length()) {
                    val bo = bArr.getJSONObject(j)
                    val idx = bo.getInt("i").coerceIn(0, OrinProtocol.EQ_BAND_COUNT - 1)
                    defaults[idx] = EqBand(
                        index = idx,
                        freqHz = bo.getDouble("f").toFloat(),
                        q = bo.getDouble("q").toFloat(),
                        gainDb = bo.getDouble("g").toFloat(),
                        enabled = bo.optBoolean("e", true)
                    )
                }
            }
            val ef = obj.optJSONObject("effects")
            val effects = if (ef != null) {
                EffectsState(
                    hpfEnabled = ef.optBoolean("hpfOn", true),
                    hpfFreqHz = ef.optInt("hpfHz", 35),
                    hpfSlopeDb = ef.optInt("hpfSlope", 24),
                    loudnessEnabled = ef.optBoolean("loudOn", true),
                    loudnessPct = ef.optInt("loudPct", 65),
                    widenerEnabled = ef.optBoolean("widOn", false),
                    widenerPct = ef.optInt("widPct", 25),
                    reverbEnabled = ef.optBoolean("revOn", false),
                    reverbPct = ef.optInt("revPct", 25),
                    limiterEnabled = ef.optBoolean("limOn", true),
                    limiterCeilingDb = ef.optDouble("limCeil", -0.5).toFloat()
                )
            } else {
                EffectsState()
            }
            out.add(
                PresetRecord(
                    id = obj.getInt("id"),
                    name = obj.getString("name"),
                    note = obj.optString("note", ""),
                    bands = defaults,
                    effects = effects
                )
            )
        }
        return out
    }

    private fun defaultSeedPresets(): List<PresetRecord> {
        fun tweak(vararg pairs: Pair<Int, Float>): List<EqBand> {
            val base = OrinProtocol.defaultBands().toMutableList()
            for ((idx, gain) in pairs) {
                base[idx] = base[idx].copy(gainDb = gain)
            }
            return base
        }
        return listOf(
            PresetRecord(
                id = 0,
                name = "Ấm · Bass gọn",
                note = "Giảm cộng hưởng 630–800 Hz, trầm chắc",
                bands = tweak(
                    1 to 2.5f, 2 to 3.0f, 3 to 2.0f, 4 to 1.0f,
                    14 to -2.5f, 15 to -3.0f, 16 to -1.5f,
                    21 to -1.0f, 22 to -1.2f, 26 to 1.0f
                ),
                effects = EffectsState(hpfFreqHz = 36, hpfSlopeDb = 24, loudnessPct = 65)
            ),
            PresetRecord(
                id = 1,
                name = "Nghe đêm nhỏ",
                note = "Tăng bù bass khi volume thấp, dịu treble",
                bands = tweak(
                    2 to 3.5f, 3 to 2.5f,
                    15 to -2.0f, 23 to -1.5f, 24 to -1.5f
                ),
                effects = EffectsState(hpfFreqHz = 32, loudnessEnabled = true, loudnessPct = 85, widenerEnabled = true, widenerPct = 20)
            ),
            PresetRecord(
                id = 2,
                name = "Vocal mượt",
                note = "Giọng rõ, kiểm soát gắt 3–6 kHz",
                bands = tweak(
                    13 to -1.5f, 15 to -2.0f, 17 to 1.5f, 18 to 1.5f,
                    22 to -1.8f, 23 to -1.2f
                ),
                effects = EffectsState(hpfFreqHz = 42, reverbEnabled = true, reverbPct = 18)
            ),
            PresetRecord(
                id = 3,
                name = "Phẳng tham chiếu",
                note = "Đáp tuyến 0 dB toàn dải để đo đạc",
                bands = OrinProtocol.defaultBands(),
                effects = EffectsState(hpfEnabled = true, hpfFreqHz = 28, loudnessEnabled = false, widenerEnabled = false, reverbEnabled = false)
            )
        )
    }

    companion object {
        private const val KEY_MAC = "last_mac"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_DEMO = "demo_mode"
        private const val KEY_OTA_URL = "ota_url"
        private const val KEY_PRESETS = "presets_json"
    }
}
