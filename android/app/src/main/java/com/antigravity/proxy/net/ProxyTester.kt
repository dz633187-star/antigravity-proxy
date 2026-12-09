package com.antigravity.proxy.net

import android.util.Base64
import com.antigravity.proxy.data.ProxyProfile
import com.antigravity.proxy.data.ProxyProtocol
import com.antigravity.proxy.data.ProxyTestResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.DataInputStream
import java.net.Authenticator
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.PasswordAuthentication
import java.net.Proxy
import java.net.Socket
import java.net.URL
import java.nio.charset.StandardCharsets

object ProxyTester {
    suspend fun testProfile(profile: ProxyProfile, measureSpeed: Boolean = false): ProxyTestResult =
        withContext(Dispatchers.IO) {
            if (profile.host.isBlank()) {
                return@withContext ProxyTestResult(ok = false, error = "Укажите адрес сервера")
            }

            if (profile.protocol == ProxyProtocol.SOCKS5) {
                val hs = checkSocks5Handshake(profile)
                if (!hs.ok) return@withContext hs
                val viaSocks = queryIpViaProxy(
                    Proxy(Proxy.Type.SOCKS, InetSocketAddress(profile.host, profile.port)),
                    profile.username,
                    profile.password,
                    measureSpeed
                )
                return@withContext if (viaSocks.ok) viaSocks else hs
            } else {
                val proxy = Proxy(Proxy.Type.HTTP, InetSocketAddress(profile.host, profile.port))
                return@withContext queryIpViaProxy(proxy, profile.username, profile.password, measureSpeed)
            }
        }

    private fun checkSocks5Handshake(profile: ProxyProfile): ProxyTestResult {
        return try {
            val t0 = System.currentTimeMillis()
            Socket().use { s ->
                s.connect(InetSocketAddress(profile.host, profile.port), 7000)
                s.soTimeout = 7000
                val out = s.getOutputStream()
                val ins = DataInputStream(s.getInputStream())
                val hasAuth = profile.username.isNotEmpty()
                if (hasAuth) {
                    out.write(byteArrayOf(0x05, 0x02, 0x00, 0x02))
                } else {
                    out.write(byteArrayOf(0x05, 0x01, 0x00))
                }
                out.flush()
                val ver = ins.readUnsignedByte()
                val method = ins.readUnsignedByte()
                if (ver != 5) return ProxyTestResult(ok = false, error = "Сервер не отвечает по SOCKS5")
                if (method == 0xFF) return ProxyTestResult(ok = false, error = "Отклонён метод авторизации")
                if (method == 0x02) {
                    if (!hasAuth) return ProxyTestResult(ok = false, error = "SOCKS5 требует логин и пароль")
                    val u = profile.username.toByteArray(StandardCharsets.UTF_8)
                    val p = profile.password.toByteArray(StandardCharsets.UTF_8)
                    val auth = ByteArray(3 + u.size + p.size)
                    auth[0] = 0x01
                    auth[1] = u.size.toByte()
                    System.arraycopy(u, 0, auth, 2, u.size)
                    auth[2 + u.size] = p.size.toByte()
                    System.arraycopy(p, 0, auth, 3 + u.size, p.size)
                    out.write(auth)
                    out.flush()
                    ins.readUnsignedByte()
                    val status = ins.readUnsignedByte()
                    if (status != 0x00) return ProxyTestResult(ok = false, error = "Неверный логин или пароль SOCKS5")
                }
                val ping = (System.currentTimeMillis() - t0).toInt()
                ProxyTestResult(ok = true, ip = profile.host, pingMs = ping, note = "SOCKS5 рукопожатие успешно")
            }
        } catch (e: Exception) {
            ProxyTestResult(ok = false, error = e.message ?: "Ошибка подключения SOCKS5")
        }
    }

    private fun queryIpViaProxy(
        proxy: Proxy,
        user: String,
        pass: String,
        measureSpeed: Boolean
    ): ProxyTestResult {
        if (user.isNotEmpty()) {
            Authenticator.setDefault(object : Authenticator() {
                override fun getPasswordAuthentication(): PasswordAuthentication {
                    return PasswordAuthentication(user, pass.toCharArray())
                }
            })
        } else {
            Authenticator.setDefault(null)
        }

        val authHeader = if (proxy.type() == Proxy.Type.HTTP && user.isNotEmpty()) {
            "Basic " + Base64.encodeToString("$user:$pass".toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
        } else null

        val endpoints = listOf(
            "https://ipinfo.io/json",
            "http://ip-api.com/json",
            "https://api.ipify.org?format=json"
        )
        var lastErr = "Нет ответа от сервера"
        try {
            for (ep in endpoints) {
                var conn: HttpURLConnection? = null
                try {
                    val t0 = System.currentTimeMillis()
                    conn = URL(ep).openConnection(proxy) as HttpURLConnection
                    conn.connectTimeout = 8000
                    conn.readTimeout = 8000
                    conn.setRequestProperty("Cache-Control", "no-cache")
                    if (authHeader != null) conn.setRequestProperty("Proxy-Authorization", authHeader)
                    val code = conn.responseCode
                    if (code !in 200..299) {
                        lastErr = "HTTP $code"
                        continue
                    }
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val ping = (System.currentTimeMillis() - t0).toInt()
                    val json = JSONObject(body)
                    val ip = json.optString("ip").ifBlank { json.optString("query") }
                    val country = json.optString("country").ifBlank { json.optString("countryCode") }
                    val city = json.optString("city")
                    val mbps = if (measureSpeed) measureDownloadMbps(proxy, authHeader) else null
                    return ProxyTestResult(
                        ok = true,
                        ip = ip,
                        country = country,
                        city = city,
                        pingMs = ping,
                        mbps = mbps
                    )
                } catch (e: Exception) {
                    lastErr = e.message ?: "Ошибка сети"
                } finally {
                    try { conn?.disconnect() } catch (_: Exception) {}
                }
            }
            return ProxyTestResult(ok = false, error = lastErr)
        } finally {
            Authenticator.setDefault(null)
        }
    }

    private fun measureDownloadMbps(proxy: Proxy, authHeader: String?): Double? {
        var conn: HttpURLConnection? = null
        return try {
            val url = "https://speed.cloudflare.com/__down?bytes=1048576&nocache=${System.nanoTime()}"
            conn = URL(url).openConnection(proxy) as HttpURLConnection
            conn.connectTimeout = 9000
            conn.readTimeout = 9000
            if (authHeader != null) conn.setRequestProperty("Proxy-Authorization", authHeader)
            val buf = ByteArray(32768)
            val t0 = System.currentTimeMillis()
            var total = 0L
            conn.inputStream.use { ins ->
                while (System.currentTimeMillis() - t0 < 3500) {
                    val r = ins.read(buf)
                    if (r <= 0) break
                    total += r
                }
            }
            val sec = ((System.currentTimeMillis() - t0).coerceAtLeast(20)) / 1000.0
            kotlin.math.round(((total * 8.0) / 1_000_000.0 / sec) * 100.0) / 100.0
        } catch (_: Exception) {
            null
        } finally {
            try { conn?.disconnect() } catch (_: Exception) {}
        }
    }
}
