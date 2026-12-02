package com.alvarotc.sleepnfc.core

object PackageNames {
    private val valid = Regex("^[a-zA-Z0-9_.]+$")
    fun isValid(name: String): Boolean = valid.matches(name)
}

/** Builds the fixed shell strings. Package names are validated here; nothing else is ever interpolated. */
object PmCommands {
    const val RC_MARKER = "__rc="

    /** Split result: commands to run, and names rejected by validation (reported as failed, never run). */
    data class Built(val command: String?, val packages: List<String>, val rejected: List<String>)

    /** `pm suspend|unsuspend` for all valid [packages] in one call. */
    fun suspend(packages: Collection<String>, suspended: Boolean): Built =
        build("pm ${if (suspended) "suspend" else "unsuspend"} --user 0", packages)

    /** `pm disable-user|enable` for [packages]. */
    fun enabled(packages: Collection<String>, enabled: Boolean): Built =
        build(if (enabled) "pm enable --user 0" else "pm disable-user --user 0", packages)

    private fun build(prefix: String, packages: Collection<String>): Built {
        val (ok, bad) = packages.sorted().distinct().partition(PackageNames::isValid)
        val cmd = if (ok.isEmpty()) null else "$prefix ${ok.joinToString(" ")}; echo $RC_MARKER\$?"
        return Built(cmd, ok, bad)
    }
}

/**
 * ADB destination for a shell command. Built by hand on purpose: libadb's `openStream(SHELL, cmd)` wraps any argument
 * containing a space in quotes, so `sh` looks for a program literally named "pm suspend ...". Only strings from
 * [PmCommands] (validated package names) or fixed literals may be passed here.
 */
object AdbShell {
    fun destination(command: String): String = "shell:$command"

    private val rcLine = Regex("__rc=\\d+\\r?\\n")

    /** True once the `echo __rc=$?` line of a [PmCommands] command has been fully received. */
    fun hasExitCode(output: String): Boolean = rcLine.containsMatchIn(output)

    /**
     * Reads a shell stream to its end. libadb reports a normal end as `IOException("Stream closed.")` when the peer's
     * close arrives while a read is waiting, and as -1 when it arrives first: both are the end of output once the stream
     * is closed. An IOException on a stream that is still open is a real failure and is rethrown. Completeness is
     * checked by the caller through the `__rc=` sentinel.
     */
    fun readToEnd(read: (ByteArray) -> Int, isComplete: ((String) -> Boolean)? = null, isClosed: () -> Boolean): String {
        val out = java.io.ByteArrayOutputStream()
        val chunk = ByteArray(4096)
        try {
            while (true) {
                val n = read(chunk)
                if (n < 0) break
                out.write(chunk, 0, n)
                // libadb 3.1.1 can block forever on the read after the last chunk: never read again once complete.
                if (isComplete != null && isComplete(out.toString(Charsets.UTF_8.name()))) break
            }
        } catch (e: java.io.IOException) {
            if (!isClosed()) throw e
        }
        return out.toString(Charsets.UTF_8.name())
    }
}

/** Splits raw shell output into the text and the exit code from the `__rc=` sentinel (missing = -1). */
data class ShellResult(val code: Int, val output: String) {
    companion object {
        fun parse(raw: String): ShellResult {
            val i = raw.lastIndexOf(PmCommands.RC_MARKER)
            if (i < 0) return ShellResult(-1, raw)
            val code = raw.substring(i + PmCommands.RC_MARKER.length).trim().toIntOrNull() ?: -1
            return ShellResult(code, raw.substring(0, i))
        }
    }
}

/** Per-package verdicts for a batched pm call. */
object PmBatch {
    private val suspendedLine = Regex("package\\s+(\\S+)\\s+new suspended state:\\s*(true|false)")
    private val enabledLine = Regex("package\\s+(\\S+)\\s+new state:\\s*([a-z-]+)")

    /** Packages with a matching success line. Everything else must be retried one by one. */
    fun suspendedOk(result: ShellResult, packages: List<String>, suspended: Boolean): Set<String> {
        if (hasError(result)) return emptySet()
        val seen = suspendedLine.findAll(result.output.lowercase())
            .filter { it.groupValues[2] == suspended.toString() }
            .map { it.groupValues[1] }.toSet()
        return packages.filter { it.lowercase() in seen }.toSet()
    }

    fun enabledOk(result: ShellResult, packages: List<String>, enabled: Boolean): Set<String> {
        if (hasError(result)) return emptySet()
        val want = if (enabled) "enabled" else "disabled-user"
        val seen = enabledLine.findAll(result.output.lowercase())
            .filter { it.groupValues[2] == want }.map { it.groupValues[1] }.toSet()
        return packages.filter { it.lowercase() in seen }.toSet()
    }

    // A non-zero code or any error text in a batch means we cannot trust unlabelled lines; per-line success still counts
    // only when the exit code is clean, so a partially failed batch is re-run package by package.
    private fun hasError(r: ShellResult) = r.code != 0
}
