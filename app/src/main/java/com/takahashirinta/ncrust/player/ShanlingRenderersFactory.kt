package com.takahashirinta.ncrust.player

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import java.nio.ByteBuffer

private const val TAG = "NcrustAudio"
// Only the M6 Pro (21) Nougat framework maps ENCODING_PCM_32BIT to 201.
// Do not use this literal on stock Android or confuse it with DSD (202).
private const val SHANLING_PCM32 = 201

@OptIn(UnstableApi::class)
internal class ShanlingRenderersFactory(context: Context) : DefaultRenderersFactory(context) {
    init {
        // Keep MediaCodec first for MP3/AAC. Media3 can select FFmpeg when no
        // platform renderer handles the input (notably FLAC on firmware 1.32).
        setExtensionRendererMode(EXTENSION_RENDERER_MODE_ON)
    }

    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean
    ): AudioSink? {
        if (!isM6Pro21(Build.DEVICE, Build.MODEL, Build.VERSION.SDK_INT)) {
            return super.buildAudioSink(context, enableFloatOutput, enableAudioTrackPlaybackParams)
        }
        // FFmpeg chooses 16-bit output unless the sink advertises direct float support.
        return DefaultAudioSink.Builder(context)
            .setEnableFloatOutput(true)
            .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
            .setAudioTrackProvider(ShanlingTrackProvider(context))
            .build()
    }
}

@OptIn(UnstableApi::class)
private class ShanlingTrackProvider(context: Context) : DefaultAudioSink.AudioTrackProvider {
    private val manager = context.getSystemService(AudioManager::class.java)

    override fun getAudioTrack(
        config: AudioSink.AudioTrackConfig,
        attributes: AudioAttributes,
        audioSessionId: Int
    ): AudioTrack {
        if (config.encoding == C.ENCODING_PCM_FLOAT &&
            config.channelConfig == AudioFormat.CHANNEL_OUT_STEREO &&
            !config.offload && !config.tunneling
        ) {
            try {
                if (hasWiredOutput()) {
                    createPcm32(config, attributes, audioSessionId)?.let { return it }
                }
            } catch (e: RuntimeException) {
                Log.w(TAG, "Shanling PCM32 unavailable, using standard output", e)
            }
        }
        return DefaultAudioSink.AudioTrackProvider.DEFAULT
            .getAudioTrack(config, attributes, audioSessionId)
    }

    private fun hasWiredOutput(): Boolean {
        val outputs = manager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS) ?: return false
        var wired = false
        for (device in outputs) {
            when (device.type) {
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> wired = true
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_ACCESSORY,
                AudioDeviceInfo.TYPE_HDMI, AudioDeviceInfo.TYPE_HDMI_ARC -> return false
            }
        }
        return wired
    }

    private fun createPcm32(
        config: AudioSink.AudioTrackConfig,
        attributes: AudioAttributes,
        session: Int
    ): AudioTrack? {
        val minimum = AudioTrack.getMinBufferSize(config.sampleRate, config.channelConfig, SHANLING_PCM32)
        if (minimum <= 0) return null
        val format = AudioFormat.Builder()
            .setSampleRate(config.sampleRate)
            .setChannelMask(config.channelConfig)
            .setEncoding(SHANLING_PCM32)
            .build()
        val track = Pcm32Track(
            attributes.audioAttributesV21.audioAttributes, format,
            maxOf(config.bufferSize, minimum), session
        )
        if (track.state != AudioTrack.STATE_INITIALIZED ||
            track.audioFormat != SHANLING_PCM32 || track.sampleRate != config.sampleRate
        ) {
            track.release()
            return null
        }
        Log.i(TAG, "Shanling PCM32 (201), " + config.sampleRate + " Hz")
        return track
    }
}

private class Pcm32Track(
    attributes: android.media.AudioAttributes,
    format: AudioFormat,
    bytes: Int,
    session: Int
) : AudioTrack(attributes, format, bytes, MODE_STREAM, session) {
    private val pcm32 = Pcm32Buffer()

    // Media3 writes non-tunneled PCM through this overload. Keep its clock,
    // session, focus and partial-write accounting intact.
    override fun write(audioData: ByteBuffer, sizeInBytes: Int, writeMode: Int): Int =
        pcm32.write(audioData, sizeInBytes) { data, count ->
            super.write(data, count, writeMode)
        }
}
