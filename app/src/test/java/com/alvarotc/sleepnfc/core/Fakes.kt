package com.alvarotc.sleepnfc.core

class InMemoryStore(var snapshot: Snapshot = Snapshot()) : StateStore {
    override suspend fun load(): Snapshot = snapshot
    override suspend fun save(snapshot: Snapshot) {
        this.snapshot = snapshot
    }
}

class FakeEnforcer : Enforcer {
    val calls = mutableListOf<String>()
    var suspended: Set<String> = emptySet()
    var installBlocked = false
    var hardeningOn = false
    var released = false
    var failing: Set<String> = emptySet()
    var throwOnLock = false

    override fun setLocked(locked: Boolean, packages: Set<String>): List<String> {
        if (throwOnLock) throw SecurityException("not owner")
        calls += "setLocked($locked,${packages.sorted()})"
        installBlocked = locked
        val ok = packages - failing
        suspended = if (locked) suspended + ok else suspended - packages
        return packages.filter { it in failing }.sorted()
    }

    override fun setHardening(enabled: Boolean) {
        calls += "setHardening($enabled)"
        hardeningOn = enabled
    }

    override fun release() {
        calls += "release"
        released = true
        hardeningOn = false
        installBlocked = false
        suspended = emptySet()
    }
}

val CARD = ByteArray(32) { it.toByte() }
val OTHER_CARD = ByteArray(32) { (it + 100).toByte() }
