package com.alvarotc.sleepnfc.adb

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import com.alvarotc.sleepnfc.core.NsdService
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Blocking mDNS lookup of one `_adb-tls-*._tcp` service on this device. Call off the main thread. */
class NsdDiscovery(context: Context) {
    private val nsd = context.applicationContext.getSystemService(Context.NSD_SERVICE) as NsdManager

    /** Addresses of this phone's own interfaces, as text without scope ids. */
    fun localAddresses(): Set<String> = runCatching {
        NetworkInterface.getNetworkInterfaces().toList()
            .flatMap { it.inetAddresses.toList() }
            .mapNotNull { it.hostAddress?.substringBefore('%') }.toSet()
    }.getOrDefault(emptySet())

    /** [type] is `adb-tls-connect` or `adb-tls-pairing`. Returns null on timeout. */
    fun find(type: String, timeoutMs: Long, pick: (List<NsdService>) -> NsdService?): NsdService? {
        val found = LinkedHashMap<String, NsdService>()
        val queue = ArrayDeque<NsdServiceInfo>()
        val done = CountDownLatch(1)
        var result: NsdService? = null
        var resolving = false
        val lock = Object()

        fun resolveNext() {
            val next = synchronized(lock) {
                if (resolving || queue.isEmpty()) return
                resolving = true
                queue.removeFirst()
            }
            nsd.resolveService(next, object : NsdManager.ResolveListener {
                override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {
                    synchronized(lock) { resolving = false }
                    resolveNext()
                }

                override fun onServiceResolved(info: NsdServiceInfo) {
                    val host = info.host?.hostAddress?.substringBefore('%')
                    synchronized(lock) {
                        resolving = false
                        if (host != null) found[info.serviceName] = NsdService(info.serviceName, host, info.port)
                        pick(found.values.toList())?.let { result = it; done.countDown() }
                    }
                    resolveNext()
                }
            })
        }

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) = Unit
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) = done.countDown()
            override fun onDiscoveryStopped(serviceType: String) = Unit
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            override fun onServiceFound(info: NsdServiceInfo) {
                synchronized(lock) { queue.addLast(info) }
                resolveNext()
            }

            override fun onServiceLost(info: NsdServiceInfo) {
                synchronized(lock) { found.remove(info.serviceName) }
            }
        }
        nsd.discoverServices("_$type._tcp", NsdManager.PROTOCOL_DNS_SD, listener)
        try {
            done.await(timeoutMs, TimeUnit.MILLISECONDS)
        } finally {
            runCatching { nsd.stopServiceDiscovery(listener) }
        }
        return synchronized(lock) { result }
    }

    companion object {
        /** True when something accepts a TCP connection on [service] (drops stale records of a restarted daemon). */
        fun isListening(service: NsdService): Boolean =
            listOf("127.0.0.1", service.host).any { host ->
                runCatching { Socket().use { it.connect(InetSocketAddress(host, service.port), 500) } }.isSuccess
            }
    }
}
