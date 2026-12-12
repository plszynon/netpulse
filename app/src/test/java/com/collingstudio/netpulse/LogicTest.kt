package com.collingstudio.netpulse

import com.collingstudio.netpulse.data.CsvExporter
import com.collingstudio.netpulse.data.HostValidator
import com.collingstudio.netpulse.data.SpeedTestEntity
import com.collingstudio.netpulse.network.PingMath
import com.collingstudio.netpulse.network.TracerouteParser
import com.collingstudio.netpulse.network.WifiChannels
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvExporterTest {
    private fun entity(server: String = "speed.example.com") = SpeedTestEntity(
        id = 7, timestamp = 0L, downloadMbps = 93.456, uploadMbps = 11.0, pingMs = 12.3, jitterMs = 1.25,
        packetLossPercent = 0.0, connectionType = "wifi", server = server, durationMs = 15000,
    )

    @Test fun escapesCommasQuotesAndNewlines() {
        assertEquals("plain", CsvExporter.escape("plain"))
        assertEquals("\"a,b\"", CsvExporter.escape("a,b"))
        assertEquals("\"say \"\"hi\"\"\"", CsvExporter.escape("say \"hi\""))
        assertEquals("\"line1\nline2\"", CsvExporter.escape("line1\nline2"))
    }

    @Test fun writesHeaderAndRowsWithCrLf() {
        val csv = CsvExporter.toCsv(listOf(entity()))
        val lines = csv.split("\r\n")
        assertEquals(CsvExporter.HEADER.joinToString(","), lines[0])
        assertEquals("7,1970-01-01T00:00:00Z,93.46,11.00,12.30,1.25,0.00,wifi,speed.example.com,15000", lines[1])
        assertEquals("", lines[2])
    }

    @Test fun escapesServerField() {
        assertTrue(CsvExporter.row(entity("a,\"b\"")).contains("\"a,\"\"b\"\"\""))
    }
}

class PingMathTest {
    @Test fun computesStatsJitterAndLoss() {
        val s = PingMath.stats(listOf(10.0, 20.0, null, 15.0))
        assertEquals(4, s.sent); assertEquals(3, s.received)
        assertEquals(10.0, s.minMs, 1e-9); assertEquals(20.0, s.maxMs, 1e-9); assertEquals(15.0, s.avgMs, 1e-9)
        assertEquals(7.5, s.jitterMs, 1e-9)   // (|20-10| + |15-20|) / 2
        assertEquals(25.0, s.lossPercent, 1e-9)
    }

    @Test fun allLostIsHundredPercent() {
        val s = PingMath.stats(listOf(null, null))
        assertEquals(100.0, s.lossPercent, 1e-9); assertEquals(0, s.received)
    }
}

class TracerouteParserTest {
    @Test fun parsesTtlExceeded() {
        val out = "PING 1.1.1.1 (1.1.1.1) 56(84) bytes of data.\nFrom 192.168.1.1 icmp_seq=1 Time to live exceeded\n"
        val hop = TracerouteParser.parse(1, out, 14.0, "1.1.1.1", 4.0)
        assertEquals("192.168.1.1", hop.address); assertEquals(10.0, hop.rttMs!!, 1e-9); assertFalse(hop.last)
    }

    @Test fun parsesReachedDestination() {
        val out = "64 bytes from 1.1.1.1: icmp_seq=1 ttl=57 time=12.3 ms\n"
        val hop = TracerouteParser.parse(9, out, 30.0, "1.1.1.1", 4.0)
        assertEquals("1.1.1.1", hop.address); assertEquals(12.3, hop.rttMs!!, 1e-9); assertTrue(hop.last)
    }

    @Test fun parsesHostnameStyleReply() {
        val hop = TracerouteParser.parse(2, "From gw.lan (10.0.0.1) icmp_seq=1 Time to live exceeded", 9.0, "8.8.8.8", 3.0)
        assertEquals("10.0.0.1", hop.address)
    }

    @Test fun timeoutHasNoAddress() {
        val hop = TracerouteParser.parse(3, "PING x\n--- 1 packets transmitted, 0 received, 100% packet loss", 2000.0, "8.8.8.8", 3.0)
        assertNull(hop.address); assertTrue(hop.timedOut); assertFalse(hop.last)
    }
}

class WifiChannelsTest {
    @Test fun mapsFrequenciesToChannels() {
        assertEquals(1, WifiChannels.channelFor(2412)); assertEquals(6, WifiChannels.channelFor(2437))
        assertEquals(14, WifiChannels.channelFor(2484)); assertEquals(36, WifiChannels.channelFor(5180))
        assertEquals(149, WifiChannels.channelFor(5745)); assertEquals(1, WifiChannels.channelFor(5955))
        assertEquals("2.4 GHz", WifiChannels.bandFor(2412)); assertEquals("5 GHz", WifiChannels.bandFor(5180))
        assertEquals("6 GHz", WifiChannels.bandFor(5955))
    }
}

class HostValidatorTest {
    @Test fun acceptsHostsAndRejectsInjection() {
        assertTrue(HostValidator.isValid("example.com")); assertTrue(HostValidator.isValid("1.1.1.1"))
        assertTrue(HostValidator.isValid("2606:4700:4700::1111"))
        assertFalse(HostValidator.isValid("a b")); assertFalse(HostValidator.isValid("x;rm -rf /"))
        assertFalse(HostValidator.isValid("-flag")); assertFalse(HostValidator.isValid(""))
    }
}
