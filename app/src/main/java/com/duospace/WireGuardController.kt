package com.duospace

import android.content.Context
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import java.io.ByteArrayInputStream

/**
 * Thin adapter around the official WireGuard userspace backend.
 * The user must import a valid configuration for a VPN endpoint they are authorized to use.
 */
class WireGuardController(context: Context) {
    private val backend = GoBackend(context.applicationContext)
    private val tunnel = object : Tunnel {
        override fun getName(): String = "duospace"
        override fun onStateChange(newState: Tunnel.State) = Unit
    }
    @Volatile private var config: Config? = null

    fun loadConfiguration(bytes: ByteArray) {
        require(bytes.isNotEmpty()) { "Configuration file is empty" }
        config = Config.parse(ByteArrayInputStream(bytes))
    }

    fun connect() {
        val loaded = config ?: error("Import a WireGuard configuration first")
        backend.setState(tunnel, Tunnel.State.UP, loaded)
    }

    fun disconnect() {
        backend.setState(tunnel, Tunnel.State.DOWN, null)
    }
}
