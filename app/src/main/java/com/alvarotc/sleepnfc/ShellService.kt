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

    private fun run(pkg: String, suspended: Boolean): Boolean = try {
        val process = ProcessBuilder("pm", if (suspended) "suspend" else "unsuspend", "--user", "0", pkg)
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().readText()
        PmOutput.succeeded(process.waitFor(), output, suspended)
    } catch (e: Exception) {
        false
    }
}
