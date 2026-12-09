
package com.anonymousbeta.echor.network

import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.TimeUnit

object EchorSocketClient {

    fun connect(
        endpoint: PeerEndpoint,
        timeoutMillis: Int = 8000
    ): Socket {

        require(timeoutMillis > 0) {
            "Connection timeout must be positive."
        }

        val socket = Socket()

        try {

            socket.connect(
                InetSocketAddress(
                    endpoint.host,
                    endpoint.port
                ),
                timeoutMillis
            )

            socket.keepAlive = true
            socket.tcpNoDelay = true
            socket.soTimeout = 30_000

            return socket

        } catch (e: Exception) {

            runCatching {
                socket.close()
            }

            throw e
        }
    }
}
