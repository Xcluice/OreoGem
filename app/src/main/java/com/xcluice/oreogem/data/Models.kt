package com.xcluice.oreogem.data

import java.util.UUID

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: String, // "user" or "assistant"
    val content: String,
    val thought: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val isError: Boolean = false
)

data class ChatSession(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "New Chat",
    val messages: List<ChatMessage> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class ServerConfig(
    val baseUrl: String = "",
    val accessToken: String = "",
    val selectedModel: String = "gemini-2.5-flash"
)

data class HealthResult(
    val reachable: Boolean,
    val cookieReady: Boolean,
    val message: String
)

data class UpdateInfo(
    val latestVersion: String,
    val currentVersion: String,
    val releaseNotes: String,
    val downloadUrl: String
)
