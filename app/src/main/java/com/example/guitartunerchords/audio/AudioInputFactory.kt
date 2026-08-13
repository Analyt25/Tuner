package com.example.guitartunerchords.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder

enum class AudioInputProfile { AUTO, RAW, SENSITIVE, COMPATIBILITY }
enum class PcmEncoding { FLOAT, PCM_16 }

data class AudioDiagnostics(
    val profile: AudioInputProfile = AudioInputProfile.AUTO,
    val audioSource: Int = MediaRecorder.AudioSource.DEFAULT,
    val sampleRate: Int = 0,
    val encoding: PcmEncoding = PcmEncoding.PCM_16,
    val bufferSize: Int = 0,
    val dspWindowSize: Int = 0,
    val agcAvailable: Boolean = false,
    val agcEnabled: Boolean = false,
    val lastReadError: Int? = null
)

data class AudioInput(val record: AudioRecord, val diagnostics: AudioDiagnostics)

/** Opens exactly one candidate at a time and releases every failed candidate. */
class AudioInputFactory(private val context: Context) {
    fun create(requested: AudioInputProfile): AudioInput? {
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return null
        val sources = when (requested) {
            AudioInputProfile.RAW -> listOf(MediaRecorder.AudioSource.UNPROCESSED)
            AudioInputProfile.SENSITIVE -> listOf(MediaRecorder.AudioSource.MIC, MediaRecorder.AudioSource.VOICE_RECOGNITION)
            AudioInputProfile.COMPATIBILITY -> listOf(MediaRecorder.AudioSource.VOICE_RECOGNITION, MediaRecorder.AudioSource.MIC, MediaRecorder.AudioSource.DEFAULT)
            AudioInputProfile.AUTO -> buildList {
                if (context.packageManager.hasSystemFeature(PackageManager.FEATURE_AUDIO_PRO)) add(MediaRecorder.AudioSource.UNPROCESSED)
                add(MediaRecorder.AudioSource.VOICE_RECOGNITION); add(MediaRecorder.AudioSource.MIC); add(MediaRecorder.AudioSource.DEFAULT)
            }
        }
        for (source in sources.distinct()) {
            for (rate in intArrayOf(48_000, 44_100)) {
                for (encoding in listOf(AudioFormat.ENCODING_PCM_FLOAT, AudioFormat.ENCODING_PCM_16BIT)) {
                    val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, encoding)
                    if (min <= 0) continue
                    val buffer = maxOf(min * 2, 8_192)
                    val record = try { AudioRecord(source, rate, AudioFormat.CHANNEL_IN_MONO, encoding, buffer) } catch (_: Throwable) { null } ?: continue
                    if (record.state == AudioRecord.STATE_INITIALIZED) {
                        return AudioInput(record, AudioDiagnostics(requested, source, rate, if (encoding == AudioFormat.ENCODING_PCM_FLOAT) PcmEncoding.FLOAT else PcmEncoding.PCM_16, buffer))
                    }
                    record.release()
                }
            }
        }
        return null
    }
}
