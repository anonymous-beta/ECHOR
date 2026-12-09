
package com.anonymousbeta.echor.network

data class PeerEndpoint(
    val peerId: String,
    val displayName: String,
    val host: String,
    val port: Int,
    val isIpv6: Boolean = false
) {
    init {
        require(peerId.isNotBlank())
        require(host.isNotBlank())
        require(port in 1..65535)
    }

    val socketAddress: String
        get() = if (isIpv6) {
            "[$host]:$port"
        } else {
            "$host:$port"
        }
}
