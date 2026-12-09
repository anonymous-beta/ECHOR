
package com.anonymousbeta.echor.network

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.NetworkInterface

data class NetworkAddress(
    val interfaceName: String,
    val address: String,
    val type: AddressType,
    val isUp: Boolean,
    val isLoopback: Boolean,
    val isVirtual: Boolean
)

enum class AddressType {
    IPV4_PRIVATE,
    IPV4_PUBLIC,
    IPV4_LINK_LOCAL,
    IPV6_GLOBAL,
    IPV6_LINK_LOCAL,
    IPV6_SITE_LOCAL,
    LOOPBACK,
    UNKNOWN
}

object NetworkInterfaceScanner {

    fun scan(): List<NetworkAddress> {

        val results = mutableListOf<NetworkAddress>()

        try {
            val interfaces =
                NetworkInterface.getNetworkInterfaces()
                    ?: return emptyList()

            while (interfaces.hasMoreElements()) {

                val networkInterface = interfaces.nextElement()

                val addresses =
                    networkInterface.inetAddresses

                while (addresses.hasMoreElements()) {

                    val address = addresses.nextElement()

                    val type = classify(address)

                    results.add(
                        NetworkAddress(
                            interfaceName = networkInterface.name,
                            address = address.hostAddress ?: continue,
                            type = type,
                            isUp = runCatching {
                                networkInterface.isUp
                            }.getOrDefault(false),
                            isLoopback = address.isLoopbackAddress,
                            isVirtual = runCatching {
                                networkInterface.isVirtual
                            }.getOrDefault(false)
                        )
                    )
                }
            }

        } catch (_: Exception) {
            return results
        }

        return results.distinctBy {
            "${it.interfaceName}:${it.address}"
        }
    }

    private fun classify(
        address: java.net.InetAddress
    ): AddressType {

        if (address.isLoopbackAddress) {
            return AddressType.LOOPBACK
        }

        if (address is Inet4Address) {

            return when {
                address.isLinkLocalAddress ->
                    AddressType.IPV4_LINK_LOCAL

                address.isSiteLocalAddress ->
                    AddressType.IPV4_PRIVATE

                else ->
                    AddressType.IPV4_PUBLIC
            }
        }

        if (address is Inet6Address) {

            return when {

                address.isLinkLocalAddress ->
                    AddressType.IPV6_LINK_LOCAL

                address.isSiteLocalAddress ->
                    AddressType.IPV6_SITE_LOCAL

                else ->
                    AddressType.IPV6_GLOBAL
            }
        }

        return AddressType.UNKNOWN
    }

    fun getUsableAddresses(): List<NetworkAddress> {

        return scan().filter {
            it.isUp &&
            !it.isLoopback &&
            it.type != AddressType.UNKNOWN
        }
    }

    fun getPrivateIPv4Addresses(): List<NetworkAddress> {

        return getUsableAddresses().filter {
            it.type == AddressType.IPV4_PRIVATE
        }
    }

    fun getGlobalIPv6Addresses(): List<NetworkAddress> {

        return getUsableAddresses().filter {
            it.type == AddressType.IPV6_GLOBAL
        }
    }
}
