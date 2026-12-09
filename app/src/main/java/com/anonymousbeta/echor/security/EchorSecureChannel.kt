
package com.anonymousbeta.echor.security

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.Socket
import java.nio.ByteBuffer
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class EchorSecureChannel private constructor(
    private val socket: Socket,
    private val input: DataInputStream,
    private val output: DataOutputStream,
    private val transmitKey: ByteArray,
    private val receiveKey: ByteArray,
    private val transmitNoncePrefix: ByteArray,
    private val receiveNoncePrefix: ByteArray,
    private val expectedSas: String,
    val peerFingerprint: String
) : AutoCloseable {

    companion object {
        private const val TAG_LENGTH_BITS = 128
        private const val NONCE_LENGTH = 12
        private const val MAX_FRAME_SIZE = 1024 * 1024 + 64

        fun create(
            socket: Socket,
            expectedSas: String,
            peerFingerprint: String,
            transmitKey: ByteArray,
            receiveKey: ByteArray,
            transmitNoncePrefix: ByteArray,
            receiveNoncePrefix: ByteArray
        ): EchorSecureChannel {

            return EchorSecureChannel(
                socket,
                DataInputStream(
                    BufferedInputStream(socket.getInputStream())
                ),
                DataOutputStream(
                    BufferedOutputStream(socket.getOutputStream())
                ),
                transmitKey,
                receiveKey,
                transmitNoncePrefix,
                receiveNoncePrefix,
                expectedSas,
                peerFingerprint
            )
        }
    }

    private var sendCounter = 0L
    private var receiveCounter = 0L

    @Volatile
    private var verified = false

    val isVerified: Boolean
        get() = verified

    fun confirmShortAuthenticationString(
        suppliedSas: String
    ) {

        val supplied = normalize(suppliedSas)
        val expected = normalize(expectedSas)

        require(
            MessageDigest.isEqual(
                supplied.toByteArray(),
                expected.toByteArray()
            )
        ) {
            "Peer authentication failed."
        }

        verified = true
    }

    fun confirmPeerFingerprint(
        suppliedFingerprint: String
    ) {

        require(
            MessageDigest.isEqual(
                suppliedFingerprint.lowercase().toByteArray(),
                peerFingerprint.lowercase().toByteArray()
            )
        ) {
            "Peer fingerprint mismatch."
        }

        verified = true
    }

    private fun normalize(value: String): String {
        return value
            .replace("-", "")
            .replace(" ", "")
            .uppercase()
    }

    @Synchronized
    fun send(plaintext: ByteArray) {

        check(verified)
        check(!socket.isClosed)

        require(plaintext.size <= MAX_FRAME_SIZE - 32)

        check(sendCounter < Long.MAX_VALUE)

        val counter = sendCounter

        val ciphertext = encrypt(
            transmitKey,
            nonce(transmitNoncePrefix, counter),
            aad(counter),
            plaintext
        )

        output.writeInt(8 + ciphertext.size)
        output.writeLong(counter)
        output.write(ciphertext)
        output.flush()

        sendCounter++
    }

    @Synchronized
    fun receive(): ByteArray {

        check(verified)
        check(!socket.isClosed)

        val frameLength = input.readInt()

        require(frameLength in 24..MAX_FRAME_SIZE)

        val counter = input.readLong()

        require(counter == receiveCounter) {
            "Invalid or replayed message sequence."
        }

        val ciphertext = ByteArray(frameLength - 8)

        input.readFully(ciphertext)

        val plaintext = decrypt(
            receiveKey,
            nonce(receiveNoncePrefix, counter),
            aad(counter),
            ciphertext
        )

        receiveCounter++

        return plaintext
    }

    private fun encrypt(
        key: ByteArray,
        nonce: ByteArray,
        aad: ByteArray,
        plaintext: ByteArray
    ): ByteArray {

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")

        cipher.init(
            Cipher.ENCRYPT_MODE,
            SecretKeySpec(key, "AES"),
            GCMParameterSpec(TAG_LENGTH_BITS, nonce)
        )

        cipher.updateAAD(aad)

        return cipher.doFinal(plaintext)
    }

    private fun decrypt(
        key: ByteArray,
        nonce: ByteArray,
        aad: ByteArray,
        ciphertext: ByteArray
    ): ByteArray {

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")

        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(key, "AES"),
            GCMParameterSpec(TAG_LENGTH_BITS, nonce)
        )

        cipher.updateAAD(aad)

        return cipher.doFinal(ciphertext)
    }

    private fun nonce(
        prefix: ByteArray,
        counter: Long
    ): ByteArray {

        require(prefix.size == 4)

        return ByteBuffer.allocate(NONCE_LENGTH)
            .put(prefix)
            .putLong(counter)
            .array()
    }

    private fun aad(counter: Long): ByteArray {
        return ByteBuffer.allocate(8)
            .putLong(counter)
            .array()
    }

    override fun close() {

        verified = false

        transmitKey.fill(0)
        receiveKey.fill(0)

        transmitNoncePrefix.fill(0)
        receiveNoncePrefix.fill(0)

        runCatching {
            socket.close()
        }
    }
}
