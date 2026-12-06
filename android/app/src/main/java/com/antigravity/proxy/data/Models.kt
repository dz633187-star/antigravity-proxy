package com.antigravity.proxy.data

import android.graphics.drawable.Drawable
import java.util.UUID

enum class ProxyProtocol(val wireName: String, val displayName: String) {
    HTTP("http", "HTTP"),
    SOCKS5("socks5", "SOCKS5");

    companion object {
        fun fromString(raw: String?): ProxyProtocol {
            return if (raw?.trim()?.lowercase()?.startsWith("socks") == true) SOCKS5 else HTTP
        }
    }
}

data class ProxyProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Мой прокси",
    val protocol: ProxyProtocol = ProxyProtocol.HTTP,
    val host: String = "",
    val port: Int = 8000,
    val username: String = "",
    val password: String = ""
)

data class AppSettings(
    val darkTheme: Boolean = true,
    val activeProfileId: String? = null,
    val profiles: List<ProxyProfile> = emptyList(),
    val selectedPackages: Set<String> = emptySet(),
    val routeAllApps: Boolean = false
)

data class InstalledApp(
    val name: String,
    val packageName: String,
    val isSystem: Boolean,
    val icon: Drawable? = null
)

data class ProxyTestResult(
    val ok: Boolean,
    val ip: String = "",
    val country: String = "",
    val city: String = "",
    val pingMs: Int = 0,
    val mbps: Double? = null,
    val note: String = "",
    val error: String = ""
)

data class QuickPresetApp(
    val title: String,
    val packageName: String
)

object PresetApps {
    val list = listOf(
        QuickPresetApp("Gemini", "com.google.android.apps.bard"),
        QuickPresetApp("Google", "com.google.android.googlequicksearchbox"),
        QuickPresetApp("Chrome", "com.android.chrome"),
        QuickPresetApp("ChatGPT", "com.openai.chatgpt"),
        QuickPresetApp("Claude", "com.anthropic.claude"),
        QuickPresetApp("Telegram", "org.telegram.messenger")
    )

    val defaultAutoSelect = setOf(
        "com.google.android.apps.bard",
        "com.google.android.googlequicksearchbox",
        "com.android.chrome"
    )
}
