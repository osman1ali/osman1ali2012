package com.panasonic.rxed50remote.ir

import android.content.Context
import android.hardware.ConsumerIrManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

enum class TransmitMode {
    BUILTIN_IR,
    AUDIO_IR_STEREO, // 2 anti-parallel IR LEDs on 3.5mm/USB-C DAC: 18.35 kHz stereo anti-phase -> 36.7 kHz IR
    AUDIO_IR_MONO,   // 1 IR LED on 3.5mm/USB-C DAC: 18.35 kHz mono
    PREVIEW_ONLY
}

data class TransmitResult(
    val success: Boolean,
    val modeUsed: TransmitMode,
    val message: String
)

class IrTransmitter(context: Context) {

    private val consumerIr: ConsumerIrManager? =
        context.getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager
    private val audioManager: AudioManager? =
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    fun getMediaVolumePercent(): Int {
        val am = audioManager ?: return 100
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        return (cur * 100) / max
    }

    fun maximizeMediaVolume(): Boolean {
        val am = audioManager ?: return false
        return try {
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            am.setStreamVolume(AudioManager.STREAM_MUSIC, max, 0)
            true
        } catch (_: Exception) {
            false
        }
    }

    val hasBuiltInIr: Boolean
        get() = try {
            consumerIr?.hasIrEmitter() == true
        } catch (_: Exception) {
            false
        }

    fun getSupportedFrequenciesSummary(): String {
        val ranges = try {
            consumerIr?.carrierFrequencies
        } catch (_: Exception) {
            null
        } ?: return "غير متوفر"
        if (ranges.isEmpty()) return "غير متوفر"
        return ranges.joinToString(", ") { "${it.minFrequency / 1000}–${it.maxFrequency / 1000} kHz" }
    }

    fun transmit(
        mode: TransmitMode,
        carrierHz: Int,
        patternMicros: IntArray
    ): TransmitResult {
        return when (mode) {
            TransmitMode.BUILTIN_IR -> transmitBuiltIn(carrierHz, patternMicros)
            TransmitMode.AUDIO_IR_STEREO -> transmitViaAudio(carrierHz, patternMicros, stereoAntiPhase = true)
            TransmitMode.AUDIO_IR_MONO -> transmitViaAudio(carrierHz, patternMicros, stereoAntiPhase = false)
            TransmitMode.PREVIEW_ONLY -> TransmitResult(
                success = true,
                modeUsed = TransmitMode.PREVIEW_ONLY,
                message = "وضع المعاينة (بدون هاردوير IR)"
            )
        }
    }

    private fun transmitBuiltIn(carrierHz: Int, patternMicros: IntArray): TransmitResult {
        val ir = consumerIr
        if (ir == null || !hasBuiltInIr) {
            return TransmitResult(
                success = false,
                modeUsed = TransmitMode.BUILTIN_IR,
                message = "الهاتف لا يحتوي على مرسل IR داخلي (OnePlus 11 لا يدعم IR داخلي)"
            )
        }
        return try {
            ir.transmit(carrierHz, patternMicros)
            TransmitResult(
                success = true,
                modeUsed = TransmitMode.BUILTIN_IR,
                message = "تم الإرسال عبر IR الداخلي (${carrierHz / 1000.0} kHz)"
            )
        } catch (e: Exception) {
            TransmitResult(
                success = false,
                modeUsed = TransmitMode.BUILTIN_IR,
                message = "خطأ في الإرسال: ${e.message ?: "غير معروف"}"
            )
        }
    }

    /**
     * Generates an audio-modulated carrier for passive 3.5mm/USB-C IR LED adapters.
     * For two anti-parallel IR LEDs connected across L and R channels, an 18.35 kHz
     * anti-phase sine wave produces 36.7 kHz infrared optical pulses!
     */
    private fun transmitViaAudio(
        carrierHz: Int,
        patternMicros: IntArray,
        stereoAntiPhase: Boolean
    ): TransmitResult {
        return try {
            val sampleRate = 48000
            val audioFreq = (carrierHz / 2.0).coerceIn(15000.0, 22000.0)
            val totalMicros = patternMicros.sum().coerceAtLeast(1000)
            val totalSamples = ((totalMicros / 1_000_000.0) * sampleRate).roundToInt().coerceAtLeast(256)
            val pcm = ShortArray(totalSamples * 2) // Stereo 16-bit

            var sampleCursor = 0
            val twoPiF = 2.0 * PI * audioFreq / sampleRate

            for (i in patternMicros.indices) {
                val isMark = (i % 2 == 0)
                val durationSamples = ((patternMicros[i] / 1_000_000.0) * sampleRate).roundToInt()
                val endSample = (sampleCursor + durationSamples).coerceAtMost(totalSamples)

                if (isMark) {
                    for (s in sampleCursor until endSample) {
                        val v = (sin(twoPiF * s) * Short.MAX_VALUE).roundToInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                        val idx = s * 2
                        pcm[idx] = v
                        pcm[idx + 1] = if (stereoAntiPhase) (-v).toShort() else v
                    }
                }
                sampleCursor = endSample
            }

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(pcm, 0, pcm.size)
            track.play()
            val playMs = (totalMicros / 1000L) + 40L
            Thread {
                try {
                    Thread.sleep(playMs)
                    track.stop()
                    track.release()
                } catch (_: Exception) {
                }
            }.start()

            val volPct = getMediaVolumePercent()
            val volNote = if (volPct < 85) " (⚠ ارفع صوت الوسائط إلى 100% — الحالي $volPct%)" else ""

            TransmitResult(
                success = true,
                modeUsed = if (stereoAntiPhase) TransmitMode.AUDIO_IR_STEREO else TransmitMode.AUDIO_IR_MONO,
                message = "تم الإرسال عبر محول الصوت (${audioFreq.toInt()} Hz → ${carrierHz / 1000.0} kHz IR)$volNote"
            )
        } catch (e: Exception) {
            TransmitResult(
                success = false,
                modeUsed = if (stereoAntiPhase) TransmitMode.AUDIO_IR_STEREO else TransmitMode.AUDIO_IR_MONO,
                message = "تعذر الإرسال الصوتي: ${e.message ?: "غير معروف"}"
            )
        }
    }
}
