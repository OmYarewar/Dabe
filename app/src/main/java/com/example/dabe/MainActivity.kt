package com.example.dabe

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Initialize Skills Directory on App Startup
        SkillManager.getSkillsDir(this)

        // Initialize VM directory for shell tool
        ShellTool.setupVM(this)

        val prefs = getSharedPreferences("dabe_prefs", Context.MODE_PRIVATE)

        val etTelegramToken = findViewById<EditText>(R.id.etTelegramToken)
        val etTelegramUserId = findViewById<EditText>(R.id.etTelegramUserId)
        val etOpenAiKey = findViewById<EditText>(R.id.etOpenAiKey)
        val etBaseUrl = findViewById<EditText>(R.id.etBaseUrl)
        val etModel = findViewById<EditText>(R.id.etModel)
        val etSystemPrompt = findViewById<EditText>(R.id.etSystemPrompt)

        etTelegramToken.setText(prefs.getString("telegram_token", ""))
        etTelegramUserId.setText(prefs.getString("telegram_user_id", ""))
        etOpenAiKey.setText(prefs.getString("openai_key", ""))
        etBaseUrl.setText(prefs.getString("base_url", "https://api.openai.com/v1"))
        etModel.setText(prefs.getString("model", "gpt-4o"))
        etSystemPrompt.setText(prefs.getString("system_prompt", "You are an AI assistant that can control this Android device and a small Linux VM."))

        findViewById<Button>(R.id.btnSaveAndStart).setOnClickListener {
            prefs.edit().apply {
                putString("telegram_token", etTelegramToken.text.toString())
                putString("telegram_user_id", etTelegramUserId.text.toString())
                putString("openai_key", etOpenAiKey.text.toString())
                putString("base_url", etBaseUrl.text.toString())
                putString("model", etModel.text.toString())
                putString("system_prompt", etSystemPrompt.text.toString())
                apply()
            }

            val intent = Intent(this, BotService::class.java)
            startForegroundService(intent)
            Toast.makeText(this, "Bot Service Started", Toast.LENGTH_SHORT).show()
        }

        findViewById<Button>(R.id.btnAccessibility).setOnClickListener {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            startActivity(intent)
        }
    }
}
