
package com.anonymousbeta.echor.network

import android.content.Context
import com.anonymousbeta.echor.security.EchorHandshake
import com.anonymousbeta.echor.security.PeerIdentityManager
import com.anonymousbeta.echor.security.PeerTrustStore
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

interface EchorConnectionListener {

    fun onPendingVerification(session: PeerSession)

    fun onPeerConnected(session: PeerSession)

    fun onPeerDisconnected(fingerprint: String)

    fun onMessage(message: PeerMessage)

    fun onError(error: String)
}

class PeerConnectionManager(
    context: Context
) : AutoCloseable {

    private val appContext = context.applicationContext

    private val identity =
        PeerIdentityManager.getOrCreateIdentity()

    private val sessions =
        ConcurrentHashMap<String, PeerSession>()

    private val workers: ExecutorService =
        Executors.newCachedThreadPool()

    @Volatile
    private var listener: EchorConnectionListener? = null

    @Volatile
    private var server: EchorSocketServer? = null

    fun setListener(
        connectionListener: EchorConnectionListener?
    ) {
        listener = connectionListener
    }

    fun startListening(port: Int = 47832) {

        if (server?.isRunning() == true) {
            return
        }

        server?.close()

        val socketServer = EchorSocketServer(
            port = port,
            onConnection = { socket ->
                processIncoming(socket)
            },
            onError = { error ->
                listener?.onError(
                    error.message ?: "Socket server error."
                )
            }
        )

        server = socketServer

        socketServer.start()
    }

    fun isListening(): Boolean {
        return server?.isRunning() == true
    }

    private fun processIncoming(socket: Socket) {

        try {

            val handshake = EchorHandshake.establish(
                socket,
                identity
            )

            registerPending(
                handshake.peerFingerprint,
                handshake.peerPublicKey,
                handshake.shortAuthenticationString,
                handshake.channel
            )

        } catch (e: Exception) {

            runCatching {
                socket.close()
            }

            listener?.onError(
                e.message ?: "Incoming handshake failed."
            )
        }
    }

    fun connect(endpoint: PeerEndpoint) {

        workers.execute {

            var socket: Socket? = null

            try {

                socket = EchorSocketClient.connect(
                    endpoint
                )

                val handshake = EchorHandshake.establish(
                    socket,
                    identity
                )

                registerPending(
                    handshake.peerFingerprint,
                    handshake.peerPublicKey,
                    handshake.shortAuthenticationString,
                    handshake.channel
                )

            } catch (e: Exception) {

                runCatching {
                    socket?.close()
                }

                listener?.onError(
                    e.message ?: "Connection failed."
                )
            }
        }
    }

    private fun registerPending(
        fingerprint: String,
        publicKey: String,
        authenticationCode: String,
        channel: com.anonymousbeta.echor.security.EchorSecureChannel
    ) {

        val session = PeerSession(
            fingerprint = fingerprint,
            publicKey = publicKey,
            authenticationCode = authenticationCode,
            channel = channel,
            onMessage = { message ->
                listener?.onMessage(message)
            },
            onStateChanged = { state ->

                if (state == PeerSessionState.CONNECTED) {
                    listener?.onPeerConnected(sessionReference(fingerprint))
                }

                if (state == PeerSessionState.DISCONNECTED) {
                    sessions.remove(fingerprint)
                    listener?.onPeerDisconnected(fingerprint)
                }
            }
        )

        val previous = sessions.putIfAbsent(
            fingerprint,
            session
        )

        if (previous != null) {
            session.close()
            return
        }

        listener?.onPendingVerification(session)
    }

    private fun sessionReference(
        fingerprint: String
    ): PeerSession {
        return sessions[fingerprint]
            ?: throw IllegalStateException("Session unavailable.")
    }

    fun confirmPeer(
        fingerprint: String,
        authenticationCode: String,
        displayName: String
    ) {

        val session = sessions[fingerprint]
            ?: throw IllegalArgumentException("Unknown peer.")

        session.confirm(
            authenticationCode,
            displayName
        )

        PeerTrustStore.remember(
            appContext,
            fingerprint,
            displayName
        )
    }

    fun confirmPeerFingerprint(
        fingerprint: String,
        displayName: String
    ) {

        val session = sessions[fingerprint]
            ?: throw IllegalArgumentException("Unknown peer.")

        session.confirmFingerprint(
            fingerprint,
            displayName
        )

        PeerTrustStore.remember(
            appContext,
            fingerprint,
            displayName
        )
    }

    fun sendMessage(
        fingerprint: String,
        message: String
    ) {

        val session = sessions[fingerprint]
            ?: throw IllegalArgumentException("Peer is not connected.")

        session.send(message)
    }

    fun disconnectPeer(fingerprint: String) {

        sessions.remove(fingerprint)?.close()
    }

    fun getSessions(): List<PeerSession> {
        return sessions.values.toList()
    }

    fun getConnectedPeers(): List<PeerSession> {
        return sessions.values.filter {
            it.state == PeerSessionState.CONNECTED
        }
    }

    override fun close() {

        sessions.values.forEach {
            it.close()
        }

        sessions.clear()

        server?.close()
        server = null

        workers.shutdownNow()
    }
}
