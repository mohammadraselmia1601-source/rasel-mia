package com.example.ir

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.ConsumerIrManager
import android.os.Build
import com.example.model.IrCompatibilityStatus
import com.example.model.IrHardwareInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Abstraction for infrared hardware transmission.
 * Allows future external USB-C / OTG / BLE IR bridge adapters to plug in
 * alongside Android's native ConsumerIrManager without changing upper layers.
 */
interface IrTransmitter {
    fun inspectHardware(): IrHardwareInfo
    suspend fun transmit(
        frequencyHz: Int,
        patternMicros: IntArray,
        repeats: Int = 0,
        interFrameGapMicros: Int = 12_000,
    ): Result<IrTransmissionReport>
}

data class IrTransmissionReport(
    val actualFrequencyHz: Int,
    val framesSent: Int,
    val totalPulseElements: Int,
    val totalDurationMicros: Long,
)

class IrHardwareUnavailableException(message: String) : IllegalStateException(message)

class IrUnsupportedFrequencyException(
    val requestedHz: Int,
    val supportedRanges: List<IntRange>,
) : IllegalArgumentException(
    "Carrier frequency ${requestedHz}Hz is outside hardware-supported ranges."
)

class AndroidConsumerIrTransmitter(
    private val context: Context,
) : IrTransmitter {

    private val transmissionMutex = Mutex()

    private val consumerIrManager: ConsumerIrManager? by lazy {
        context.getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager
    }

    override fun inspectHardware(): IrHardwareInfo {
        val packageManager = context.packageManager
        val hasFeature = packageManager.hasSystemFeature(PackageManager.FEATURE_CONSUMER_IR)
        val manager = consumerIrManager
        val hasEmitter = try {
            manager?.hasIrEmitter() == true
        } catch (_: Throwable) {
            false
        }

        val ranges: List<IntRange> = if (hasEmitter && manager != null) {
            try {
                manager.carrierFrequencies?.map { it.minFrequency..it.maxFrequency }.orEmpty()
            } catch (_: Throwable) {
                emptyList()
            }
        } else {
            emptyList()
        }

        val status = when {
            !hasFeature || manager == null || !hasEmitter -> IrCompatibilityStatus.NO_IR_HARDWARE
            ranges.isNotEmpty() && ranges.none { 38_000 in it } ->
                IrCompatibilityStatus.UNSUPPORTED_FREQUENCY
            else -> IrCompatibilityStatus.READY
        }

        val summary = when (status) {
            IrCompatibilityStatus.READY ->
                "Built-in Consumer IR blaster detected and ready for 38 kHz transmission."
            IrCompatibilityStatus.NO_IR_HARDWARE ->
                "No built-in infrared emitter detected. This device cannot transmit IR commands directly to your AC."
            IrCompatibilityStatus.UNSUPPORTED_FREQUENCY ->
                "IR emitter detected, but standard 38 kHz AC carrier is outside reported ranges."
            IrCompatibilityStatus.SERVICE_ERROR ->
                "ConsumerIrManager service error occurred."
        }

        return IrHardwareInfo(
            manufacturer = Build.MANUFACTURER.orEmpty().ifBlank { "Unknown" },
            model = Build.MODEL.orEmpty().ifBlank { "Unknown" },
            androidVersion = Build.VERSION.RELEASE ?: "Unknown",
            sdkInt = Build.VERSION.SDK_INT,
            hasConsumerIrFeature = hasFeature,
            hasIrEmitter = hasEmitter,
            supportedFrequenciesHz = ranges,
            compatibilityStatus = status,
            statusSummary = summary,
            externalAdapterArchitectureNote =
                "Wi-Fi or Bluetooth alone cannot control an IR-only AC. Future external USB-C OTG / network IR bridge adapters can implement the IrTransmitter interface.",
        )
    }

    override suspend fun transmit(
        frequencyHz: Int,
        patternMicros: IntArray,
        repeats: Int,
        interFrameGapMicros: Int,
    ): Result<IrTransmissionReport> = withContext(Dispatchers.IO) {
        transmissionMutex.withLock {
            try {
                if (patternMicros.isEmpty()) {
                    return@withLock Result.failure(
                        IllegalArgumentException("IR pulse pattern cannot be empty.")
                    )
                }
                if (patternMicros.any { it <= 0 }) {
                    return@withLock Result.failure(
                        IllegalArgumentException("All IR mark/space durations must be > 0 µs.")
                    )
                }

                val hardware = inspectHardware()
                if (hardware.compatibilityStatus == IrCompatibilityStatus.NO_IR_HARDWARE) {
                    return@withLock Result.failure(
                        IrHardwareUnavailableException(
                            "No built-in IR blaster hardware (FEATURE_CONSUMER_IR unavailable). Command was encoded only and NOT transmitted."
                        )
                    )
                }

                val manager = consumerIrManager
                    ?: return@withLock Result.failure(
                        IrHardwareUnavailableException("ConsumerIrManager system service is unavailable.")
                    )

                val supportedRanges = hardware.supportedFrequenciesHz
                val resolvedFrequency = resolveFrequency(frequencyHz, supportedRanges)
                    ?: return@withLock Result.failure(
                        IrUnsupportedFrequencyException(frequencyHz, supportedRanges)
                    )

                val clampedRepeats = repeats.coerceIn(0, 3)
                val fullPattern = if (clampedRepeats == 0) {
                    patternMicros
                } else {
                    buildRepeatedPattern(
                        basePattern = patternMicros,
                        repeats = clampedRepeats,
                        gapMicros = interFrameGapMicros.coerceAtLeast(5_000),
                    )
                }

                manager.transmit(resolvedFrequency, fullPattern)

                val totalDuration = fullPattern.sumOf { it.toLong() }
                Result.success(
                    IrTransmissionReport(
                        actualFrequencyHz = resolvedFrequency,
                        framesSent = 1 + clampedRepeats,
                        totalPulseElements = fullPattern.size,
                        totalDurationMicros = totalDuration,
                    )
                )
            } catch (e: SecurityException) {
                Result.failure(
                    SecurityException("TRANSMIT_IR permission denied by system: ${e.message}", e)
                )
            } catch (e: Throwable) {
                Result.failure(e)
            }
        }
    }

    private fun resolveFrequency(requestedHz: Int, ranges: List<IntRange>): Int? {
        if (ranges.isEmpty()) return requestedHz
        if (ranges.any { requestedHz in it }) return requestedHz
        // Pick closest supported frequency only if within reasonable +/- 3kHz IR receiver tolerance
        val closest = ranges.flatMap { listOf(it.first, it.last) }
            .minByOrNull { kotlin.math.abs(it - requestedHz) } ?: return null
        return if (kotlin.math.abs(closest - requestedHz) <= 3_000) closest else null
    }

    private fun buildRepeatedPattern(
        basePattern: IntArray,
        repeats: Int,
        gapMicros: Int,
    ): IntArray {
        val frameSizeWithGap = basePattern.size + if (basePattern.size % 2 == 0) 0 else 1
        val result = ArrayList<Int>(frameSizeWithGap * (repeats + 1))
        for (r in 0..repeats) {
            for (i in basePattern.indices) {
                if (i == basePattern.lastIndex && basePattern.size % 2 == 0 && r < repeats) {
                    // Extend trailing space to include inter-frame gap before next header mark
                    result.add(basePattern[i] + gapMicros)
                } else {
                    result.add(basePattern[i])
                }
            }
            if (basePattern.size % 2 != 0 && r < repeats) {
                // Base pattern ended with a mark; append space gap
                result.add(gapMicros)
            }
        }
        return result.toIntArray()
    }
}
