package com.orin.hires.core.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class OrinProtocolTest {

    @Test
    fun crc8MatchesKnownVectors() {
        assertEquals(0x00.toByte(), Crc8.compute(byteArrayOf(0x00)))
        assertEquals(0x07.toByte(), Crc8.compute(byteArrayOf(0x01)))
    }

    @Test
    fun eqBandRoundTripEncoding() {
        val original = EqBand(index = 14, freqHz = 850.5f, q = 3.25f, gainDb = 15.0f, enabled = true)
        val frame = OrinFrame(cmd = OrinProtocol.CMD_SET_EQ_BAND, seq = 7, payload = OrinPayloads.encodeEqBand(original))
        val encoded = frame.encode()
        val decoded = OrinFrame.decode(encoded)
        assertNotNull(decoded)
        assertEquals(original, OrinPayloads.decodeEqBand(decoded!!.payload))
    }

    @Test
    fun testEqRoundTripEncoding() {
        val original = TestEqState(freqHz = 630f, q = 4.2f, gainDb = -6.5f, enabled = true)
        val decoded = OrinPayloads.decodeTestEq(OrinPayloads.encodeTestEq(original))
        assertEquals(original, decoded)
    }

    @Test
    fun corruptedCrcRejected() {
        val raw = OrinFrame(cmd = OrinProtocol.CMD_PING, seq = 1).encode()
        raw[raw.lastIndex] = (raw[raw.lastIndex].toInt() xor 0xFF).toByte()
        assertNull(OrinFrame.decode(raw))
    }

    @Test
    fun streamParserHandlesNoiseAndSplitPackets() {
        val f1 = OrinFrame(OrinProtocol.CMD_SET_RAW_MODE, 1, OrinPayloads.encodeBool(true)).encode()
        val f2 = OrinFrame(OrinProtocol.CMD_SET_REVERB, 2, OrinPayloads.encodeTogglePct(true, 45)).encode()
        val stream = byteArrayOf(0x12, 0x34, 0xAA.toByte()) + f1 + f2
        val parser = FrameParser()
        val parsed = parser.feed(stream.copyOfRange(0, 5)) + parser.feed(stream.copyOfRange(5, stream.size))
        assertEquals(2, parsed.size)
        assertEquals(f1.toList(), parsed[0].encode().toList())
        assertEquals(f2.toList(), parsed[1].encode().toList())
    }

    @Test
    fun bluetoothNameTrimmedToMax24Utf8Bytes() {
        val bytes = OrinPayloads.trimUtf8("ORIN HI-RES PHÒNG KHÁCH VIP 2026")
        assertTrue(bytes.size <= OrinProtocol.MAX_BT_NAME_BYTES)
    }

    @Test
    fun syncSummaryChunkDecodesProperly() {
        val buf = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
        buf.put(OrinProtocol.CHUNK_DSP_SUMMARY.toByte())
        buf.putInt(8000)
        buf.putShort(250)
        buf.putShort(300)
        buf.put(1) // test enabled
        buf.put(0) // raw off
        buf.putShort(40) // hpf 40 Hz
        buf.put(24) // slope 24 dB/oct
        buf.put(1) // hpf on
        buf.put(1) // loud on
        buf.put(70) // loud 70%
        buf.put(1) // wid on
        buf.put(30) // wid 30%
        buf.put(1) // rev on
        buf.put(20) // rev 20%
        buf.put(1) // lim on
        buf.putShort(-50) // -0.5 dB
        val chunk = OrinPayloads.decodeSyncChunk(buf.array())
        assertTrue(chunk is SyncChunk.Summary)
        val sum = (chunk as SyncChunk.Summary).summary
        assertEquals(40, sum.hpfFreqHz)
        assertEquals(24, sum.hpfSlopeDb)
        assertEquals(20, sum.reverbPct)
        assertEquals(-0.5f, sum.limiterCeilingDb, 0.01f)
    }

    @Test
    fun iso30BandCountMatchesSpec() {
        assertEquals(30, OrinProtocol.defaultBands().size)
    }
}
