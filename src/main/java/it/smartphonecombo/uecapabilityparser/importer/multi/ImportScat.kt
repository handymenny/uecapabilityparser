package it.smartphonecombo.uecapabilityparser.importer.multi

import it.smartphonecombo.uecapabilityparser.extension.deleteIgnoreException
import it.smartphonecombo.uecapabilityparser.extension.toInputSource
import it.smartphonecombo.uecapabilityparser.io.FileInputSource
import it.smartphonecombo.uecapabilityparser.io.InputSource
import it.smartphonecombo.uecapabilityparser.model.LogType
import it.smartphonecombo.uecapabilityparser.util.Config
import it.smartphonecombo.uecapabilityparser.util.MultiParsing
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val DEFAULT_TIMEOUT_SECONDS = 300L

object ImportScat : ImportMultiCapabilities {

    override fun parse(input: InputSource): MultiParsing = parse(input, LogType.QMDL)

    fun parse(input: InputSource, type: LogType): MultiParsing {
        var tempLogFile: File? = null
        var tempPcapFile: File? = null
        var process: Process? = null
        try {
            val extension = type.name.lowercase()
            val scatVendor = if (type == LogType.SDM) "sec" else "qc"

            val logFilePath =
                if (input is FileInputSource) {
                    // Don't need to store it in temp
                    input.file.path
                } else {
                    tempLogFile = File.createTempFile("SCAT-", ".$extension")
                    input.inputStream().use {
                        Files.copy(it, tempLogFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
                    }
                    tempLogFile.path
                }

            tempPcapFile = File.createTempFile("PCAP-", ".pcap")

            // only RRC packets are parsed, skip IP and NAS ones
            val args =
                mutableListOf(
                    "scat",
                    "-t",
                    scatVendor,
                    "-d",
                    logFilePath,
                    "-F",
                    tempPcapFile.path,
                    "-L",
                    "rrc",
                )

            if (type != LogType.SDM) {
                args.add("-C")
                args.add("--cacombos")
                args.add("--disable-crc-check")
            }
            val builder = ProcessBuilder(args)

            val redirectIO =
                if (debug) ProcessBuilder.Redirect.INHERIT else ProcessBuilder.Redirect.DISCARD

            builder.redirectError(redirectIO)
            builder.redirectOutput(redirectIO)
            process = builder.start()
            val timeout = Config["scatTimeout"]?.toLong() ?: DEFAULT_TIMEOUT_SECONDS
            val timedOut = !process.waitFor(timeout, TimeUnit.SECONDS)
            if (timedOut) killIfAlive(process)
            if (process.exitValue() != 0) {
                System.err.println("Warning: scat exit code ${process.exitValue()}")
            }

            // also read what scat wrote before failing or being stopped
            val pcapInput = tempPcapFile.toInputSource()
            val result = runCatching { ImportPcap.parse(pcapInput, type.name) }

            // the input may be fine if scat didn't have the time to write it
            if (timedOut && result.getOrNull()?.parsingList.isNullOrEmpty()) {
                throw TimeoutException("scat didn't exit within $timeout seconds")
            }
            return result.getOrThrow()
        } finally {
            // scat must have exited before its files are deleted
            process?.let { killIfAlive(it) }
            cleanup(tempLogFile, tempPcapFile)
        }
    }

    private fun killIfAlive(process: Process) {
        if (!process.isAlive) return

        process.descendants().forEach { it.destroyForcibly() }
        process.destroyForcibly().waitFor()
    }

    private fun cleanup(vararg files: File?) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                files.filterNotNull().forEach { it.deleteIgnoreException() }
            } catch (ex: Exception) {
                ex.printStackTrace()
            }
        }
    }

    // try-state 1 = ok, 0 = not found, -1 = too old
    fun isScatAvailable(): Int {
        try {
            var process =
                ProcessBuilder("scat", "-h").redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
            process.waitFor()

            // check if it's too old, scat < 1.3.0 doesn't have --version
            if (process.exitValue() == 0) {
                process =
                    ProcessBuilder("scat", "--version")
                        .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                        .start()

                process.waitFor()
                return if (process.exitValue() == 0) 1 else -1
            }
        } catch (_: Exception) {}
        return 0
    }
}
