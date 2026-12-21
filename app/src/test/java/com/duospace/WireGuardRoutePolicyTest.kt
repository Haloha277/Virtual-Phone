package com.duospace

import org.junit.Assert.assertThrows
import org.junit.Test

class WireGuardRoutePolicyTest {
    @Test
    fun acceptsPrivateIpv4Routes() {
        WireGuardController.validateAllowedRoutes(
            "[Peer]\nAllowedIPs = 10.20.0.0/16, 192.168.1.5/32"
        )
    }

    @Test
    fun acceptsPrivateIpv6Routes() {
        WireGuardController.validateAllowedRoutes(
            "[Peer]\nAllowedIPs = fd12:3456::/64"
        )
    }

    @Test
    fun acceptsFullTunnelRoutes() {
        WireGuardController.validateAllowedRoutes(
            "[Peer]\nAllowedIPs = 0.0.0.0/0, ::/0"
        )
    }

    @Test
    fun acceptsPublicSubnetRoutesForTrustedVpnEndpoints() {
        WireGuardController.validateAllowedRoutes(
            "[Peer]\nAllowedIPs = 8.8.8.0/24"
        )
    }

    @Test
    fun rejectsInvalidPrefix() {
        assertThrows(IllegalArgumentException::class.java) {
            WireGuardController.validateAllowedRoutes(
                "[Peer]\nAllowedIPs = 10.0.0.0/33"
            )
        }
    }

    @Test
    fun requiresAllowedRoutes() {
        assertThrows(IllegalArgumentException::class.java) {
            WireGuardController.validateAllowedRoutes("[Peer]\nEndpoint = 10.0.0.1:51820")
        }
    }
}
