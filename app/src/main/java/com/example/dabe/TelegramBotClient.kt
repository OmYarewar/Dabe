package com.example.dabe

import android.content.Context
import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

class TelegramBotClient(
    private val token: String,
    private val allowedUserId: String,
    private val apiKey: String,
    private val baseUrl: String,
    private val model: String,
    private val systemPrompt: String,
    private val context: Context
) {
    private val client = OkHttpClient()
    private val gson = Gson()
    private var lastUpdateId = 0L
    private val JSON = "application/json; charset=utf-8".toMediaType()

    // Memory handling: chat history per chatId
    private val chatHistory = mutableMapOf<Long, MutableList<JsonObject>>()

    // Coroutine scope for handling messages concurrently
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    suspend fun startPolling() {
        while (true) {
            try {
                val request = Request.Builder()
                    .url("https://api.telegram.org/bot$token/getUpdates?offset=${lastUpdateId + 1}&timeout=30")
                    .build()

                val response = client.newCall(request).execute()
                if (response.isSuccessful) {
                    val responseBody = response.body?.string()
                    if (responseBody != null) {
                        val json = gson.fromJson(responseBody, JsonObject::class.java)
                        if (json.get("ok").asBoolean) {
                            val result = json.getAsJsonArray("result")
                            for (element in result) {
                                val update = element.asJsonObject
                                val updateId = update.get("update_id").asLong
                                lastUpdateId = maxOf(lastUpdateId, updateId)

                                if (update.has("message")) {
                                    val message = update.getAsJsonObject("message")
                                    val from = message.getAsJsonObject("from")
                                    if (from != null && from.has("id")) {
                                        val userId = from.get("id").asString
                                        if (userId != allowedUserId) {
                                            Log.w("TelegramBotClient", "Unauthorized access attempt from user: $userId")
                                            continue // Ignore unauthorized messages
                                        }

                                        if (message.has("text")) {
                                            val text = message.get("text").asString
                                            val chatId = message.getAsJsonObject("chat").get("id").asLong
                                            // Process each message asynchronously
                                            scope.launch {
                                                handleMessage(chatId, text)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("TelegramBotClient", "Error polling", e)
                delay(5000)
            }
        }
    }

    private suspend fun handleMessage(chatId: Long, text: String) {
        if (text.startsWith("/")) {
            handleCommand(chatId, text)
            return
        }

        sendChatAction(chatId, "typing")

        val aiResponse = getAiResponse(chatId, text)
        sendMessage(chatId, aiResponse)
    }

    private fun handleCommand(chatId: Long, text: String) {
        val parts = text.split(" ")
        val command = parts[0]

        when (command) {
            "/new" -> {
                chatHistory.remove(chatId)
                sendMessage(chatId, "Memory cleared. Starting new conversation.")
            }
            "/model" -> {
                if (parts.size > 1) {
                    val newModel = parts[1]
                    val prefs = context.getSharedPreferences("dabe_prefs", Context.MODE_PRIVATE)
                    prefs.edit().putString("model", newModel).apply()
                    sendMessage(chatId, "Model changed to $newModel")
                } else {
                    val currentModel = context.getSharedPreferences("dabe_prefs", Context.MODE_PRIVATE).getString("model", model)
                    sendMessage(chatId, "Current model: $currentModel. Usage: /model <name>")
                }
            }
            else -> sendMessage(chatId, "Unknown command.")
        }
    }

    private fun sendChatAction(chatId: Long, action: String) {
        val json = """{"chat_id": $chatId, "action": "$action"}"""
        val request = Request.Builder()
            .url("https://api.telegram.org/bot$token/sendChatAction")
            .post(json.toRequestBody(JSON))
            .build()
        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {}
            override fun onResponse(call: Call, response: Response) {}
        })
    }

    private fun sendMessage(chatId: Long, text: String) {
        val json = JsonObject().apply {
            addProperty("chat_id", chatId)
            addProperty("text", text)
        }
        val request = Request.Builder()
            .url("https://api.telegram.org/bot$token/sendMessage")
            .post(json.toString().toRequestBody(JSON))
            .build()
        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {}
            override fun onResponse(call: Call, response: Response) {}
        })
    }

    private suspend fun getAiResponse(chatId: Long, userMessage: String): String {
        return try {
            val history = chatHistory.getOrPut(chatId) { mutableListOf() }

            // Add system prompt if empty
            if (history.isEmpty()) {
                val prefs = context.getSharedPreferences("dabe_prefs", Context.MODE_PRIVATE)
                val currentSysPrompt = prefs.getString("system_prompt", systemPrompt) ?: systemPrompt

                // Inject skills into system prompt
                val loadedSkills = SkillManager.loadSkills(context).joinToString("\n\n")
                val finalSysPrompt = if (loadedSkills.isNotBlank()) {
                    "$currentSysPrompt\n\nAvailable Skills:\n$loadedSkills"
                } else {
                    currentSysPrompt
                }

                val sysMsg = JsonObject().apply {
                    addProperty("role", "system")
                    addProperty("content", finalSysPrompt)
                }
                history.add(sysMsg)
            }

            val userMsg = JsonObject().apply {
                addProperty("role", "user")
                addProperty("content", userMessage)
            }
            history.add(userMsg)

            val messagesArray = JsonArray()
            history.forEach { messagesArray.add(it) }

            val prefs = context.getSharedPreferences("dabe_prefs", Context.MODE_PRIVATE)
            val currentModel = prefs.getString("model", model) ?: model

            val requestBody = JsonObject().apply {
                addProperty("model", currentModel)
                add("messages", messagesArray)

                // Define tools
                val toolsArray = JsonArray()

                // Shell command tool
                val shellTool = JsonObject().apply {
                    addProperty("type", "function")
                    val funcObj = JsonObject().apply {
                        addProperty("name", "execute_shell")
                        addProperty("description", "Execute a shell command in the app's Linux VM (sandbox)")
                        val paramsObj = JsonObject().apply {
                            addProperty("type", "object")
                            val propsObj = JsonObject().apply {
                                val cmdObj = JsonObject().apply {
                                    addProperty("type", "string")
                                    addProperty("description", "The shell command to execute")
                                }
                                add("command", cmdObj)
                            }
                            add("properties", propsObj)
                            val reqArray = JsonArray().apply { add("command") }
                            add("required", reqArray)
                        }
                        add("parameters", paramsObj)
                    }
                    add("function", funcObj)
                }
                toolsArray.add(shellTool)

                // Android Tap Tool
                val tapTool = JsonObject().apply {
                    addProperty("type", "function")
                    val funcObj = JsonObject().apply {
                        addProperty("name", "perform_tap")
                        addProperty("description", "Tap on the screen at given x, y coordinates")
                        val paramsObj = JsonObject().apply {
                            addProperty("type", "object")
                            val propsObj = JsonObject().apply {
                                add("x", JsonObject().apply { addProperty("type", "integer") })
                                add("y", JsonObject().apply { addProperty("type", "integer") })
                            }
                            add("properties", propsObj)
                            add("required", JsonArray().apply { add("x"); add("y") })
                        }
                        add("parameters", paramsObj)
                    }
                    add("function", funcObj)
                }
                toolsArray.add(tapTool)

                // Read Screen Tool
                val readScreenTool = JsonObject().apply {
                    addProperty("type", "function")
                    val funcObj = JsonObject().apply {
                        addProperty("name", "read_screen")
                        addProperty("description", "Read the current text visible on the Android screen")
                        add("parameters", JsonObject().apply {
                            addProperty("type", "object")
                            add("properties", JsonObject())
                        })
                    }
                    add("function", funcObj)
                }
                toolsArray.add(readScreenTool)

                add("tools", toolsArray)
                addProperty("tool_choice", "auto")
            }

            val request = Request.Builder()
                .url("$baseUrl/chat/completions")
                .header("Authorization", "Bearer $apiKey")
                .post(requestBody.toString().toRequestBody(JSON))
                .build()

            val responseBodyString = suspendCoroutine<String?> { continuation ->
                client.newCall(request).enqueue(object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        continuation.resumeWithException(e)
                    }

                    override fun onResponse(call: Call, response: Response) {
                        continuation.resume(response.body?.string())
                    }
                })
            }

            if (responseBodyString != null) {
                val responseJson = gson.fromJson(responseBodyString, JsonObject::class.java)
                val choices = responseJson.getAsJsonArray("choices")
                if (choices.size() > 0) {
                    val responseMessage = choices[0].asJsonObject.getAsJsonObject("message")

                    // Add assistant message to history
                    history.add(responseMessage)

                    // Check for tool calls
                    if (responseMessage.has("tool_calls")) {
                        val toolCalls = responseMessage.getAsJsonArray("tool_calls")
                        var finalToolResultText = ""

                        for (element in toolCalls) {
                            val toolCall = element.asJsonObject
                            val function = toolCall.getAsJsonObject("function")
                            val name = function.get("name").asString
                            val argumentsStr = function.get("arguments").asString
                            val arguments = gson.fromJson(argumentsStr, JsonObject::class.java)

                            val toolResult = when (name) {
                                "execute_shell" -> {
                                    val cmd = arguments.get("command").asString
                                    sendMessage(chatId, "🛠 Executing: $cmd")
                                    ShellTool.executeCommand(context, cmd)
                                }
                                "perform_tap" -> {
                                    val x = arguments.get("x").asInt
                                    val y = arguments.get("y").asInt
                                    sendMessage(chatId, "👆 Tapping at $x, $y")
                                    AccessibilityControlService.instance?.performTap(x, y)
                                    "Tapped at $x, $y"
                                }
                                "read_screen" -> {
                                    sendMessage(chatId, "📱 Reading screen...")
                                    AccessibilityControlService.instance?.readScreenText() ?: "Accessibility service not running."
                                }
                                else -> {
                                    "Unknown function: $name"
                                }
                            }

                            finalToolResultText += "Tool $name result:\n$toolResult\n"

                            // Add tool response to history
                            val toolResponseMsg = JsonObject().apply {
                                addProperty("role", "tool")
                                addProperty("tool_call_id", toolCall.get("id").asString)
                                addProperty("content", toolResult)
                            }
                            history.add(toolResponseMsg)
                        }

                        // Send intermediate tool result to user
                        sendMessage(chatId, "Tool results:\n$finalToolResultText")

                        // Recursive call to let AI generate final text based on tool results
                        return getAiResponse(chatId, "Generate a summary of the tool execution.")
                    }

                    // Normal text response
                    if (responseMessage.has("content") && !responseMessage.get("content").isJsonNull) {
                        return responseMessage.get("content").asString
                    } else {
                        return "Done executing tools."
                    }
                }
            }
            return "Error calling AI API."
        } catch (e: Exception) {
            Log.e("TelegramBotClient", "Error calling AI", e)
            return "Error calling AI API: ${e.message}"
        }
    }
}
