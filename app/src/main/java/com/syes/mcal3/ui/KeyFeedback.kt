package com.syes.mcal3.ui

import android.content.Context
import android.media.AudioManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibratorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.syes.mcal3.domain.settings.HapticStrength

enum class FeedbackKind { Key, Delete, Confirm, LongPress, Tick }

/** Haptics and key clicks, following the user's settings in the app (not only the system's). */
@Stable
class KeyFeedback(context: Context, private val haptics: HapticStrength, private val sounds: Boolean) {
    private val vibrator = context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    private val audio = context.getSystemService(AudioManager::class.java)
    private val touch = VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH)

    fun perform(kind: FeedbackKind) {
        if (sounds && kind != FeedbackKind.Tick) {
            audio?.playSoundEffect(
                when (kind) {
                    FeedbackKind.Delete -> AudioManager.FX_KEYPRESS_DELETE
                    FeedbackKind.Confirm -> AudioManager.FX_KEYPRESS_RETURN
                    else -> AudioManager.FX_KEYPRESS_STANDARD
                },
                SOUND_VOLUME,
            )
        }
        val effect = when (haptics) {
            HapticStrength.Off -> return
            HapticStrength.Light -> if (kind == FeedbackKind.LongPress) VibrationEffect.EFFECT_CLICK else VibrationEffect.EFFECT_TICK
            HapticStrength.Medium -> when (kind) {
                FeedbackKind.Tick -> VibrationEffect.EFFECT_TICK
                FeedbackKind.LongPress -> VibrationEffect.EFFECT_HEAVY_CLICK
                else -> VibrationEffect.EFFECT_CLICK
            }
            HapticStrength.Strong -> when (kind) {
                FeedbackKind.Tick -> VibrationEffect.EFFECT_CLICK
                FeedbackKind.Confirm -> VibrationEffect.EFFECT_DOUBLE_CLICK
                else -> VibrationEffect.EFFECT_HEAVY_CLICK
            }
        }
        vibrator?.vibrate(VibrationEffect.createPredefined(effect), touch)
    }

    private companion object {
        const val SOUND_VOLUME = 0.5f
    }
}

@Composable
fun rememberKeyFeedback(haptics: HapticStrength, sounds: Boolean): KeyFeedback {
    val context = LocalContext.current
    return remember(context, haptics, sounds) { KeyFeedback(context, haptics, sounds) }
}
