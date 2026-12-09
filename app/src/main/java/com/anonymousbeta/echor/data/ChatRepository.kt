
package com.anonymousbeta.echor.data

import android.content.Context
import com.anonymousbeta.echor.network.EchorConnectionListener
import com.anonymousbeta.echor.network.EchorConnectionRepository
import com.anonymousbeta.echor.network.PeerMessage
import com.anonymousbeta.echor.network.PeerSession

object ChatRepository {

    @Volatile
    private var initialized = false

    @Volatile
    private var store: ConversationStore? = null

    private val observers =
        java.util.concurrent.CopyOnWriteArraySet<ChatRepositoryListener>()

    private val connectionListener =
        object : EchorConnectionListener {

            override fun onPendingVerification(
                session: PeerSession
            ) {
            }

            override fun onPeerConnected(
                session: PeerSession
            ) {
                observers.forEach {
                    it.onPeerUpdated(session.fingerprint)
                }
            }

            override fun onPeerDisconnected(
                fingerprint: String
            ) {
                observers.forEach {
                    it.onPeerUpdated(fingerprint)
                }
            }

            override fun onMessage(
                message: PeerMessage
            ) {

                try {

                    database().insertMessage(
                        peerFingerprint = message.peerFingerprint,
                        content = message.content,
                        timestamp = message.receivedAt,
                        outgoing = message.outgoing
                    )

                    observers.forEach {
                        it.onNewMessage(message)
                    }

                } catch (e: Exception) {

                    observers.forEach {
                        it.onStorageError(
                            e.message ?: "Message storage failed."
                        )
                    }
                }
            }

            override fun onError(error: String) {
                observers.forEach {
                    it.onStorageError(error)
                }
            }
        }

    @Synchronized
    fun initialize(context: Context) {

        if (initialized) return

        store = ConversationStore(
            context.applicationContext
        )

        EchorConnectionRepository.addListener(
            connectionListener
        )

        initialized = true
    }

    private fun database(): ConversationStore {
        return store ?: throw IllegalStateException(
            "ChatRepository has not been initialized."
        )
    }

    fun addListener(
        listener: ChatRepositoryListener
    ) {
        observers.add(listener)
    }

    fun removeListener(
        listener: ChatRepositoryListener
    ) {
        observers.remove(listener)
    }

    fun sendMessage(
        fingerprint: String,
        content: String
    ) {

        require(content.isNotBlank()) {
            "Message cannot be empty."
        }

        require(content.length <= 1_000_000) {
            "Message is too large."
        }

        EchorConnectionRepository.sendMessage(
            fingerprint,
            content
        )
    }

    fun getConversation(
        fingerprint: String,
        limit: Int = 200
    ): List<StoredChatMessage> {

        return database().getMessages(
            fingerprint,
            limit
        )
    }

    fun getConversations(): List<ConversationPreview> {
        return database().getConversations()
    }

    fun deleteConversation(
        fingerprint: String
    ) {
        database().deleteConversation(fingerprint)

        observers.forEach {
            it.onConversationDeleted(fingerprint)
        }
    }

    fun getTotalMessageCount(): Int {
        return database().getTotalMessageCount()
    }

    fun clearHistory() {
        database().clearAllMessages()
    }
}

interface ChatRepositoryListener {

    fun onNewMessage(message: PeerMessage)

    fun onPeerUpdated(fingerprint: String)

    fun onConversationDeleted(fingerprint: String)

    fun onStorageError(error: String)
}
