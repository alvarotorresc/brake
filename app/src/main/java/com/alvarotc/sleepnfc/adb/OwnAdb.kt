package com.alvarotc.sleepnfc.adb

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.provider.Settings
import android.util.Log
import com.alvarotc.sleepnfc.core.AdbConnector
import com.alvarotc.sleepnfc.core.AdbShell
import com.alvarotc.sleepnfc.core.AdbEnv
import com.alvarotc.sleepnfc.core.AdbOutcome
import com.alvarotc.sleepnfc.core.ConnectResult
import com.alvarotc.sleepnfc.core.NsdFilter
import com.alvarotc.sleepnfc.core.PmCommands
import com.alvarotc.sleepnfc.core.PortResult
import io.github.muntashirakon.adb.AdbAuthenticationFailedException
import io.github.muntashirakon.adb.AdbPairingRequiredException
import io.github.muntashirakon.adb.AdbStream
import java.io.IOException
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicReference
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLProtocolException

/** Everything Android-side about our own wireless-debugging connection. */
class OwnAdb(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("own_adb", Context.MODE_PRIVATE)
    private val discovery = NsdDiscovery(app)
    val manager by lazy { SleepAdbManager(app) }
    private val env = AndroidEnv()
    private val connector = AdbConnector(env)

    @Volatile private var lastHost: String? = null

    /** True once a pairing was verified. Revoked keys show up as NeedsPairing on connect. */
    fun isPaired(): Boolean = prefs.getBoolean(PAIRED, false)
    fun markPaired(paired: Boolean) = prefs.edit().putBoolean(PAIRED, paired).apply()

    fun hasSecureSettings(): Boolean = env.canWriteSecureSettings()
    fun onWifi(): Boolean = env.onWifi()
    fun isConnected(): Boolean = runCatching { manager.isConnected }.getOrDefault(false)

    @Synchronized fun ensureConnected(): AdbOutcome {
        val cached = isConnected()
        return connector.ensureConnected().also { Log.i(TAG, "ensureConnected cached=$cached -> $it") }
    }

    /**
     * Runs one fixed shell command and returns its raw output. Throws IOException if the connection broke or the
     * command did not finish within [EXEC_TIMEOUT_MS] (libadb reads can block forever), so the caller reconnects.
     */
    @Synchronized fun exec(command: String): String {
        val verb = command.substringBefore(" --user") // "pm suspend", "id"...: never the package list or secrets
        val complete: ((String) -> Boolean)? = if (command.contains(PmCommands.RC_MARKER)) AdbShell::hasExitCode else null
        val stream = AtomicReference<AdbStream?>(null)
        val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "own-adb-exec").apply { isDaemon = true } }
        val task = worker.submit(Callable {
            manager.openStream(AdbShell.destination(command)).use { s ->
                stream.set(s)
                val input = s.openInputStream()
                AdbShell.readToEnd(input::read, complete, s::isClosed)
            }
        })
        try {
            val out = task.get(EXEC_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            Log.i(TAG, "exec '$verb' -> ${out.length} chars, tail='${out.takeLast(40).replace('\n', ' ')}'")
            return out
        } catch (e: TimeoutException) {
            Log.w(TAG, "exec '$verb' timed out")
            task.cancel(true) // interrupts libadb's wait; the worker's `use` then closes the stream
            runCatching { stream.get()?.close() }
            throw IOException("shell timeout")
        } catch (e: ExecutionException) {
            val cause = e.cause ?: e
            Log.w(TAG, "exec '$verb' threw", cause)
            throw if (cause is Exception) cause else e
        } finally {
            worker.shutdownNow()
        }
    }

    fun disconnect() = runCatching {
        Log.w(TAG, "disconnect", Throwable("caller"))
        manager.disconnect()
    }

    /** Boot helper: switches wireless debugging on when we are allowed to. No connection is made. */
    fun enableWirelessDebuggingIfPermitted() {
        if (env.canWriteSecureSettings() && !env.wirelessDebuggingEnabled()) env.setWirelessDebugging(true)
    }

    /** Waits for the pairing port. Blocking. */
    fun findPairingPort(timeoutMs: Long): Int? =
        discovery.find("adb-tls-pairing", timeoutMs) { list ->
            NsdFilter.pickLocal(list, discovery.localAddresses(), null)
        }?.port

    private inner class AndroidEnv : AdbEnv {
        private val cm = app.getSystemService(ConnectivityManager::class.java)

        override fun isConnected() = this@OwnAdb.isConnected()

        override fun onWifi(): Boolean = cm.allNetworks.any {
            cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        }

        override fun canWriteSecureSettings() =
            app.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

        override fun wirelessDebuggingEnabled() =
            Settings.Global.getInt(app.contentResolver, ADB_WIFI_ENABLED, 0) == 1

        override fun setWirelessDebugging(enabled: Boolean) {
            runCatching { Settings.Global.putInt(app.contentResolver, ADB_WIFI_ENABLED, if (enabled) 1 else 0) }
        }

        override fun disableAuthTimeout() {
            runCatching {
                if (Settings.Global.getLong(app.contentResolver, ADB_ALLOWED_TIME, -1L) != 0L) {
                    Settings.Global.putLong(app.contentResolver, ADB_ALLOWED_TIME, 0L)
                }
            }
        }

        override fun discoverPort(timeoutMs: Long): PortResult {
            val locals = discovery.localAddresses()
            val s = discovery.find("adb-tls-connect", timeoutMs) { list ->
                NsdFilter.pickLocal(list, locals, null, NsdDiscovery::isListening)
            } ?: return PortResult.Timeout
            lastHost = s.host
            return PortResult.Found(s.port)
        }

        override fun connect(port: Int): ConnectResult {
            var last: ConnectResult = ConnectResult.Error("no route")
            for (host in listOfNotNull("127.0.0.1", lastHost).distinct()) {
                last = try {
                    val ok = manager.connect(host, port)
                    Log.i(TAG, "connect $host:$port -> $ok (connected=${isConnected()})")
                    if (ok) return ConnectResult.Ok
                    ConnectResult.Error("connection refused")
                } catch (e: AdbAuthenticationFailedException) {
                    return ConnectResult.AuthRejected
                } catch (e: AdbPairingRequiredException) {
                    return ConnectResult.AuthRejected
                } catch (e: SSLHandshakeException) {
                    ConnectResult.AuthRejected
                } catch (e: SSLProtocolException) {
                    ConnectResult.AuthRejected
                } catch (e: Exception) {
                    Log.w(TAG, "Connect to $host:$port failed", e)
                    ConnectResult.Error(e.javaClass.simpleName)
                }
                if (last is ConnectResult.AuthRejected) return last
            }
            return last
        }

        override fun settle(ms: Long) = Thread.sleep(ms)
    }

    private companion object {
        const val TAG = "SleepAdb"
        const val EXEC_TIMEOUT_MS = 10_000L
        const val PAIRED = "paired"
        const val ADB_WIFI_ENABLED = "adb_wifi_enabled"
        const val ADB_ALLOWED_TIME = "adb_allowed_connection_time"
    }
}
