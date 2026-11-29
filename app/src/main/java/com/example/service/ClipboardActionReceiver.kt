package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ClipboardActionReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_CLIPBOARD_PLAY = "com.example.action.CLIPBOARD_PLAY"
        const val ACTION_CLIPBOARD_SUMMARIZE = "com.example.action.CLIPBOARD_SUMMARIZE"
        const val ACTION_CLIPBOARD_EXPORT = "com.example.action.CLIPBOARD_EXPORT"
        const val ACTION_STOP_MONITOR = "com.example.action.STOP_CLIPBOARD_MONITOR"
        const val EXTRA_ARTICLE_ID = "extra_article_id"
    }

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val articleId = intent.getLongExtra(EXTRA_ARTICLE_ID, -1L)

        when (action) {
            ACTION_CLIPBOARD_PLAY -> {
                if (articleId != -1L) {
                    ClipboardArticleSaver.playArticle(context, articleId)
                }
            }
            ACTION_CLIPBOARD_SUMMARIZE -> {
                if (articleId != -1L) {
                    ClipboardArticleSaver.summarizeArticle(context, articleId)
                }
            }
            ACTION_CLIPBOARD_EXPORT -> {
                if (articleId != -1L) {
                    ClipboardArticleSaver.exportArticle(context, articleId)
                }
            }
            ACTION_STOP_MONITOR -> {
                ClipboardMonitorService.stop(context)
            }
        }
    }
}
