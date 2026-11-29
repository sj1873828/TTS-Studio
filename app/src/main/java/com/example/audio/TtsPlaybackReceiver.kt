package com.example.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.ui.MainViewModel

class TtsPlaybackReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val vm = MainViewModel.instance
        val tts = TtsManager.getInstance(context)

        when (action) {
            TtsPlaybackNotificationHelper.ACTION_PREV_PARAGRAPH -> {
                if (vm != null) {
                    vm.previousParagraph()
                } else {
                    tts.previousParagraph()
                }
            }
            TtsPlaybackNotificationHelper.ACTION_TOGGLE_PLAY -> {
                if (vm != null) {
                    vm.togglePlayPauseTts()
                } else {
                    if (tts.state.value.playbackState == TtsPlaybackState.PLAYING) tts.pause() else tts.resume()
                }
            }
            TtsPlaybackNotificationHelper.ACTION_NEXT_PARAGRAPH -> {
                if (vm != null) {
                    vm.nextParagraph()
                } else {
                    tts.nextParagraph()
                }
            }
            TtsPlaybackNotificationHelper.ACTION_NEXT_ARTICLE -> {
                if (vm != null) {
                    vm.playNextArticleInPlaylist()
                } else {
                    tts.nextParagraph()
                }
            }
            TtsPlaybackNotificationHelper.ACTION_STOP -> {
                if (vm != null) {
                    vm.stopAllPlayback()
                } else {
                    tts.stop()
                }
                TtsPlaybackNotificationHelper.dismissNotification(context)
            }
        }
    }
}
