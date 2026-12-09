
package com.anonymousbeta.echor.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec

data class EchorIdentity(
    val publicKey: PublicKey,
    internal val privateKey: PrivateKey,
    val encodedPublicKey: ByteArray,
    val fingerprint: String
)

object PeerIdentityManager {

    private const val KEY_ALIAS = "echor_device_identity_v1"

    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"

    private fun getKeyStore(): KeyStore {
        return KeyStore.getInstance(KEYSTORE_PROVIDER).apply {
            load(null)
        }
    }

    private fun generateIdentity() {

        val generator = KeyPairGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_EC,
            KEYSTORE_PROVIDER
        )

        val specification = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_SIGN or
                KeyProperties.PURPOSE_VERIFY
        )
            .setAlgorithmParameterSpec(
                ECGenParameterSpec("secp256r1")
            )
            .setDigests(
                KeyProperties.DIGEST_SHA256
            )
            .setUserAuthenticationRequired(false)
            .build()

        generator.initialize(specification)

        generator.generateKeyPair()
    }

    fun getOrCreateIdentity(): EchorIdentity {

        val keyStore = getKeyStore()

        if (!keyStore.containsAlias(KEY_ALIAS)) {
            generateIdentity()
        }

        val privateKey = keyStore.getKey(
            KEY_ALIAS,
            null
        ) as? PrivateKey
            ?: throw IllegalStateException(
                "ECHOR private identity key unavailable."
            )

        val certificate = keyStore.getCertificate(
            KEY_ALIAS
        ) ?: throw IllegalStateException(
            "ECHOR identity certificate unavailable."
        )

        val publicKey = certificate.publicKey

        val encoded = publicKey.encoded

        return EchorIdentity(
            publicKey = publicKey,
            privateKey = privateKey,
            encodedPublicKey = encoded,
            fingerprint = fingerprint(encoded)
        )
    }

    fun sign(
        identity: EchorIdentity,
        data: ByteArray
    ): ByteArray {

        val signature = Signature.getInstance(
            "SHA256withECDSA"
        )

        signature.initSign(identity.privateKey)
        signature.update(data)

        return signature.sign()
    }

    fun verify(
        publicKey: PublicKey,
        data: ByteArray,
        signatureBytes: ByteArray
    ): Boolean {

        return try {

            val signature = Signature.getInstance(
                "SHA256withECDSA"
            )

            signature.initVerify(publicKey)
            signature.update(data)

            signature.verify(signatureBytes)

        } catch (_: Exception) {
            false
        }
    }

    fun decodePublicKey(
        encoded: ByteArray
    ): PublicKey {

        val factory = KeyFactory.getInstance("EC")

        return factory.generatePublic(
            X509EncodedKeySpec(encoded)
        )
    }

    fun fingerprint(
        encodedPublicKey: ByteArray
    ): String {

        val digest = MessageDigest.getInstance(
            "SHA-256"
        ).digest(encodedPublicKey)

        return digest.joinToString("") {
            "%02x".format(it.toInt() and 0xFF)
        }
    }

    fun verifyFingerprint(
        encodedPublicKey: ByteArray,
        expectedFingerprint: String
    ): Boolean {

        return MessageDigest.isEqual(
            fingerprint(encodedPublicKey).toByteArray(),
            expectedFingerprint.lowercase().toByteArray()
        )
    }

    fun exportPublicIdentity(): String {

        val identity = getOrCreateIdentity()

        return android.util.Base64.encodeToString(
            identity.encodedPublicKey,
            android.util.Base64.NO_WRAP or
                android.util.Base64.URL_SAFE
        )
    }
}
