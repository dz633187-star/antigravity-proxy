package com.antigravity.proxy.vpn

import android.content.ComponentName
import android.content.Context
import android.net.VpnService
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.antigravity.proxy.MainActivity

class ProxyTileService : TileService() {

    companion object {
        fun requestTileUpdate(context: Context) {
            try {
                requestListeningState(context, ComponentName(context, ProxyTileService::class.java))
            } catch (_: Exception) {
            }
        }
    }

    override fun onStartListening() {
        super.onStartListening()
        syncTile()
    }

    override fun onClick() {
        super.onClick()
        val running = ProxyVpnService.state.value.status == VpnStatus.CONNECTED ||
            ProxyVpnService.state.value.status == VpnStatus.CONNECTING
        if (running) {
            ProxyVpnService.stop(this)
        } else {
            val prep = VpnService.prepare(this)
            if (prep != null) {
                val intent = android.content.Intent(this, MainActivity::class.java).apply {
                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivityAndCollapse(intent)
            } else {
                ProxyVpnService.start(this)
            }
        }
        syncTile()
    }

    private fun syncTile() {
        val tile = qsTile ?: return
        val st = ProxyVpnService.state.value
        tile.state = when (st.status) {
            VpnStatus.CONNECTED, VpnStatus.CONNECTING -> Tile.STATE_ACTIVE
            else -> Tile.STATE_INACTIVE
        }
        tile.label = "Antigravity"
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            tile.subtitle = when (st.status) {
                VpnStatus.CONNECTED -> st.profileName.ifBlank { "Включён" }
                VpnStatus.CONNECTING -> "Подключение…"
                else -> "Отключён"
            }
        }
        tile.updateTile()
    }
}
