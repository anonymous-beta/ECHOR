
package com.anonymousbeta.echor.network

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.SecureRandom

data class PublicAddressResult(
    val address: String,
    val port: Int,
    val server: String,
    val discoveredAt: Long
)

object PublicAddressDiscovery {

    private const val MAGIC_COOKIE = 0x2112A442

    private val servers = listOf(
        "stun.cloudflare.com" to 3478,
        "stun.l.google.com" to 19302
    )

    fun discover(): PublicAddressResult? {

        for ((host, port) in servers) {

            try {
                discoverFrom(host, port)?.let {
                    return it
                }
            } catch (_: Exception) {
                continue
            }
        }

        return null
    }

    private fun discoverFrom(
        host: String,
        port: Int
    ): PublicAddressResult? {

        DatagramSocket().use { socket ->

            socket.soTimeout = 4000

            val serverAddress =
                InetAddress.getByName(host)

            val transactionId = ByteArray(12)

            SecureRandom().nextBytes(transactionId)

            val request = ByteBuffer
                .allocate(20)
                .order(ByteOrder.BIG_ENDIAN)
                .apply {
                    putShort(0x0001.toShort())
                    putShort(0.toShort())
                    putInt(MAGIC_COOKIE)
                    put(transactionId)
                }
                .array()

            val outgoing = DatagramPacket(
                request,
                request.size,
                InetSocketAddress(serverAddress, port)
            )

            socket.send(outgoing)

            val responseBuffer = ByteArray(1024)

            val incoming = DatagramPacket(
                responseBuffer,
                responseBuffer.size
            )

            socket.receive(incoming)

            if (incoming.length < 20) {
                return null
            }

            val buffer = ByteBuffer
                .wrap(
                    responseBuffer,
                    0,
                    incoming.length
                )
                .order(ByteOrder.BIG_ENDIAN)

            val messageType =
                buffer.short.toInt() and 0xFFFF

            val messageLength =
                buffer.short.toInt() and 0xFFFF

            val cookie = buffer.int

            val receivedTransactionId = ByteArray(12)

            buffer.get(receivedTransactionId)

            if (messageType != 0x0101) {
                return null
            }

            if (cookie != MAGIC_COOKIE) {
                return null
            }

            if (!transactionId.contentEquals(
                    receivedTransactionId
                )
            ) {
                return null
            }

            if (messageLength > incoming.length - 20) {
                return null
            }

            while (buffer.remaining() >= 4) {

                val attributeType =
                    buffer.short.toInt() and 0xFFFF

                val attributeLength =
                    buffer.short.toInt() and 0xFFFF

                if (attributeLength > buffer.remaining()) {
                    return null
                }

                val attribute = ByteArray(attributeLength)

                buffer.get(attribute)

                val padding = (4 - attributeLength % 4) % 4

                if (padding > buffer.remaining()) {
                    return null
                }

                buffer.position(buffer.position() + padding)

                when (attributeType) {

                    0x0020 -> {
                        parseAddress(
                            attribute,
                            true,
                            transactionId
                        )?.let { mapped ->

                            return PublicAddressResult(
                                address = mapped.first,
                                port = mapped.second,
                                server = "$host:$port",
                                discoveredAt =
                                    System.currentTimeMillis()
                            )
                        }
                    }

                    0x0001 -> {
                        parseAddress(
                            attribute,
                            false,
                            transactionId
                        )?.let { mapped ->

                            return PublicAddressResult(
                                address = mapped.first,
                                port = mapped.second,
                                server = "$host:$port",
                                discoveredAt =
                                    System.currentTimeMillis()
                            )
                        }
                    }
                }
            }
        }

        return null
    }

    private fun parseAddress(
        attribute: ByteArray,
        xor: Boolean,
        transactionId: ByteArray
    ): Pair<String, Int>? {

        if (attribute.size < 8) {
            return null
        }

        val family = attribute[1].toInt() and 0xFF

        var port =
            ((attribute[2].toInt() and 0xFF) shl 8) or
            (attribute[3].toInt() and 0xFF)

        if (xor) {
            port = port xor (MAGIC_COOKIE ushr 16)
        }

        val addressBytes = when (family) {

            0x01 -> {
                if (attribute.size < 8) return null
                attribute.copyOfRange(4, 8)
            }

            0x02 -> {
                if (attribute.size < 20) return null
                attribute.copyOfRange(4, 20)
            }

            else -> return null
        }

        if (xor) {

            val mask = ByteBuffer
                .allocate(16)
                .order(ByteOrder.BIG_ENDIAN)
                .putInt(MAGIC_COOKIE)
                .put(transactionId)
                .array()

            for (i in addressBytes.indices) {
                addressBytes[i] =
                    (addressBytes[i].toInt() xor
                        mask[i].toInt()).toByte()
            }
        }

        val address =
            InetAddress.getByAddress(addressBytes)

        return address.hostAddress?.let {
            it to port
        }
    }
}
