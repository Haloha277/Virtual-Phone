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
        validatePrivateNetworkRoutes(text)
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
        internal fun validatePrivateNetworkRoutes(configText: String) {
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
                        require(isPrivateNetworkCidr(route.trim())) {
                            "Only private-network routes are supported. Internet-wide or public routes are not allowed."
                        }
                        routeCount++
                    }
                }
            }
            require(routeCount > 0) { "Configuration must contain a private-network AllowedIPs route" }
        }

        private fun isPrivateNetworkCidr(value: String): Boolean {
            val addressPart = value.substringBefore('/', "")
            val prefixPart = value.substringAfter('/', "")
            if (addressPart.isBlank() || prefixPart.isBlank()) return false
            if (addressPart.contains(':')) {
                if (!addressPart.matches(Regex("[0-9a-fA-F:.]+"))) return false
            } else if (!addressPart.matches(Regex("[0-9.]+"))) return false

            val address = runCatching { InetAddress.getByName(addressPart).address }.getOrNull() ?: return false
            val prefix = prefixPart.toIntOrNull() ?: return false

            if (address.size == 4) {
                if (prefix !in 1..32) return false
                val ip = ((address[0].toLong() and 0xff) shl 24) or
                    ((address[1].toLong() and 0xff) shl 16) or
                    ((address[2].toLong() and 0xff) shl 8) or
                    (address[3].toLong() and 0xff)
                val mask = (0xffffffffL shl (32 - prefix)) and 0xffffffffL
                val start = ip and mask
                val end = start or (0xffffffffL xor mask)
                val privateRanges = listOf(
                    0x0A000000L to 0x0AFFFFFFL,
                    0xAC100000L to 0xAC1FFFFFL,
                    0xC0A80000L to 0xC0A8FFFFL
                )
                return privateRanges.any { start >= it.first && end <= it.second }
            }

            if (address.size == 16) {
                return prefix in 7..128 && (address[0].toInt() and 0xfe) == 0xfc
            }
            return false
        }
    }
}
