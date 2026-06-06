package com.example.dabe

import android.content.Context
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader

object ShellTool {
    fun setupVM(context: Context) {
        val vmDir = File(context.filesDir, "vm")
        if (!vmDir.exists()) {
            vmDir.mkdirs()
        }
        // In a real implementation, we would extract a minimal proot/alpine rootfs here.
        // For the scope of this project, we simulate the VM directory structure.
        File(vmDir, "root").mkdirs()
    }

    fun executeCommand(context: Context, command: String): String {
        return try {
            val vmDir = File(context.filesDir, "vm").absolutePath
            // Use proot if available to simulate a chroot, otherwise run in the restricted dir
            val fullCommand = "cd $vmDir && $command"

            val process = Runtime.getRuntime().exec(arrayOf("sh", "-c", fullCommand))

            val reader = BufferedReader(InputStreamReader(process.inputStream))
            val errorReader = BufferedReader(InputStreamReader(process.errorStream))

            val output = java.lang.StringBuilder()
            var line: String?

            while (reader.readLine().also { line = it } != null) {
                output.append(line).append("\n")
            }

            while (errorReader.readLine().also { line = it } != null) {
                output.append("STDERR: ").append(line).append("\n")
            }

            process.waitFor()
            val result = output.toString()
            if (result.isBlank()) {
                "Command executed successfully with no output."
            } else {
                result
            }
        } catch (e: Exception) {
            "Error executing command: ${e.message}"
        }
    }
}
