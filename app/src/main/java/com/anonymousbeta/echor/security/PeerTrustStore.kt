
package com.anonymousbeta.echor.security

import android.content.Context

data class TrustedPeer(
    val fingerprint: String,
    val displayName: String,
    val trustedAt: Long
)

object PeerTrustStore {

    private const val PREFERENCES =
        "echor_trusted_peers"

    private const val PREFIX = "peer_"

    private val fingerprintPattern =
        Regex("^[a-fA-F0-9]{64}$")

    fun remember(
        context: Context,
        fingerprint: String,
        displayName: String
    ) {

        requireValidFingerprint(fingerprint)

        val name = displayName.trim()

        require(name.isNotBlank()) {
            "Peer name cannot be empty."
        }

        require(name.length <= 32) {
            "Peer name is too long."
        }

        val preferences = context.getSharedPreferences(
            PREFERENCES,
            Context.MODE_PRIVATE
        )

        preferences.edit()
            .putString(
                PREFIX + fingerprint.lowercase(),
                name
            )
            .putLong(
                timestampKey(fingerprint),
                System.currentTimeMillis()
            )
            .apply()
    }

    fun isTrusted(
        context: Context,
        fingerprint: String
    ): Boolean {

        if (!fingerprintPattern.matches(fingerprint)) {
            return false
        }

        return context.getSharedPreferences(
            PREFERENCES,
            Context.MODE_PRIVATE
        ).contains(
            PREFIX + fingerprint.lowercase()
        )
    }

    fun getTrustedPeers(
        context: Context
    ): List<TrustedPeer> {

        val preferences = context.getSharedPreferences(
            PREFERENCES,
            Context.MODE_PRIVATE
        )

        return preferences.all.mapNotNull { entry ->

            val key = entry.key

            if (!key.startsWith(PREFIX)) {
                return@mapNotNull null
            }

            val fingerprint = key.removePrefix(PREFIX)

            if (!fingerprintPattern.matches(fingerprint)) {
                return@mapNotNull null
            }

            val displayName = entry.value as? String
                ?: return@mapNotNull null

            TrustedPeer(
                fingerprint = fingerprint,
                displayName = displayName,
                trustedAt = preferences.getLong(
                    timestampKey(fingerprint),
                    0L
                )
            )
        }.sortedByDescending {
            it.trustedAt
        }
    }

    fun rename(
        context: Context,
        fingerprint: String,
        newName: String
    ) {

        requireValidFingerprint(fingerprint)

        val name = newName.trim()

        require(name.isNotBlank() && name.length <= 32)

        context.getSharedPreferences(
            PREFERENCES,
            Context.MODE_PRIVATE
        ).edit()
            .putString(
                PREFIX + fingerprint.lowercase(),
                name
            )
            .apply()
    }

    fun forget(
        context: Context,
        fingerprint: String
    ) {

        requireValidFingerprint(fingerprint)

        context.getSharedPreferences(
            PREFERENCES,
            Context.MODE_PRIVATE
        ).edit()
            .remove(PREFIX + fingerprint.lowercase())
            .remove(timestampKey(fingerprint))
            .apply()
    }

    private fun timestampKey(
        fingerprint: String
    ): String {
        return "trusted_at_${fingerprint.lowercase()}"
    }

    private fun requireValidFingerprint(
        fingerprint: String
    ) {
        require(
            fingerprintPattern.matches(fingerprint)
        ) {
            "Invalid peer fingerprint."
        }
    }
}
