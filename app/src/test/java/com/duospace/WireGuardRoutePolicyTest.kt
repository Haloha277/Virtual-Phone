package com.duospace

import org.junit.Assert.assertThrows
import org.junit.Test

class WireGuardRoutePolicyTest {
    @Test
    fun acceptsPrivateIpv4Routes() {
        WireGuardController.validatePrivateNetworkRoutes(
            "[Peer]\nAllowedIPs = 10.20.0.0/16, 192.168.1.5/32"
        )
    }

    @Test
    fun acceptsPrivateIpv6Routes() {
        WireGuardController.validatePrivateNetworkRoutes(
            "[Peer]\nAllowedIPs = fd12:3456::/64"
        )
    }

    @Test
    fun rejectsInternetDefaultRoute() {
        assertThrows(IllegalArgumentException::class.java) {
            WireGuardController.validatePrivateNetworkRoutes(
                "[Peer]\nAllowedIPs = 0.0.0.0/0"
            )
        }
    }

    @Test
    fun rejectsPublicNetworkRoute() {
        assertThrows(IllegalArgumentException::class.java) {
            WireGuardController.validatePrivateNetworkRoutes(
                "[Peer]\nAllowedIPs = 8.8.8.0/24"
            )
        }
    }

    @Test
    fun requiresAllowedPrivateRoutes() {
        assertThrows(IllegalArgumentException::class.java) {
            WireGuardController.validatePrivateNetworkRoutes("[Peer]\nEndpoint = 10.0.0.1:51820")
        }
    }
}
