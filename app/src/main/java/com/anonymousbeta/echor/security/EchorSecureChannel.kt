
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

class EchorSecureChannel internal constructor(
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

        val supplied = suppliedSas
            .replace("-", "")
            .replace(" ", "")
            .uppercase()

        val expected = expectedSas
            .replace("-", "")
            .replace(" ", "")
            .uppercase()

        val matches = MessageDigest.isEqual(
            supplied.toByteArray(Charsets.US_ASCII),
            expected.toByteArray(Charsets.US_ASCII)
        )

        require(matches) {
            "Peer authentication failed."
        }

        verified = true
    }

    fun confirmPeerFingerprint(
        suppliedFingerprint: String
    ) {

        val supplied = suppliedFingerprint.lowercase()

        require(
            MessageDigest.isEqual(
                supplied.toByteArray(),
                peerFingerprint.toByteArray()
            )
        ) {
            "Peer fingerprint mismatch."
        }

        verified = true
    }

    @Synchronized
    fun send(plaintext: ByteArray) {

        check(verified) {
            "Peer must be verified before sending data."
        }

        check(!socket.isClosed) {
            "Connection is closed."
        }

        require(plaintext.size <= MAX_FRAME_SIZE - 32) {
            "Message exceeds maximum frame size."
        }

        check(sendCounter < Long.MAX_VALUE) {
            "Transmit sequence exhausted."
        }

        val counter = sendCounter

        val ciphertext = encrypt(
            transmitKey,
            createNonce(
                transmitNoncePrefix,
                counter
            ),
            createAad(counter),
            plaintext
        )

        val frameLength = 8 + ciphertext.size

        output.writeInt(frameLength)
        output.writeLong(counter)
        output.write(ciphertext)
        output.flush()

        sendCounter++
    }

    @Synchronized
    fun receive(): ByteArray {

        check(verified) {
            "Peer must be verified before receiving application data."
        }

        check(!socket.isClosed) {
            "Connection is closed."
        }

        val frameLength = input.readInt()

        require(
            frameLength in 24..MAX_FRAME_SIZE
        ) {
            "Invalid encrypted frame length."
        }

        val counter = input.readLong()

        require(counter == receiveCounter) {
            "Unexpected message sequence."
        }

        val ciphertextLength = frameLength - 8

        val ciphertext = ByteArray(ciphertextLength)

        input.readFully(ciphertext)

        val plaintext = decrypt(
            receiveKey,
            createNonce(
                receiveNoncePrefix,
                counter
            ),
            createAad(counter),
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

        val cipher = Cipher.getInstance(
            "AES/GCM/NoPadding"
        )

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

        val cipher = Cipher.getInstance(
            "AES/GCM/NoPadding"
        )

        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(key, "AES"),
            GCMParameterSpec(TAG_LENGTH_BITS, nonce)
        )

        cipher.updateAAD(aad)

        return cipher.doFinal(ciphertext)
    }

    private fun createNonce(
        prefix: ByteArray,
        counter: Long
    ): ByteArray {

        require(prefix.size == 4)

        return ByteBuffer
            .allocate(NONCE_LENGTH)
            .put(prefix)
            .putLong(counter)
            .array()
    }

    private fun createAad(
        counter: Long
    ): ByteArray {

        return ByteBuffer
            .allocate(8)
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

    internal companion object Factory {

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
                peerFingerprint = peerFingerprint
            )
        }
    }
}
