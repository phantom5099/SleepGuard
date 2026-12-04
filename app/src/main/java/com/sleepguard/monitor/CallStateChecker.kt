package com.sleepguard.monitor

import android.content.Context
import android.media.AudioManager
import android.os.Build

/**
 * 零敏感权限检测当前是否处于电话或微信/QQ/钉钉等语音视频通话中。
 */
class CallStateChecker(context: Context) {

    private val audioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    fun isInCallOrVoiceCommunication(): Boolean {
        val mode = runCatching { audioManager?.mode }.getOrNull() ?: return false
        val isScreening = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            mode == AudioManager.MODE_CALL_SCREENING
        return mode == AudioManager.MODE_IN_CALL ||
            mode == AudioManager.MODE_IN_COMMUNICATION ||
            mode == AudioManager.MODE_RINGTONE ||
            isScreening
    }
}
