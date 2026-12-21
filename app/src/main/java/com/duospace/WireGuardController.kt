package com.duospace

import android.content.Context
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import java.io.ByteArrayInputStream
import java.net.InetAddress

/**
 * WireGuard client for authorized private-network access.
 * Internet-wide default routes are deliberately rejected.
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
        val text = bytes.toString(Charsets.UTF_8)
        validateAllowedRoutes(text)
        config = Config.parse(ByteArrayInputStream(bytes))
    }

    fun connect() {
        val loaded = config ?: error("Import a WireGuard configuration first")
        backend.setState(tunnel, Tunnel.State.UP, loaded)
    }

    fun disconnect() {
        backend.setState(tunnel, Tunnel.State.DOWN, null)
    }

    companion object {
        internal fun validateAllowedRoutes(configText: String) {
            var inPeer = false
            var routeCount = 0

            configText.lineSequence().forEach { raw ->
                val line = raw.substringBefore('#').trim()
                if (line.startsWith("[") && line.endsWith("]")) {
                    inPeer = line.equals("[Peer]", ignoreCase = true)
                } else if (inPeer && line.substringBefore('=').trim()
                        .equals("AllowedIPs", ignoreCase = true) && '=' in line) {
                    val routes = line.substringAfter('=').split(',')
                    require(routes.isNotEmpty()) { "Peer has no allowed routes" }
                    routes.forEach { route ->
                        require(isValidCidr(route.trim())) {
                            "Invalid WireGuard AllowedIPs route: $route"
                        }
                        routeCount++
                    }
                }
            }
            require(routeCount > 0) { "Configuration must contain at least one AllowedIPs route" }
        }

        private fun isValidCidr(value: String): Boolean {
            val slash = value.lastIndexOf('/')
            if (slash <= 0 || slash == value.lastIndex) return false
            val addressPart = value.substring(0, slash).trim()
            val prefix = value.substring(slash + 1).trim().toIntOrNull() ?: return false
            if (addressPart.isBlank()) return false

            val isIpv6 = addressPart.contains(':')
            if (isIpv6) {
                if (!addressPart.matches(Regex("[0-9a-fA-F:.]+"))) return false
            } else if (!addressPart.matches(Regex("[0-9.]+"))) return false

            val address = runCatching { InetAddress.getByName(addressPart).address }.getOrNull() ?: return false
            return if (isIpv6) address.size == 16 && prefix in 0..128
                else address.size == 4 && prefix in 0..32
        }
    }
}
