package com.example.dabe

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*

class BotService : Service() {

    private var serviceScope = CoroutineScope(Dispatchers.IO + Job())
    private var botClient: TelegramBotClient? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        val notification = NotificationCompat.Builder(this, "dabe_channel")
            .setContentTitle("Dabe Bot Service")
            .setContentText("Running in background")
            .setSmallIcon(R.mipmap.ic_launcher)
            .build()
        startForeground(1, notification)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val prefs = getSharedPreferences("dabe_prefs", Context.MODE_PRIVATE)
        val token = prefs.getString("telegram_token", "") ?: ""
        val allowedUserId = prefs.getString("telegram_user_id", "") ?: ""
        val apiKey = prefs.getString("openai_key", "") ?: ""
        val baseUrl = prefs.getString("base_url", "https://api.openai.com/v1") ?: ""
        val model = prefs.getString("model", "gpt-4o") ?: ""
        val systemPrompt = prefs.getString("system_prompt", "") ?: ""

        if (token.isNotEmpty() && apiKey.isNotEmpty() && allowedUserId.isNotEmpty()) {
            serviceScope.cancel()
            serviceScope = CoroutineScope(Dispatchers.IO + Job())
            botClient = TelegramBotClient(token, allowedUserId, apiKey, baseUrl, model, systemPrompt, this)
            serviceScope.launch {
                botClient?.startPolling()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "dabe_channel",
                "Bot Service Channel",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }
}
