package com.alvarotc.sleepnfc.core

/** Why [AdbConnector.ensureConnected] did not end up connected. Every failure leaves the lock state untouched. */
sealed interface AdbOutcome {
    /** A live connection (cached or new). */
    data object Connected : AdbOutcome
    data object NoWifi : AdbOutcome

    /** Wireless debugging is off and we may not switch it on (no WRITE_SECURE_SETTINGS). */
    data object WirelessDebuggingOff : AdbOutcome

    /** We wrote adb_wifi_enabled=1 but Android turned it off again (Wi-Fi network not trusted for debugging). */
    data object WirelessDebuggingReverted : AdbOutcome

    /** No `_adb-tls-connect._tcp` service for this device showed up in time. */
    data object DiscoveryTimeout : AdbOutcome

    /** The daemon rejected our key (revoked or never paired). */
    data object NeedsPairing : AdbOutcome
    data class Failed(val detail: String) : AdbOutcome
}

sealed interface PortResult {
    data class Found(val port: Int) : PortResult
    data object Timeout : PortResult
}

sealed interface ConnectResult {
    data object Ok : ConnectResult
    data object AuthRejected : ConnectResult
    data class Error(val detail: String) : ConnectResult
}

/** Everything the state machine needs from Android. All calls block. */
interface AdbEnv {
    fun isConnected(): Boolean
    fun onWifi(): Boolean
    fun canWriteSecureSettings(): Boolean
    fun wirelessDebuggingEnabled(): Boolean
    fun setWirelessDebugging(enabled: Boolean)
    fun disableAuthTimeout()

    /** Waits up to [timeoutMs] for this device's TLS connect port. */
    fun discoverPort(timeoutMs: Long): PortResult
    fun connect(port: Int): ConnectResult

    /** Lets Android settle after a settings write (e.g. mDNS coming up). */
    fun settle(ms: Long)
}

/**
 * The one on-demand path used before every enforcement call. Pure: steps run in a fixed order and the first
 * failure stops everything after it.
 */
class AdbConnector(private val env: AdbEnv) {
    fun ensureConnected(): AdbOutcome {
        if (env.isConnected()) return AdbOutcome.Connected
        if (!env.onWifi()) return AdbOutcome.NoWifi
        val canWrite = env.canWriteSecureSettings()
        var justEnabled = false
        if (!env.wirelessDebuggingEnabled()) {
            if (!canWrite) return AdbOutcome.WirelessDebuggingOff
            env.setWirelessDebugging(true)
            env.settle(SETTLE_MS)
            if (!env.wirelessDebuggingEnabled()) return AdbOutcome.WirelessDebuggingReverted
            justEnabled = true
        }
        if (canWrite) env.disableAuthTimeout()
        val timeout = if (justEnabled) DISCOVERY_AFTER_ENABLE_MS else DISCOVERY_MS
        val port = when (val r = env.discoverPort(timeout)) {
            is PortResult.Found -> r.port
            PortResult.Timeout -> return AdbOutcome.DiscoveryTimeout
        }
        return when (val r = env.connect(port)) {
            ConnectResult.Ok -> AdbOutcome.Connected
            ConnectResult.AuthRejected -> AdbOutcome.NeedsPairing
            is ConnectResult.Error -> AdbOutcome.Failed(r.detail)
        }
    }

    companion object {
        const val DISCOVERY_MS = 8_000L
        const val DISCOVERY_AFTER_ENABLE_MS = 15_000L
        const val SETTLE_MS = 1_000L
    }
}

/** User-facing text for a failed connection. [unlocking] picks the verb. */
fun AdbOutcome.describe(unlocking: Boolean): String {
    val verb = if (unlocking) "unlock" else "lock"
    return when (this) {
        AdbOutcome.Connected -> "Connected."
        AdbOutcome.NoWifi -> "Connect to Wi-Fi to $verb."
        AdbOutcome.WirelessDebuggingOff -> "Turn on Wireless debugging (Developer options) to $verb."
        AdbOutcome.WirelessDebuggingReverted ->
            "Wireless debugging switched itself off. Turn it on once on this Wi-Fi network and allow it, then try again."
        AdbOutcome.DiscoveryTimeout -> "Wireless debugging didn't answer. Try again."
        AdbOutcome.NeedsPairing -> "SleepNFC lost its pairing. Pair again in Settings."
        is AdbOutcome.Failed -> "Could not reach Wireless debugging: $detail"
    }
}

class AdbUnavailableException(val outcome: AdbOutcome, unlocking: Boolean) :
    EnforcerUnavailableException(outcome.describe(unlocking))

/** An mDNS result for `_adb-tls-connect._tcp`. [host] is the resolved address text. */
data class NsdService(val name: String, val host: String, val port: Int)

object NsdFilter {
    /**
     * Picks this device's service among everything on the network: the host must be one of our own addresses
     * (loopback included) or the instance name must be `adb-<our serial>`; and the port must really be listening
     * ([isLive]), which drops stale records left by a restarted daemon. The last match wins.
     */
    fun pickLocal(
        found: List<NsdService>,
        localAddresses: Set<String>,
        serial: String?,
        isLive: (NsdService) -> Boolean = { true },
    ): NsdService? = found.lastOrNull { s ->
        s.port in 1..65535 && isLocal(s, localAddresses, serial) && isLive(s)
    }

    private fun isLocal(s: NsdService, local: Set<String>, serial: String?): Boolean {
        val host = s.host.substringBefore('%').removePrefix("/")
        if (host in local || host == "127.0.0.1" || host == "::1") return true
        return !serial.isNullOrBlank() && s.name.startsWith("adb-$serial")
    }
}

object PairingCode {
    /** Six digits, spaces tolerated. Null when it is not a valid pairing code. */
    fun parse(input: String): String? = input.filterNot { it.isWhitespace() }.takeIf { Regex("^[0-9]{6}$").matches(it) }
}
