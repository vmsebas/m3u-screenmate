package com.m3u.data.service.internal

import android.media.audiofx.DynamicsProcessing
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import timber.log.Timber

/**
 * Screenmate (coche): "modo noche" del sonido, siempre activo.
 *
 * Un compresor suave iguala el volumen: los anuncios y los golpes fuertes no pegan
 * subidones y los diálogos flojos se oyen mejor. Un limitador final evita picos.
 * Se aplica solo al sonido de esta app (su sesión de audio), no al resto del coche.
 */
@OptIn(UnstableApi::class)
internal object ScreenmateAudio {
    private val timber = Timber.tag("ScreenmateAudio")
    private var effect: DynamicsProcessing? = null
    private var sessionId: Int = 0

    fun attach(player: ExoPlayer) {
        player.addAnalyticsListener(object : AnalyticsListener {
            override fun onAudioSessionIdChanged(
                eventTime: AnalyticsListener.EventTime,
                audioSessionId: Int,
            ) {
                apply(audioSessionId)
            }
        })
        apply(player.audioSessionId)
    }

    @Synchronized
    private fun apply(newSessionId: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        if (newSessionId == 0 || newSessionId == sessionId) return
        release()
        runCatching {
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                /* channelCount = */ 2,
                /* preEqInUse = */ false, /* preEqBandCount = */ 0,
                /* mbcInUse = */ true, /* mbcBandCount = */ 1,
                /* postEqInUse = */ false, /* postEqBandCount = */ 0,
                /* limiterInUse = */ true,
            ).build()
            val dp = DynamicsProcessing(0, newSessionId, config)
            // Compresor: por encima de -24 dB reduce 3:1, y sube +6 dB lo flojo.
            dp.setMbcBandAllChannelsTo(
                0,
                DynamicsProcessing.MbcBand(
                    /* enabled = */ true,
                    /* cutoffFrequency = */ 20_000f,
                    /* attackTime = */ 5f,
                    /* releaseTime = */ 120f,
                    /* ratio = */ 3f,
                    /* threshold = */ -24f,
                    /* kneeWidth = */ 6f,
                    /* noiseGateThreshold = */ -90f,
                    /* expanderRatio = */ 1f,
                    /* preGain = */ 0f,
                    /* postGain = */ 6f,
                )
            )
            // Limitador: que nada pase de -2 dB.
            dp.setLimiterAllChannelsTo(
                DynamicsProcessing.Limiter(
                    /* inUse = */ true,
                    /* enabled = */ true,
                    /* linkGroup = */ 0,
                    /* attackTime = */ 1f,
                    /* releaseTime = */ 60f,
                    /* ratio = */ 10f,
                    /* threshold = */ -2f,
                    /* postGain = */ 0f,
                )
            )
            dp.enabled = true
            effect = dp
            sessionId = newSessionId
            timber.d("modo noche activo en la sesión $newSessionId")
        }.onFailure { timber.w(it, "no se pudo activar el modo noche") }
    }

    @Synchronized
    fun release() {
        runCatching { effect?.release() }
        effect = null
        sessionId = 0
    }
}
