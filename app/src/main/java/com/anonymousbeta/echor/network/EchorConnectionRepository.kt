
package com.anonymousbeta.echor.network

import android.content.Context
import java.util.concurrent.CopyOnWriteArraySet

object EchorConnectionRepository {

    private val listeners =
        CopyOnWriteArraySet<EchorConnectionListener>()

    @Volatile
    private var manager: PeerConnectionManager? = null

    fun initialize(context: Context) {

        if (manager != null) return

        synchronized(this) {

            if (manager == null) {

                val instance = PeerConnectionManager(context)

                instance.setListener(
                    object : EchorConnectionListener {

                        override fun onPendingVerification(
                            session: PeerSession
                        ) {
                            listeners.forEach {
                                it.onPendingVerification(session)
                            }
                        }

                        override fun onPeerConnected(
                            session: PeerSession
                        ) {
                            listeners.forEach {
                                it.onPeerConnected(session)
                            }
                        }

                        override fun onPeerDisconnected(
                            fingerprint: String
                        ) {
                            listeners.forEach {
                                it.onPeerDisconnected(fingerprint)
                            }
                        }

                        override fun onMessage(
                            message: PeerMessage
                        ) {
                            listeners.forEach {
                                it.onMessage(message)
                            }
                        }

                        override fun onError(error: String) {
                            listeners.forEach {
                                it.onError(error)
                            }
                        }
                    }
                )

                manager = instance
            }
        }
    }

    fun addListener(listener: EchorConnectionListener) {
        listeners.add(listener)
    }

    fun removeListener(listener: EchorConnectionListener) {
        listeners.remove(listener)
    }

    fun startListening(port: Int = 47832) {
        requireManager().startListening(port)
    }

    fun connect(endpoint: PeerEndpoint) {
        requireManager().connect(endpoint)
    }

    fun confirmPeer(
        fingerprint: String,
        code: String,
        name: String
    ) {
        requireManager().confirmPeer(
            fingerprint,
            code,
            name
        )
    }

    fun sendMessage(
        fingerprint: String,
        message: String
    ) {
        requireManager().sendMessage(
            fingerprint,
            message
        )
    }

    fun disconnectPeer(fingerprint: String) {
        requireManager().disconnectPeer(fingerprint)
    }

    fun getConnectedPeers(): List<PeerSession> {
        return requireManager().getConnectedPeers()
    }

    fun getAllSessions(): List<PeerSession> {
        return requireManager().getSessions()
    }

    private fun requireManager(): PeerConnectionManager {
        return manager ?: throw IllegalStateException(
            "ECHOR connection repository has not been initialized."
        )
    }
}
