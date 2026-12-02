package com.alvarotc.brake.core

import com.alvarotc.brake.i18n.en
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

private class FakeEnv : AdbEnv {
    val log = mutableListOf<String>()
    var connected = false
    var wifi = true
    var canWrite = true
    var enabled = true
    var staysEnabled = true
    var port: PortResult = PortResult.Found(40000)
    var connect: ConnectResult = ConnectResult.Ok
    override fun isConnected() = connected
    override fun onWifi() = wifi.also { log += "wifi" }
    override fun canWriteSecureSettings() = canWrite
    override fun wirelessDebuggingEnabled() = enabled
    override fun setWirelessDebugging(enabled: Boolean) { log += "enable"; this.enabled = staysEnabled }
    override fun disableAuthTimeout() { log += "noTimeout" }
    override fun discoverPort(timeoutMs: Long): PortResult { log += "discover:$timeoutMs"; return port }
    override fun connect(port: Int): ConnectResult { log += "connect:$port"; return connect }
    override fun settle(ms: Long) { log += "settle" }
}

class AdbConnectorTest {
    private fun run(env: FakeEnv) = AdbConnector(env).ensureConnected()

    @Test fun liveConnectionShortCircuits() {
        val env = FakeEnv().apply { connected = true }
        assertEquals(AdbOutcome.Connected, run(env))
        assertTrue(env.log.isEmpty())
    }

    @Test fun noWifiStopsBeforeAnyWrite() {
        val env = FakeEnv().apply { wifi = false; enabled = false }
        assertEquals(AdbOutcome.NoWifi, run(env))
        assertEquals(listOf("wifi"), env.log)
    }

    @Test fun offWithoutPermissionFailsImmediately() {
        val env = FakeEnv().apply { enabled = false; canWrite = false }
        assertEquals(AdbOutcome.WirelessDebuggingOff, run(env))
        assertTrue(env.log.none { it.startsWith("discover") || it == "enable" })
    }

    @Test fun revertedSettingStopsBeforeDiscovery() {
        val env = FakeEnv().apply { enabled = false; staysEnabled = false }
        assertEquals(AdbOutcome.WirelessDebuggingReverted, run(env))
        assertEquals(listOf("wifi", "enable", "settle"), env.log)
    }

    @Test fun enablesThenUsesLongTimeoutAndConnects() {
        val env = FakeEnv().apply { enabled = false; staysEnabled = true }
        assertEquals(AdbOutcome.Connected, run(env))
        assertEquals(
            listOf("wifi", "enable", "settle", "noTimeout", "discover:${AdbConnector.DISCOVERY_AFTER_ENABLE_MS}", "connect:40000"),
            env.log,
        )
    }

    @Test fun alreadyEnabledUsesShortTimeoutAndClearsAuthTimeout() {
        val env = FakeEnv()
        assertEquals(AdbOutcome.Connected, run(env))
        assertEquals(listOf("wifi", "noTimeout", "discover:${AdbConnector.DISCOVERY_MS}", "connect:40000"), env.log)
    }

    @Test fun noPermissionSkipsSettingsWrites() {
        val env = FakeEnv().apply { canWrite = false }
        assertEquals(AdbOutcome.Connected, run(env))
        assertTrue("noTimeout" !in env.log && "enable" !in env.log)
    }

    @Test fun discoveryTimeoutNeverConnects() {
        val env = FakeEnv().apply { port = PortResult.Timeout }
        assertEquals(AdbOutcome.DiscoveryTimeout, run(env))
        assertTrue(env.log.none { it.startsWith("connect") })
    }

    @Test fun authRejectedNeedsPairing() {
        assertEquals(AdbOutcome.NeedsPairing, run(FakeEnv().apply { connect = ConnectResult.AuthRejected }))
    }

    @Test fun connectErrorIsTyped() {
        assertEquals(AdbOutcome.Failed("boom"), run(FakeEnv().apply { connect = ConnectResult.Error("boom") }))
    }

    @Test fun messagesKnowTheDirection() {
        assertEquals("Connect to Wi-Fi to unlock.", AdbOutcome.NoWifi.describe(unlocking = true).en())
        assertEquals("Connect to Wi-Fi to lock.", AdbOutcome.NoWifi.describe(unlocking = false).en())
        assertTrue(AdbOutcome.DiscoveryTimeout.describe(true).en().contains("didn't answer"))
        assertEquals("Connect to Wi-Fi to unlock.", AdbUnavailableException(AdbOutcome.NoWifi, true).text.en())
    }
}

class NsdFilterTest {
    private val local = setOf("192.168.1.196", "fe80::1")
    private val mine = NsdService("adb-SER123-aaa", "192.168.1.196", 42223)
    private val other = NsdService("adb-OTHER-bbb", "192.168.1.50", 37000)

    @Test fun picksOnlyThisDevice() {
        assertEquals(mine, NsdFilter.pickLocal(listOf(other, mine), local, "SER123"))
    }

    @Test fun ignoresOtherDevices() {
        assertNull(NsdFilter.pickLocal(listOf(other), local, "SER123"))
    }

    @Test fun serialPrefixMatchesWhenHostIsUnknown() {
        val s = NsdService("adb-SER123-zzz", "10.0.0.9", 1234)
        assertEquals(s, NsdFilter.pickLocal(listOf(s), local, "SER123"))
        assertNull(NsdFilter.pickLocal(listOf(s), local, null))
    }

    @Test fun scopedAndSlashedHostsAreNormalised() {
        val s = NsdService("x", "/fe80::1%wlan0", 5555)
        assertEquals(s, NsdFilter.pickLocal(listOf(s), local, null))
    }

    @Test fun staleOrInvalidPortsAreDropped() {
        val stale = NsdService("adb-SER123-old", "192.168.1.196", 11111)
        val live = mine
        assertEquals(live, NsdFilter.pickLocal(listOf(stale, live), local, "SER123") { it.port == 42223 })
        assertNull(NsdFilter.pickLocal(listOf(NsdService("a", "192.168.1.196", 0)), local, null))
    }

    @Test fun pairingCodeParsing() {
        assertEquals("123456", PairingCode.parse(" 123 456 "))
        assertNull(PairingCode.parse("12345"))
        assertNull(PairingCode.parse("12345a"))
        assertNull(PairingCode.parse("1234567"))
    }
}

class PmCommandsTest {
    @Test fun packageNameValidation() {
        assertTrue(PackageNames.isValid("com.android.vending"))
        assertTrue(PackageNames.isValid("a_b.C1"))
        for (bad in listOf("", "a b", "a;rm -rf /", "a\$(id)", "a`id`", "a\nb", "a-b", "a/b", "a&b")) {
            assertTrue("should reject '$bad'", !PackageNames.isValid(bad))
        }
    }

    @Test fun batchesAllPackagesInOneSortedCommand() {
        val b = PmCommands.suspend(setOf("com.b", "com.a"), true)
        assertEquals("pm suspend --user 0 com.a com.b; echo __rc=\$?", b.command)
        assertEquals(listOf("com.a", "com.b"), b.packages)
        assertEquals("pm unsuspend --user 0 com.a; echo __rc=\$?", PmCommands.suspend(setOf("com.a"), false).command)
    }

    @Test fun invalidNamesAreRejectedNeverInterpolated() {
        val b = PmCommands.suspend(listOf("com.a", "x; reboot"), true)
        assertEquals(listOf("x; reboot"), b.rejected)
        assertTrue(!b.command!!.contains("reboot"))
        assertNull(PmCommands.suspend(listOf("bad name"), true).command)
    }

    @Test fun shellDestinationKeepsTheCommandUnquoted() {
        val cmd = PmCommands.suspend(setOf("com.a", "com.b"), true).command!!
        // libadb's own builder would send shell:"pm suspend ...", which sh runs as one program name.
        assertEquals("shell:pm suspend --user 0 com.a com.b; echo __rc=\$?", AdbShell.destination(cmd))
        assertEquals("shell:id", AdbShell.destination("id"))
    }

    /** Feeds [chunks] one per read, then ends the way [end] says. */
    private fun reader(vararg chunks: String, end: () -> Int): (ByteArray) -> Int {
        val queue = ArrayDeque(chunks.map { it.toByteArray() })
        return { buf -> queue.removeFirstOrNull()?.also { it.copyInto(buf) }?.size ?: end() }
    }

    @Test fun readToEndStopsAtEof() {
        assertEquals("ok __rc=0", AdbShell.readToEnd(reader("ok ", "__rc=0") { -1 }) { true })
    }

    private fun neverReadAgain(vararg chunks: String): (ByteArray) -> Int =
        reader(*chunks) { fail("read called after completion"); -1 }

    @Test fun readToEndStopsAtSentinelWithoutAnotherRead() {
        val out = AdbShell.readToEnd(neverReadAgain("Package a new suspended state: true\n", "__rc=0\n"), AdbShell::hasExitCode) { false }
        assertEquals(ShellResult(0, "Package a new suspended state: true\n"), ShellResult.parse(out))
    }

    @Test fun readToEndHandlesCrLf() {
        val out = AdbShell.readToEnd(neverReadAgain("ok\r\n__rc=0\r\n"), AdbShell::hasExitCode) { false }
        assertEquals(0, ShellResult.parse(out).code)
    }

    @Test fun readToEndSentinelSplitAcrossChunks() {
        val out = AdbShell.readToEnd(neverReadAgain("ok\n__r", "c=1", "2", "\r", "\n"), AdbShell::hasExitCode) { false }
        assertEquals(12, ShellResult.parse(out).code)
    }

    @Test fun sentinelNeedsTheLineEnd() {
        // "__rc=1" could still become "__rc=12": not complete until the line ends.
        assertTrue(!AdbShell.hasExitCode("__rc=1"))
        assertTrue(AdbShell.hasExitCode("__rc=1\n"))
    }

    @Test fun readToEndWithoutSentinelStillReadsToEof() {
        assertEquals("uid=2000", AdbShell.readToEnd(reader("uid=", "2000") { -1 }, null) { true })
    }

    @Test fun closeWhileWaitingKeepsWhatWasRead() {
        // libadb throws "Stream closed." when the peer closes during a blocked read: that is the end, not an error.
        val out = AdbShell.readToEnd(reader("package a new suspended state: true\n", "__rc=0") { throw java.io.IOException("Stream closed.") }) { true }
        assertEquals(0, ShellResult.parse(out).code)
    }

    @Test fun ioErrorOnAnOpenStreamIsRethrown() {
        try {
            AdbShell.readToEnd(reader("partial") { throw java.io.IOException("broken pipe") }) { false }
            fail("expected IOException")
        } catch (e: java.io.IOException) {
            assertEquals("broken pipe", e.message)
        }
    }

    @Test fun truncatedOutputHasNoExitCode() {
        val out = AdbShell.readToEnd(reader("package a new") { throw java.io.IOException("Stream closed.") }) { true }
        assertEquals(-1, ShellResult.parse(out).code)
    }

    @Test fun enableCommands() {
        assertEquals("pm disable-user --user 0 com.android.vending; echo __rc=\$?", PmCommands.enabled(listOf("com.android.vending"), false).command)
        assertEquals("pm enable --user 0 com.android.vending; echo __rc=\$?", PmCommands.enabled(listOf("com.android.vending"), true).command)
    }

    @Test fun shellResultSplitsSentinel() {
        assertEquals(ShellResult(0, "out\n"), ShellResult.parse("out\n__rc=0\n"))
        assertEquals(ShellResult(1, "Failure\n"), ShellResult.parse("Failure\n__rc=1"))
        assertEquals(ShellResult(-1, "oops"), ShellResult.parse("oops"))
    }

    @Test fun perPackageSuspendVerdicts() {
        val out = "Package com.a new suspended state: true\nPackage com.b new suspended state: false\n"
        val ok = PmBatch.suspendedOk(ShellResult(0, out), listOf("com.a", "com.b", "com.c"), true)
        assertEquals(setOf("com.a"), ok)
    }

    @Test fun nonZeroExitTrustsNothing() {
        val out = "Package com.a new suspended state: true\n"
        assertTrue(PmBatch.suspendedOk(ShellResult(1, out), listOf("com.a"), true).isEmpty())
    }

    @Test fun perPackageEnabledVerdicts() {
        val out = "Package com.android.vending new state: disabled-user\n"
        assertEquals(setOf("com.android.vending"), PmBatch.enabledOk(ShellResult(0, out), listOf("com.android.vending"), false))
        assertTrue(PmBatch.enabledOk(ShellResult(0, out), listOf("com.android.vending"), true).isEmpty())
    }
}
