package com.alvarotc.sleepnfc

import com.alvarotc.sleepnfc.core.PmOutput
import kotlin.system.exitProcess

/** Runs inside the Shizuku server process with shell uid. */
class ShellService : IUserService.Stub() {
    override fun destroy() {
        exitProcess(0)
    }

    override fun setSuspended(packages: Array<String>, suspended: Boolean): Array<String> =
        packages.filterNot { run(it, suspended) }.toTypedArray()

    override fun setEnabled(packages: Array<String>, enabled: Boolean): Array<String> =
        packages.filterNot { runPm(it, if (enabled) "enable" else "disable-user") { code, out ->
            PmOutput.enabledSucceeded(code, out, enabled)
        } }.toTypedArray()

    private fun run(pkg: String, suspended: Boolean): Boolean =
        runPm(pkg, if (suspended) "suspend" else "unsuspend") { code, out -> PmOutput.succeeded(code, out, suspended) }

    private fun runPm(pkg: String, verb: String, check: (Int, String) -> Boolean): Boolean = try {
        val process = ProcessBuilder("pm", verb, "--user", "0", pkg)
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().readText()
        check(process.waitFor(), output)
    } catch (e: Exception) {
        false
    }
}
