package com.antigravity.proxy.data

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import org.json.JSONArray
import org.json.JSONObject

class SettingsStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("antigravity_proxy_prefs", Context.MODE_PRIVATE)

    fun load(): AppSettings {
        val raw = prefs.getString("settings_json", null)
        if (raw.isNullOrBlank()) {
            val initialPackages = detectDefaultInstalledPackages()
            val defaultProfile = ProxyProfile(
                name = "Основной прокси",
                protocol = ProxyProtocol.HTTP,
                host = "",
                port = 8000
            )
            val initial = AppSettings(
                darkTheme = true,
                activeProfileId = defaultProfile.id,
                profiles = listOf(defaultProfile),
                selectedPackages = initialPackages
            )
            save(initial)
            return initial
        }

        return try {
            val obj = JSONObject(raw)
            val darkTheme = obj.optBoolean("darkTheme", true)
            val activeId = obj.optString("activeProfileId", "").ifBlank { null }
            val routeAllApps = obj.optBoolean("routeAllApps", false)

            val profiles = mutableListOf<ProxyProfile>()
            val arr = obj.optJSONArray("profiles")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val p = arr.optJSONObject(i) ?: continue
                    profiles.add(
                        ProxyProfile(
                            id = p.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                            name = p.optString("name", "Прокси"),
                            protocol = ProxyProtocol.fromString(p.optString("protocol", "http")),
                            host = p.optString("host", ""),
                            port = p.optInt("port", 8000),
                            username = p.optString("username", ""),
                            password = p.optString("password", "")
                        )
                    )
                }
            }
            if (profiles.isEmpty()) {
                profiles.add(ProxyProfile(name = "Основной прокси"))
            }

            val pkgs = mutableSetOf<String>()
            val pkgArr = obj.optJSONArray("selectedPackages")
            if (pkgArr != null) {
                for (i in 0 until pkgArr.length()) {
                    val s = pkgArr.optString(i)
                    if (s.isNotBlank()) pkgs.add(s)
                }
            }

            AppSettings(
                darkTheme = darkTheme,
                activeProfileId = activeId ?: profiles.first().id,
                profiles = profiles,
                selectedPackages = pkgs,
                routeAllApps = routeAllApps
            )
        } catch (_: Exception) {
            val p = ProxyProfile(name = "Основной прокси")
            AppSettings(activeProfileId = p.id, profiles = listOf(p))
        }
    }

    fun save(settings: AppSettings) {
        val obj = JSONObject()
        obj.put("darkTheme", settings.darkTheme)
        obj.put("activeProfileId", settings.activeProfileId ?: "")
        obj.put("routeAllApps", settings.routeAllApps)

        val arr = JSONArray()
        for (p in settings.profiles) {
            val po = JSONObject()
            po.put("id", p.id)
            po.put("name", p.name)
            po.put("protocol", p.protocol.wireName)
            po.put("host", p.host)
            po.put("port", p.port)
            po.put("username", p.username)
            po.put("password", p.password)
            arr.put(po)
        }
        obj.put("profiles", arr)

        val pkgArr = JSONArray()
        for (pkg in settings.selectedPackages) {
            pkgArr.put(pkg)
        }
        obj.put("selectedPackages", pkgArr)

        prefs.edit().putString("settings_json", obj.toString()).apply()
    }

    private fun detectDefaultInstalledPackages(): Set<String> {
        val pm = context.packageManager
        val found = mutableSetOf<String>()
        for (pkg in PresetApps.defaultAutoSelect) {
            try {
                pm.getPackageInfo(pkg, 0)
                found.add(pkg)
            } catch (_: PackageManager.NameNotFoundException) {
            }
        }
        return found
    }

    fun loadInstalledApps(): List<InstalledApp> {
        val pm = context.packageManager
        val selfPkg = context.packageName
        val apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
        return apps
            .filter { it.packageName != selfPkg }
            .map { info ->
                val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                    (info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
                val label = try {
                    pm.getApplicationLabel(info).toString()
                } catch (_: Exception) {
                    info.packageName
                }
                val icon = try {
                    pm.getApplicationIcon(info)
                } catch (_: Exception) {
                    null
                }
                InstalledApp(
                    name = label,
                    packageName = info.packageName,
                    isSystem = isSystem,
                    icon = icon
                )
            }
            .sortedWith(compareBy<InstalledApp> { it.isSystem }.thenBy { it.name.lowercase() })
    }
}
