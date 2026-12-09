
package com.anonymousbeta.echor.network

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.NetworkInterface

data class DeviceNetworkAddress(
    val address: String,
    val interfaceName: String,
    val isIpv6: Boolean,
    val isGloballyRoutable: Boolean
)

data class DeviceNetworkAddresses(
    val ipv4: List<DeviceNetworkAddress>,
    val ipv6: List<DeviceNetworkAddress>
) {
    val globalIpv4: List<DeviceNetworkAddress>
        get() = ipv4.filter { it.isGloballyRoutable }

    val globalIpv6: List<DeviceNetworkAddress>
        get() = ipv6.filter { it.isGloballyRoutable }

    val localIpv4: List<DeviceNetworkAddress>
        get() = ipv4.filterNot { it.isGloballyRoutable }

    val localIpv6: List<DeviceNetworkAddress>
        get() = ipv6.filterNot { it.isGloballyRoutable }
}

object NetworkAddressProvider {

    fun getAddresses(): DeviceNetworkAddresses {
        val ipv4 = mutableListOf<DeviceNetworkAddress>()
        val ipv6 = mutableListOf<DeviceNetworkAddress>()

        val interfaces = try {
            NetworkInterface.getNetworkInterfaces()
                ?.toList()
                .orEmpty()
        } catch (_: Exception) {
            emptyList()
        }

        for (networkInterface in interfaces) {
            try {
                if (!networkInterface.isUp ||
                    networkInterface.isLoopback
                ) {
                    continue
                }

                val interfaceName =
                    networkInterface.displayName
                        ?: networkInterface.name

                for (address in networkInterface.inetAddresses) {
                    if (address.isLoopbackAddress ||
                        address.isMulticastAddress
                    ) {
                        continue
                    }

                    when (address) {
                        is Inet4Address -> {
                            ipv4.add(
                                DeviceNetworkAddress(
                                    address = address.hostAddress,
                                    interfaceName = interfaceName,
                                    isIpv6 = false,
                                    isGloballyRoutable =
                                        isGlobalIpv4(address)
                                )
                            )
                        }

                        is Inet6Address -> {
                            val hostAddress =
                                address.hostAddress
                                    ?.substringBefore('%')
                                    ?: continue

                            ipv6.add(
                                DeviceNetworkAddress(
                                    address = hostAddress,
                                    interfaceName = interfaceName,
                                    isIpv6 = true,
                                    isGloballyRoutable =
                                        isGlobalIpv6(address)
                                )
                            )
                        }
                    }
                }
            } catch (_: Exception) {
                // An interface may disappear while enumerating.
            }
        }

        return DeviceNetworkAddresses(
            ipv4 = ipv4.distinctBy { it.address },
            ipv6 = ipv6.distinctBy { it.address }
        )
    }

    private fun isGlobalIpv4(
        address: Inet4Address
    ): Boolean {
        val bytes = address.address
        val first = bytes[0].toInt() and 0xFF
        val second = bytes[1].toInt() and 0xFF

        if (first == 0 ||
            first == 10 ||
            first == 127 ||
            first >= 224
        ) {
            return false
        }

        if (first == 169 && second == 254) {
            return false
        }

        if (first == 172 && second in 16..31) {
            return false
        }

        if (first == 192 && second == 168) {
            return false
        }

        if (first == 100 && second in 64..127) {
            return false
        }

        if (first == 192 && second == 0) {
            return false
        }

        if (first == 198 && second in 18..19) {
            return false
        }

        return true
    }

    private fun isGlobalIpv6(
        address: Inet6Address
    ): Boolean {
        val bytes = address.address
        val first = bytes[0].toInt() and 0xFF

        // Global unicast IPv6 currently uses 2000::/3.
        return (first and 0xE0) == 0x20 &&
            !address.isLinkLocalAddress &&
            !address.isSiteLocalAddress &&
            !address.isAnyLocalAddress &&
            !address.isMulticastAddress
    }
}
