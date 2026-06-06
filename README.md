# Dabe - On-Device AI Telegram Bot & Agent

Dabe is an Android application that transforms your device into an AI-powered agent. Inspired by projects like PokeClaw, Dabe operates entirely via a Telegram bot interface, allowing you to chat with the AI, instruct it to interact with the Android UI, and execute shell commands inside a restricted sandbox that simulates a small Linux system.

## Features

- **Telegram Bot Integration:** Control your phone securely through Telegram. Only messages from an authorized Telegram User ID are processed, preventing unauthorized access.
- **OpenAI Compatible:** Bring your own API key and configure any custom base URL or model (e.g., `gpt-4o`, `llama-3`, local models).
- **Android Phone Control:** Uses Android's `AccessibilityService` to perform taps, swipes, return to home, and read the screen.
- **Linux VM Sandbox Execution:** Includes a `ShellTool` allowing the AI to execute commands in the app's isolated `vm/root` directory, making it Android 16 compatible.
- **Dynamic Skill System:** Drop text/JSON files into the app's `skills` directory. The AI automatically reads and injects them into its system prompt as custom capabilities.
- **Conversational Memory:** Maintains chat history for context-aware responses. Type `/new` in Telegram to clear history.

## Setup Instructions

1. Install the provided `.apk`.
2. Open the app and grant the necessary permissions (including the Accessibility Service).
3. Fill out the configuration fields:
   - **Telegram Bot Token:** Create a bot via [@BotFather](https://t.me/BotFather) and paste the token here.
   - **Allowed Telegram User ID:** Find your User ID via [@userinfobot](https://t.me/userinfobot) and input it. This ensures only you can command the AI.
   - **OpenAI Compatible API Key:** Paste your API key.
   - **Base URL & Model:** Leave as default for OpenAI or configure them for your custom endpoint.
   - **System Prompt:** Customize how the AI behaves.
4. Tap **Save & Start Bot**. The background service will run, and you can start chatting with your bot on Telegram.

## Telegram Commands

- `/new` - Clears the current conversational memory.
- `/model <name>` - Switches the AI model being used dynamically.

## Security Warning

This application grants an AI direct control over your Android device and local shell execution. **Ensure that your Allowed Telegram User ID is correct** so that no one else can send commands to the bot.

## Building from Source

To build the APK locally:

```bash
./gradlew assembleDebug
```
The APK will be generated in `app/build/outputs/apk/debug/`.
