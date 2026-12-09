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
    val updatedAt: Long = System.currentTimeMillis(),
    val cid: String = "",
    val rid: String = "",
    val rcid: String = "",
    val contextToken: String = ""
)

data class SessionConfig(
    val psid: String = "",
    val psidts: String = "",
    val selectedModel: String = "auto",
    val rawCookies: String = "",
    val apiKey: String = ""
) {
    val hasCookies: Boolean get() = psid.isNotBlank()
}

data class SessionStatus(
    val connected: Boolean,
    val isGuest: Boolean,
    val message: String
)

data class UpdateInfo(
    val latestVersion: String,
    val currentVersion: String,
    val releaseNotes: String,
    val downloadUrl: String
)
