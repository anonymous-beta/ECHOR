
package com.anonymousbeta.echor.security

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.Socket
import java.nio.ByteBuffer
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class EchorHandshakeResult(
    val peerFingerprint: String,
    val peerPublicKey: String,
    val shortAuthenticationString: String,
    val channel: EchorSecureChannel
)

object EchorHandshake {

    private const val MAGIC = 0x45434852
    private const val VERSION = 1

    private const val MAX_HANDSHAKE_SIZE = 16384

    private const val NONCE_SIZE = 32

    private const val IDENTITY_KEY_MAX = 2048
    private const val EPHEMERAL_KEY_MAX = 2048
    private const val SIGNATURE_MAX = 512

    private const val HKDF_OUTPUT_SIZE = 72

    private val random = SecureRandom()

    private data class Hello(
        val nonce: ByteArray,
        val identityKey: ByteArray,
        val ephemeralKey: ByteArray,
        val signature: ByteArray,
        val encoded: ByteArray
    )

    fun establish(
        socket: Socket,
        identity: EchorIdentity
    ): EchorHandshakeResult {

        require(!socket.isClosed) {
            "Socket is closed."
        }

        socket.tcpNoDelay = true
        socket.keepAlive = true
        socket.soTimeout = 15000

        val input = DataInputStream(
            socket.getInputStream()
        )

        val output = DataOutputStream(
            socket.getOutputStream()
        )

        val ephemeral = generateEphemeralKeyPair()

        val localHello = createHello(
            identity,
            ephemeral
        )

        writeFrame(output, localHello.encoded)

        val remoteEncoded = readFrame(input)

        val remoteHello = parseHello(remoteEncoded)

        val remotePublicKey =
            PeerIdentityManager.decodePublicKey(
                remoteHello.identityKey
            )

        val signedData = signaturePayload(
            remoteHello.nonce,
            remoteHello.ephemeralKey
        )

        require(
            PeerIdentityManager.verify(
                remotePublicKey,
                signedData,
                remoteHello.signature
            )
        ) {
            "Peer identity signature verification failed."
        }

        val peerFingerprint =
            PeerIdentityManager.fingerprint(
                remoteHello.identityKey
            )

        require(
            peerFingerprint != identity.fingerprint
        ) {
            "Self-connection rejected."
        }

        val remoteEphemeralKey =
            PeerIdentityManager.decodePublicKey(
                remoteHello.ephemeralKey
            )

        val sharedSecret = deriveSharedSecret(
            ephemeral,
            remoteEphemeralKey
        )

        val transcript = canonicalTranscript(
            localHello.encoded,
            remoteHello.encoded
        )

        val transcriptHash = sha256(transcript)

        val sessionMaterial = hkdf(
            inputKeyMaterial = sharedSecret,
            salt = transcriptHash,
            info = "ECHOR-SESSION-v1".toByteArray(),
            outputLength = HKDF_OUTPUT_SIZE
        )

        val localIsFirst =
            identity.fingerprint < peerFingerprint

        val keyA = sessionMaterial.copyOfRange(0, 32)
        val keyB = sessionMaterial.copyOfRange(32, 64)

        val nonceA = sessionMaterial.copyOfRange(64, 68)
        val nonceB = sessionMaterial.copyOfRange(68, 72)

        val transmitKey = if (localIsFirst) {
            keyA
        } else {
            keyB
        }

        val receiveKey = if (localIsFirst) {
            keyB
        } else {
            keyA
        }

        val transmitPrefix = if (localIsFirst) {
            nonceA
        } else {
            nonceB
        }

        val receivePrefix = if (localIsFirst) {
            nonceB
        } else {
            nonceA
        }

        val sasHash = sha256(
            transcript + sharedSecret
        )

        val sas = sasHash
            .take(6)
            .joinToString("") {
                "%02X".format(it.toInt() and 0xFF)
            }

        val peerPublicKey = android.util.Base64
            .encodeToString(
                remoteHello.identityKey,
                android.util.Base64.NO_WRAP or
                    android.util.Base64.URL_SAFE
            )

        sharedSecret.fill(0)
        sessionMaterial.fill(0)

        val channel = EchorSecureChannel.create(
            socket = socket,
            expectedSas = sas,
            peerFingerprint = peerFingerprint,
            transmitKey = transmitKey,
            receiveKey = receiveKey,
            transmitNoncePrefix = transmitPrefix,
            receiveNoncePrefix = receivePrefix
        )

        return EchorHandshakeResult(
            peerFingerprint = peerFingerprint,
            peerPublicKey = peerPublicKey,
            shortAuthenticationString = sas,
            channel = channel
        )
    }

    private fun generateEphemeralKeyPair(): KeyPair {

        val generator = KeyPairGenerator.getInstance("EC")

        generator.initialize(
            ECGenParameterSpec("secp256r1"),
            random
        )

        return generator.generateKeyPair()
    }

    private fun createHello(
        identity: EchorIdentity,
        ephemeral: KeyPair
    ): Hello {

        val nonce = ByteArray(NONCE_SIZE)

        random.nextBytes(nonce)

        val ephemeralEncoded =
            ephemeral.public.encoded

        val signature = PeerIdentityManager.sign(
            identity,
            signaturePayload(
                nonce,
                ephemeralEncoded
            )
        )

        val encoded = ByteArrayOutputStream().use { bytes ->

            DataOutputStream(bytes).use { output ->

                output.writeInt(MAGIC)
                output.writeByte(VERSION)

                output.write(nonce)

                output.writeShort(
                    identity.encodedPublicKey.size
                )

                output.write(
                    identity.encodedPublicKey
                )

                output.writeShort(
                    ephemeralEncoded.size
                )

                output.write(ephemeralEncoded)

                output.writeShort(signature.size)

                output.write(signature)
            }

            bytes.toByteArray()
        }

        return Hello(
            nonce = nonce,
            identityKey = identity.encodedPublicKey,
            ephemeralKey = ephemeralEncoded,
            signature = signature,
            encoded = encoded
        )
    }

    private fun signaturePayload(
        nonce: ByteArray,
        ephemeralKey: ByteArray
    ): ByteArray {

        return ByteArrayOutputStream().use { bytes ->

            DataOutputStream(bytes).use { output ->

                output.writeInt(MAGIC)
                output.writeByte(VERSION)

                output.write(nonce)

                output.writeShort(ephemeralKey.size)
                output.write(ephemeralKey)
            }

            bytes.toByteArray()
        }
    }

    private fun parseHello(
        encoded: ByteArray
    ): Hello {

        require(encoded.size <= MAX_HANDSHAKE_SIZE)

        val input = DataInputStream(
            ByteArrayInputStream(encoded)
        )

        require(input.readInt() == MAGIC) {
            "Invalid ECHOR handshake."
        }

        require(input.readUnsignedByte() == VERSION) {
            "Unsupported ECHOR protocol version."
        }

        val nonce = ByteArray(NONCE_SIZE)

        input.readFully(nonce)

        val identityLength = input.readUnsignedShort()

        require(identityLength in 1..IDENTITY_KEY_MAX)

        val identityKey = ByteArray(identityLength)

        input.readFully(identityKey)

        val ephemeralLength = input.readUnsignedShort()

        require(ephemeralLength in 1..EPHEMERAL_KEY_MAX)

        val ephemeralKey = ByteArray(ephemeralLength)

        input.readFully(ephemeralKey)

        val signatureLength = input.readUnsignedShort()

        require(signatureLength in 1..SIGNATURE_MAX)

        val signature = ByteArray(signatureLength)

        input.readFully(signature)

        require(input.available() == 0) {
            "Unexpected handshake data."
        }

        return Hello(
            nonce = nonce,
            identityKey = identityKey,
            ephemeralKey = ephemeralKey,
            signature = signature,
            encoded = encoded
        )
    }

    private fun writeFrame(
        output: DataOutputStream,
        data: ByteArray
    ) {

        require(data.size <= MAX_HANDSHAKE_SIZE)

        output.writeInt(data.size)
        output.write(data)
        output.flush()
    }

    private fun readFrame(
        input: DataInputStream
    ): ByteArray {

        val length = input.readInt()

        require(length in 1..MAX_HANDSHAKE_SIZE) {
            "Invalid handshake frame size."
        }

        return ByteArray(length).also {
            input.readFully(it)
        }
    }

    private fun deriveSharedSecret(
        local: KeyPair,
        remotePublicKey: java.security.PublicKey
    ): ByteArray {

        val agreement = KeyAgreement.getInstance("ECDH")

        agreement.init(local.private)
        agreement.doPhase(remotePublicKey, true)

        return agreement.generateSecret()
    }

    private fun canonicalTranscript(
        first: ByteArray,
        second: ByteArray
    ): ByteArray {

        val ordered = listOf(first, second).sortedWith(
            Comparator { a, b ->
                compareBytes(a, b)
            }
        )

        return ByteArrayOutputStream().use { bytes ->

            DataOutputStream(bytes).use { output ->

                ordered.forEach {
                    output.writeInt(it.size)
                    output.write(it)
                }
            }

            bytes.toByteArray()
        }
    }

    private fun compareBytes(
        a: ByteArray,
        b: ByteArray
    ): Int {

        val common = minOf(a.size, b.size)

        for (i in 0 until common) {

            val left = a[i].toInt() and 0xFF
            val right = b[i].toInt() and 0xFF

            if (left != right) {
                return left.compareTo(right)
            }
        }

        return a.size.compareTo(b.size)
    }

    private fun sha256(
        data: ByteArray
    ): ByteArray {

        return MessageDigest
            .getInstance("SHA-256")
            .digest(data)
    }

    private fun hkdf(
        inputKeyMaterial: ByteArray,
        salt: ByteArray,
        info: ByteArray,
        outputLength: Int
    ): ByteArray {

        val mac = Mac.getInstance("HmacSHA256")

        mac.init(
            SecretKeySpec(salt, "HmacSHA256")
        )

        val pseudorandomKey = mac.doFinal(
            inputKeyMaterial
        )

        val output = ByteArrayOutputStream()

        var previous = ByteArray(0)
        var counter = 1

        while (output.size() < outputLength) {

            mac.init(
                SecretKeySpec(
                    pseudorandomKey,
                    "HmacSHA256"
                )
            )

            mac.update(previous)
            mac.update(info)
            mac.update(counter.toByte())

            previous = mac.doFinal()

            output.write(previous)

            counter++
        }

        val result = output.toByteArray()
            .copyOf(outputLength)

        pseudorandomKey.fill(0)
        previous.fill(0)

        return result
    }
}
