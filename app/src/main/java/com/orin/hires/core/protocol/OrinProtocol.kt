package com.orin.hires.core.protocol

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

object OrinProtocol {
    const val SOF0: Byte = 0xAA.toByte()
    const val SOF1: Byte = 0x55.toByte()
    const val VERSION: Byte = 0x01.toByte()

    const val SERVICE_UUID = "9f1e0001-6a4b-4c2d-9e8a-0f1a2b3c4d5e"
    const val CHAR_CONTROL_UUID = "9f1e0002-6a4b-4c2d-9e8a-0f1a2b3c4d5e"
    const val CHAR_TELEMETRY_UUID = "9f1e0003-6a4b-4c2d-9e8a-0f1a2b3c4d5e"
    const val CHAR_STATE_UUID = "9f1e0004-6a4b-4c2d-9e8a-0f1a2b3c4d5e"
    const val CCCD_UUID = "00002902-0000-1000-8000-00805f9b34fb"

    const val MAX_BT_NAME_BYTES = 24
    const val EQ_BAND_COUNT = 30
    const val DEFAULT_SAMPLE_RATE = 48000

    const val CMD_SYNC_ALL = 0x01
    const val CMD_ACK = 0x02
    const val CMD_PING = 0x03

    const val CMD_SET_EQ_BAND = 0x10
    const val CMD_SET_TEST_EQ = 0x11
    const val CMD_SET_RAW_MODE = 0x12
    const val CMD_SET_HPF = 0x13
    const val CMD_SET_LOUDNESS = 0x14
    const val CMD_SET_WIDENER = 0x15
    const val CMD_SET_REVERB = 0x16
    const val CMD_SET_LIMITER = 0x17

    const val CMD_PRESET_SAVE = 0x20
    const val CMD_PRESET_LOAD = 0x21
    const val CMD_PRESET_DELETE = 0x22
    const val CMD_PRESET_RENAME = 0x23
    const val CMD_RESET_FACTORY = 0x24

    const val CMD_MEDIA_CONTROL = 0x30
    const val CMD_SET_AUDIO_BT_NAME = 0x31
    const val CMD_SET_BLE_NAME = 0x32
    const val CMD_ENTER_OTA = 0x33

    const val EVT_TELEMETRY = 0x80
    const val EVT_STATE_HEARTBEAT = 0x81
    const val EVT_SYNC_CHUNK = 0x82
    const val EVT_BOARD_INFO = 0x83

    const val CHUNK_EQ_BATCH = 0x01
    const val CHUNK_DSP_SUMMARY = 0x02
    const val CHUNK_PRESET_META = 0x03
    const val CHUNK_SYNC_DONE = 0x04

    const val MEDIA_PLAY_PAUSE = 0
    const val MEDIA_NEXT = 1
    const val MEDIA_PREV = 2

    val ISO_30_FREQS: FloatArray = floatArrayOf(
        25f, 31.5f, 40f, 50f, 63f,
        80f, 100f, 125f, 160f, 200f, 250f,
        315f, 400f, 500f, 630f, 800f, 1000f, 1250f,
        1600f, 2000f, 2500f, 3150f, 4000f, 5000f,
        6300f, 8000f, 10000f, 12500f, 16000f, 20000f
    )

    fun defaultBands(): List<EqBand> = ISO_30_FREQS.mapIndexed { idx, freq ->
        EqBand(index = idx, freqHz = freq, q = 2.0f, gainDb = 0f, enabled = true)
    }
}

object Crc8 {
    fun compute(data: ByteArray, offset: Int = 0, length: Int = data.size - offset): Byte {
        var crc = 0
        for (i in offset until offset + length) {
            crc = crc xor (data[i].toInt() and 0xFF)
            repeat(8) {
                crc = if ((crc and 0x80) != 0) {
                    ((crc shl 1) xor 0x07) and 0xFF
                } else {
                    (crc shl 1) and 0xFF
                }
            }
        }
        return crc.toByte()
    }
}

data class OrinFrame(
    val cmd: Int,
    val seq: Int,
    val payload: ByteArray = ByteArray(0),
    val version: Int = OrinProtocol.VERSION.toInt() and 0xFF
) {
    fun encode(): ByteArray {
        val len = payload.size
        val out = ByteArray(8 + len)
        out[0] = OrinProtocol.SOF0
        out[1] = OrinProtocol.SOF1
        out[2] = version.toByte()
        out[3] = cmd.toByte()
        out[4] = seq.toByte()
        out[5] = (len and 0xFF).toByte()
        out[6] = ((len ushr 8) and 0xFF).toByte()
        if (len > 0) {
            System.arraycopy(payload, 0, out, 7, len)
        }
        out[7 + len] = Crc8.compute(out, 2, 5 + len)
        return out
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is OrinFrame) return false
        return cmd == other.cmd && seq == other.seq && version == other.version &&
            payload.contentEquals(other.payload)
    }

    override fun hashCode(): Int {
        var result = cmd
        result = 31 * result + seq
        result = 31 * result + version
        result = 31 * result + payload.contentHashCode()
        return result
    }

    companion object {
        fun decode(raw: ByteArray): OrinFrame? {
            if (raw.size < 8) return null
            if (raw[0] != OrinProtocol.SOF0 || raw[1] != OrinProtocol.SOF1) return null
            val len = (raw[5].toInt() and 0xFF) or ((raw[6].toInt() and 0xFF) shl 8)
            if (raw.size != 8 + len) return null
            val expectedCrc = Crc8.compute(raw, 2, 5 + len)
            if (raw[7 + len] != expectedCrc) return null
            return OrinFrame(
                version = raw[2].toInt() and 0xFF,
                cmd = raw[3].toInt() and 0xFF,
                seq = raw[4].toInt() and 0xFF,
                payload = if (len > 0) raw.copyOfRange(7, 7 + len) else ByteArray(0)
            )
        }
    }
}

class FrameParser(private val maxBuf: Int = 4096) {
    private val buf = ByteArray(maxBuf)
    private var count = 0

    fun feed(chunk: ByteArray): List<OrinFrame> {
        val results = ArrayList<OrinFrame>()
        for (b in chunk) {
            if (count >= maxBuf) count = 0
            buf[count++] = b
            while (count >= 2 && !(buf[0] == OrinProtocol.SOF0 && buf[1] == OrinProtocol.SOF1)) {
                shiftLeft(1)
            }
            if (count >= 8) {
                val len = (buf[5].toInt() and 0xFF) or ((buf[6].toInt() and 0xFF) shl 8)
                val total = 8 + len
                if (total > maxBuf) {
                    shiftLeft(2)
                } else if (count >= total) {
                    val frame = OrinFrame.decode(buf.copyOfRange(0, total))
                    if (frame != null) {
                        results.add(frame)
                        shiftLeft(total)
                    } else {
                        shiftLeft(1)
                    }
                }
            }
        }
        return results
    }

    fun reset() {
        count = 0
    }

    private fun shiftLeft(n: Int) {
        if (n >= count) {
            count = 0
            return
        }
        System.arraycopy(buf, n, buf, 0, count - n)
        count -= n
    }
}

data class EqBand(
    val index: Int,
    val freqHz: Float,
    val q: Float,
    val gainDb: Float,
    val enabled: Boolean = true
)

data class TestEqState(
    val freqHz: Float = 800f,
    val q: Float = 2.5f,
    val gainDb: Float = 0f,
    val enabled: Boolean = false
)

data class AckPacket(
    val ackedCmd: Int,
    val ackedSeq: Int,
    val status: Int
) {
    val ok: Boolean get() = status == 0
}

data class TelemetryPacket(
    val outLeftDbfs: Float,
    val outRightDbfs: Float,
    val limiterGrDb: Float,
    val cpuCore1Pct: Int,
    val freeHeapKb: Int,
    val freePsramKb: Int,
    val fftBins: List<Float>
)

data class BoardHeartbeat(
    val wroomLinked: Boolean,
    val playing: Boolean,
    val avrcpVolume: Int,
    val loudnessBoostDb: Float,
    val codec: String,
    val sampleRateHz: Int,
    val uartCrcErrors: Int,
    val rawMode: Boolean
)

data class BoardHardwareInfo(
    val s3Fw: String,
    val wroomFw: String,
    val audioBtName: String,
    val bleCtrlName: String,
    val s3Chip: String,
    val flashMb: Int,
    val psramMb: Int,
    val dacFormat: String,
    val pinSummary: String
)

data class DspSummaryPacket(
    val testEq: TestEqState,
    val rawMode: Boolean,
    val hpfFreqHz: Int,
    val hpfSlopeDb: Int,
    val hpfEnabled: Boolean,
    val loudnessEnabled: Boolean,
    val loudnessPct: Int,
    val widenerEnabled: Boolean,
    val widenerPct: Int,
    val reverbEnabled: Boolean,
    val reverbPct: Int,
    val limiterEnabled: Boolean,
    val limiterCeilingDb: Float
)

data class PresetMeta(
    val id: Int,
    val name: String
)

sealed interface SyncChunk {
    data class EqBatch(val bands: List<EqBand>) : SyncChunk
    data class Summary(val summary: DspSummaryPacket) : SyncChunk
    data class PresetInfo(val meta: PresetMeta) : SyncChunk
    data class Done(val totalPresets: Int) : SyncChunk
}

object OrinPayloads {
    private fun le(size: Int): ByteBuffer =
        ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)

    fun trimUtf8(text: String, maxBytes: Int = OrinProtocol.MAX_BT_NAME_BYTES): ByteArray {
        val clean = text.trim()
        val out = StringBuilder()
        var used = 0
        var i = 0
        while (i < clean.length) {
            val cp = clean.codePointAt(i)
            val str = String(Character.toChars(cp))
            val len = str.toByteArray(Charsets.UTF_8).size
            if (used + len > maxBytes) break
            out.append(str)
            used += len
            i += Character.charCount(cp)
        }
        return out.toString().toByteArray(Charsets.UTF_8)
    }

    fun utf8ByteCount(text: String): Int = text.trim().toByteArray(Charsets.UTF_8).size

    fun encodeEqBand(band: EqBand): ByteArray {
        val buf = le(10)
        buf.put(band.index.coerceIn(0, OrinProtocol.EQ_BAND_COUNT - 1).toByte())
        buf.putInt((band.freqHz.coerceIn(20f, 20000f) * 10f).roundToInt())
        buf.putShort((band.q.coerceIn(0.1f, 20f) * 100f).roundToInt().toShort())
        buf.putShort((band.gainDb.coerceIn(-15f, 15f) * 100f).roundToInt().toShort())
        buf.put(if (band.enabled) 1 else 0)
        return buf.array()
    }

    fun decodeEqBand(payload: ByteArray, offset: Int = 0): EqBand? {
        if (payload.size - offset < 10) return null
        val buf = ByteBuffer.wrap(payload, offset, 10).order(ByteOrder.LITTLE_ENDIAN)
        val idx = buf.get().toInt() and 0xFF
        val freq = buf.int / 10f
        val q = (buf.short.toInt() and 0xFFFF) / 100f
        val gain = buf.short / 100f
        val enabled = (buf.get().toInt() and 0xFF) != 0
        return EqBand(idx.coerceIn(0, OrinProtocol.EQ_BAND_COUNT - 1), freq, q, gain, enabled)
    }

    fun encodeTestEq(state: TestEqState): ByteArray {
        val buf = le(9)
        buf.putInt((state.freqHz.coerceIn(20f, 20000f) * 10f).roundToInt())
        buf.putShort((state.q.coerceIn(0.1f, 20f) * 100f).roundToInt().toShort())
        buf.putShort((state.gainDb.coerceIn(-15f, 15f) * 100f).roundToInt().toShort())
        buf.put(if (state.enabled) 1 else 0)
        return buf.array()
    }

    fun decodeTestEq(payload: ByteArray, offset: Int = 0): TestEqState? {
        if (payload.size - offset < 9) return null
        val buf = ByteBuffer.wrap(payload, offset, 9).order(ByteOrder.LITTLE_ENDIAN)
        val freq = buf.int / 10f
        val q = (buf.short.toInt() and 0xFFFF) / 100f
        val gain = buf.short / 100f
        val enabled = (buf.get().toInt() and 0xFF) != 0
        return TestEqState(freq, q, gain, enabled)
    }

    fun encodeBool(value: Boolean): ByteArray = byteArrayOf(if (value) 1 else 0)

    fun encodeHpf(freqHz: Int, slopeDb: Int, enabled: Boolean): ByteArray {
        val buf = le(4)
        buf.putShort(freqHz.coerceIn(1, 150).toShort())
        buf.put(if (slopeDb >= 24) 24 else 12)
        buf.put(if (enabled) 1 else 0)
        return buf.array()
    }

    fun encodeTogglePct(enabled: Boolean, pct: Int): ByteArray =
        byteArrayOf(if (enabled) 1 else 0, pct.coerceIn(0, 100).toByte())

    fun encodeLimiter(enabled: Boolean, ceilingDb: Float): ByteArray {
        val buf = le(3)
        buf.put(if (enabled) 1 else 0)
        buf.putShort((ceilingDb.coerceIn(-6f, 0f) * 100f).roundToInt().toShort())
        return buf.array()
    }

    fun encodeMediaControl(action: Int): ByteArray = byteArrayOf(action.toByte())

    fun encodeName(name: String): ByteArray {
        val bytes = trimUtf8(name)
        val out = ByteArray(1 + bytes.size)
        out[0] = bytes.size.toByte()
        System.arraycopy(bytes, 0, out, 1, bytes.size)
        return out
    }

    fun encodePresetOp(id: Int, name: String? = null): ByteArray {
        if (name == null) return byteArrayOf(id.coerceIn(0, 31).toByte())
        val nameBytes = trimUtf8(name, 24)
        val out = ByteArray(2 + nameBytes.size)
        out[0] = id.coerceIn(0, 31).toByte()
        out[1] = nameBytes.size.toByte()
        System.arraycopy(nameBytes, 0, out, 2, nameBytes.size)
        return out
    }

    fun decodeAck(payload: ByteArray): AckPacket? {
        if (payload.size < 3) return null
        return AckPacket(
            ackedCmd = payload[0].toInt() and 0xFF,
            ackedSeq = payload[1].toInt() and 0xFF,
            status = payload[2].toInt() and 0xFF
        )
    }

    fun decodeTelemetry(payload: ByteArray): TelemetryPacket? {
        if (payload.size < 12) return null
        val buf = ByteBuffer.wrap(payload).order(ByteOrder.LITTLE_ENDIAN)
        val left = buf.short / 100f
        val right = buf.short / 100f
        val gr = buf.short / 100f
        val cpu = buf.get().toInt() and 0xFF
        val heapKb = buf.short.toInt() and 0xFFFF
        val psramKb = buf.short.toInt() and 0xFFFF
        val binCount = (buf.get().toInt() and 0xFF).coerceAtMost(buf.remaining())
        val bins = List(binCount) { (buf.get().toInt() and 0xFF) / 255f }
        return TelemetryPacket(left, right, gr, cpu, heapKb, psramKb, bins)
    }

    fun decodeHeartbeat(payload: ByteArray): BoardHeartbeat? {
        if (payload.size < 11) return null
        val buf = ByteBuffer.wrap(payload).order(ByteOrder.LITTLE_ENDIAN)
        val flags = buf.get().toInt() and 0xFF
        val vol = buf.get().toInt() and 0xFF
        val boost = buf.short / 100f
        val sampleRate = buf.int
        val crcErr = buf.short.toInt() and 0xFFFF
        val codecLen = (buf.get().toInt() and 0xFF).coerceAtMost(buf.remaining())
        val codecBytes = ByteArray(codecLen)
        buf.get(codecBytes)
        return BoardHeartbeat(
            wroomLinked = (flags and 0x01) != 0,
            playing = (flags and 0x02) != 0,
            rawMode = (flags and 0x04) != 0,
            avrcpVolume = vol.coerceIn(0, 127),
            loudnessBoostDb = boost,
            sampleRateHz = sampleRate,
            uartCrcErrors = crcErr,
            codec = String(codecBytes, Charsets.UTF_8).ifBlank { "SBC" }
        )
    }

    fun decodeBoardInfo(payload: ByteArray): BoardHardwareInfo? {
        if (payload.size < 10) return null
        val parts = String(payload, Charsets.UTF_8).split("|", limit = 9)
        if (parts.size < 9) return null
        return BoardHardwareInfo(
            s3Fw = parts[0],
            wroomFw = parts[1],
            audioBtName = parts[2],
            bleCtrlName = parts[3],
            s3Chip = parts[4],
            flashMb = parts[5].toIntOrNull() ?: 16,
            psramMb = parts[6].toIntOrNull() ?: 8,
            dacFormat = parts[7],
            pinSummary = parts[8]
        )
    }

    fun decodeSyncChunk(payload: ByteArray): SyncChunk? {
        if (payload.isEmpty()) return null
        return when (payload[0].toInt() and 0xFF) {
            OrinProtocol.CHUNK_EQ_BATCH -> {
                if (payload.size < 2) return null
                val count = payload[1].toInt() and 0xFF
                val bands = ArrayList<EqBand>(count)
                var pos = 2
                repeat(count) {
                    val band = decodeEqBand(payload, pos) ?: return@repeat
                    bands.add(band)
                    pos += 10
                }
                SyncChunk.EqBatch(bands)
            }
            OrinProtocol.CHUNK_DSP_SUMMARY -> {
                if (payload.size < 24) return null
                val buf = ByteBuffer.wrap(payload, 1, 23).order(ByteOrder.LITTLE_ENDIAN)
                val freq = buf.int / 10f
                val q = (buf.short.toInt() and 0xFFFF) / 100f
                val gain = buf.short / 100f
                val testEnabled = (buf.get().toInt() and 0xFF) != 0
                val rawMode = (buf.get().toInt() and 0xFF) != 0
                val hpfFreq = (buf.short.toInt() and 0xFFFF).coerceIn(1, 150)
                val hpfSlope = if ((buf.get().toInt() and 0xFF) >= 24) 24 else 12
                val hpfEnabled = (buf.get().toInt() and 0xFF) != 0
                val loudEnabled = (buf.get().toInt() and 0xFF) != 0
                val loudPct = (buf.get().toInt() and 0xFF).coerceIn(0, 100)
                val widEnabled = (buf.get().toInt() and 0xFF) != 0
                val widPct = (buf.get().toInt() and 0xFF).coerceIn(0, 100)
                val revEnabled = (buf.get().toInt() and 0xFF) != 0
                val revPct = (buf.get().toInt() and 0xFF).coerceIn(0, 100)
                val limEnabled = (buf.get().toInt() and 0xFF) != 0
                val limCeil = buf.short / 100f
                SyncChunk.Summary(
                    DspSummaryPacket(
                        testEq = TestEqState(freq, q, gain, testEnabled),
                        rawMode = rawMode,
                        hpfFreqHz = hpfFreq,
                        hpfSlopeDb = hpfSlope,
                        hpfEnabled = hpfEnabled,
                        loudnessEnabled = loudEnabled,
                        loudnessPct = loudPct,
                        widenerEnabled = widEnabled,
                        widenerPct = widPct,
                        reverbEnabled = revEnabled,
                        reverbPct = revPct,
                        limiterEnabled = limEnabled,
                        limiterCeilingDb = limCeil
                    )
                )
            }
            OrinProtocol.CHUNK_PRESET_META -> {
                if (payload.size < 3) return null
                val id = payload[1].toInt() and 0xFF
                val len = (payload[2].toInt() and 0xFF).coerceAtMost(payload.size - 3)
                val name = String(payload, 3, len, Charsets.UTF_8)
                SyncChunk.PresetInfo(PresetMeta(id, name))
            }
            OrinProtocol.CHUNK_SYNC_DONE -> {
                val total = if (payload.size >= 2) payload[1].toInt() and 0xFF else 0
                SyncChunk.Done(total)
            }
            else -> null
        }
    }
}
