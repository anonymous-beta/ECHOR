
package com.anonymousbeta.echor.security

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.Socket
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean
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
        private const val MAX_PLAINTEXT_SIZE = 1024 * 1024
        private const val MAX_FRAME_SIZE =
            8 + MAX_PLAINTEXT_SIZE + 16

        fun create(
            socket: Socket,
            expectedSas: String,
            peerFingerprint: String,
            transmitKey: ByteArray,
            receiveKey: ByteArray,
            transmitNoncePrefix: ByteArray,
            receiveNoncePrefix: ByteArray
        ): EchorSecureChannel {

            require(transmitKey.size == 32) {
                "Invalid transmission key."
            }

            require(receiveKey.size == 32) {
                "Invalid reception key."
            }

            require(transmitNoncePrefix.size == 4) {
                "Invalid transmission nonce prefix."
            }

            require(receiveNoncePrefix.size == 4) {
                "Invalid reception nonce prefix."
            }

            require(peerFingerprint.matches(
                Regex("^[a-fA-F0-9]{64}$")
            )) {
                "Invalid peer fingerprint."
            }

            require(!socket.isClosed) {
                "Cannot create a channel for a closed socket."
            }

            return EchorSecureChannel(
                socket = socket,
                input = DataInputStream(
                    BufferedInputStream(socket.getInputStream())
                ),
                output = DataOutputStream(
                    BufferedOutputStream(socket.getOutputStream())
                ),
                transmitKey = transmitKey,
                receiveKey = receiveKey,
                transmitNoncePrefix = transmitNoncePrefix,
                receiveNoncePrefix = receiveNoncePrefix,
                expectedSas = expectedSas,
                peerFingerprint = peerFingerprint.lowercase()
            )
        }
    }

    /*
     * Sending and receiving MUST use separate locks.
     *
     * receive() can block while waiting for network data.
     * It must never prevent send() from acquiring its lock.
     */
    private val sendLock = Any()
    private val receiveLock = Any()

    private val closed = AtomicBoolean(false)

    private var sendCounter = 0L
    private var receiveCounter = 0L

    @Volatile
    private var verified = false

    val isVerified: Boolean
        get() = verified && !closed.get()

    val isClosed: Boolean
        get() = closed.get() || socket.isClosed

    fun confirmShortAuthenticationString(
        suppliedSas: String
    ) {

        check(!closed.get()) {
            "Secure channel is closed."
        }

        val supplied = normalize(suppliedSas)
        val expected = normalize(expectedSas)

        require(
            MessageDigest.isEqual(
                supplied.toByteArray(Charsets.UTF_8),
                expected.toByteArray(Charsets.UTF_8)
            )
        ) {
            "Peer authentication failed."
        }

        verified = true
    }

    fun confirmPeerFingerprint(
        suppliedFingerprint: String
    ) {

        check(!closed.get()) {
            "Secure channel is closed."
        }

        val supplied = suppliedFingerprint
            .trim()
            .lowercase()

        require(
            MessageDigest.isEqual(
                supplied.toByteArray(Charsets.UTF_8),
                peerFingerprint.toByteArray(Charsets.UTF_8)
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

    fun send(plaintext: ByteArray) {

        synchronized(sendLock) {

            check(!closed.get()) {
                "Secure channel is closed."
            }

            check(verified) {
                "Peer has not been authenticated."
            }

            check(!socket.isClosed) {
                "Connection is closed."
            }

            require(plaintext.size <= MAX_PLAINTEXT_SIZE) {
                "Message exceeds the maximum permitted size."
            }

            check(sendCounter < Long.MAX_VALUE) {
                "Transmission counter exhausted."
            }

            val counter = sendCounter

            val ciphertext = encrypt(
                key = transmitKey,
                nonce = nonce(transmitNoncePrefix, counter),
                aad = aad(counter),
                plaintext = plaintext
            )

            val frameLength = 8 + ciphertext.size

            require(frameLength in 24..MAX_FRAME_SIZE) {
                "Invalid outgoing frame size."
            }

            output.writeInt(frameLength)
            output.writeLong(counter)
            output.write(ciphertext)
            output.flush()

            sendCounter++
        }
    }

    fun receive(): ByteArray {

        synchronized(receiveLock) {

            check(!closed.get()) {
                "Secure channel is closed."
            }

            check(verified) {
                "Peer has not been authenticated."
            }

            check(!socket.isClosed) {
                "Connection is closed."
            }

            val frameLength = input.readInt()

            require(frameLength in 24..MAX_FRAME_SIZE) {
                "Invalid incoming frame size."
            }

            val counter = input.readLong()

            require(counter == receiveCounter) {
                "Invalid or replayed message sequence."
            }

            val ciphertext = ByteArray(frameLength - 8)

            input.readFully(ciphertext)

            val plaintext = decrypt(
                key = receiveKey,
                nonce = nonce(receiveNoncePrefix, counter),
                aad = aad(counter),
                ciphertext = ciphertext
            )

            receiveCounter++

            return plaintext
        }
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

        if (!closed.compareAndSet(false, true)) {
            return
        }

        verified = false

        /*
         * Closing the socket first unblocks a receiver waiting
         * for network input.
         */
        runCatching {
            socket.close()
        }

        /*
         * Wait for any active cryptographic operation before
         * clearing the key material.
         */
        synchronized(sendLock) {
            synchronized(receiveLock) {

                transmitKey.fill(0)
                receiveKey.fill(0)

                transmitNoncePrefix.fill(0)
                receiveNoncePrefix.fill(0)
            }
        }
    }
}
