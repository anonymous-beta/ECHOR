
package com.anonymousbeta.echor.network

import android.content.Context
import com.anonymousbeta.echor.security.EchorHandshake
import com.anonymousbeta.echor.security.EchorSecureChannel
import com.anonymousbeta.echor.security.PeerIdentityManager
import com.anonymousbeta.echor.security.PeerTrustStore
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicBoolean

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

    private val closed = AtomicBoolean(false)

    @Volatile
    private var listener: EchorConnectionListener? = null

    @Volatile
    private var server: EchorSocketServer? = null

    fun setListener(
        connectionListener: EchorConnectionListener?
    ) {
        listener = connectionListener
    }

    @Synchronized
    fun startListening(port: Int = 47832) {

        check(!closed.get()) {
            "ECHOR connection manager is closed."
        }

        require(port in 1..65535) {
            "Invalid listening port."
        }

        val existing = server

        if (existing?.isRunning() == true) {
            return
        }

        existing?.close()

        val socketServer = EchorSocketServer(
            port = port,
            onConnection = { socket ->
                processIncoming(socket)
            },
            onError = { error ->
                notifyError(
                    error.message ?: "ECHOR listener error."
                )
            }
        )

        server = socketServer

        try {
            socketServer.start()
        } catch (e: Exception) {
            if (server === socketServer) {
                server = null
            }

            socketServer.close()
            throw e
        }
    }

    @Synchronized
    fun stopListening() {

        val existing = server
        server = null

        existing?.close()
    }

    fun isListening(): Boolean {
        return server?.isRunning() == true
    }

    private fun processIncoming(socket: Socket) {

        var establishedChannel: EchorSecureChannel? = null

        try {

            if (closed.get()) {
                socket.close()
                return
            }

            val handshake = EchorHandshake.establish(
                socket,
                identity
            )

            establishedChannel = handshake.channel

            /*
             * EchorHandshake uses a temporary timeout to
             * prevent a peer from hanging the handshake.
             *
             * Remove that timeout after successful handshake.
             * Otherwise an idle authenticated conversation
             * disconnects after 15 seconds.
             */
            socket.soTimeout = 0

            if (closed.get()) {
                establishedChannel.close()
                return
            }

            registerPending(
                fingerprint = handshake.peerFingerprint,
                publicKey = handshake.peerPublicKey,
                authenticationCode =
                    handshake.shortAuthenticationString,
                channel = handshake.channel
            )

            establishedChannel = null

        } catch (e: Exception) {

            runCatching {
                establishedChannel?.close()
            }

            runCatching {
                socket.close()
            }

            if (!closed.get()) {
                notifyError(
                    e.message ?: "Incoming handshake failed."
                )
            }
        }
    }

    fun connect(endpoint: PeerEndpoint) {

        check(!closed.get()) {
            "ECHOR connection manager is closed."
        }

        try {

            workers.execute {

                var socket: Socket? = null
                var establishedChannel: EchorSecureChannel? = null

                try {

                    if (closed.get()) return@execute

                    socket = EchorSocketClient.connect(endpoint)

                    val handshake = EchorHandshake.establish(
                        socket,
                        identity
                    )

                    establishedChannel = handshake.channel

                    /*
                     * Clear the handshake-only timeout.
                     * Authenticated idle connections must remain
                     * open until explicitly disconnected.
                     */
                    socket.soTimeout = 0

                    if (closed.get()) {
                        establishedChannel.close()
                        return@execute
                    }

                    registerPending(
                        fingerprint = handshake.peerFingerprint,
                        publicKey = handshake.peerPublicKey,
                        authenticationCode =
                            handshake.shortAuthenticationString,
                        channel = handshake.channel
                    )

                    establishedChannel = null

                } catch (e: Exception) {

                    runCatching {
                        establishedChannel?.close()
                    }

                    runCatching {
                        socket?.close()
                    }

                    if (!closed.get()) {
                        notifyError(
                            e.message ?: "Connection failed."
                        )
                    }
                }
            }

        } catch (e: RejectedExecutionException) {
            throw IllegalStateException(
                "ECHOR is shutting down and cannot accept connections.",
                e
            )
        }
    }

    private fun registerPending(
        fingerprint: String,
        publicKey: String,
        authenticationCode: String,
        channel: EchorSecureChannel
    ) {

        if (closed.get()) {
            channel.close()
            return
        }

        val normalizedFingerprint = fingerprint.lowercase()

        val session = PeerSession(
            fingerprint = normalizedFingerprint,
            publicKey = publicKey,
            authenticationCode = authenticationCode,
            channel = channel,
            onMessage = { message ->
                if (!closed.get()) {
                    notifyMessage(message)
                }
            },
            onStateChanged = { state ->

                when (state) {

                    PeerSessionState.CONNECTED -> {
                        sessions[normalizedFingerprint]?.let {
                            if (!closed.get()) {
                                notifyPeerConnected(it)
                            }
                        }
                    }

                    PeerSessionState.DISCONNECTED,
                    PeerSessionState.ERROR -> {

                        sessions.remove(
                            normalizedFingerprint
                        )

                        if (!closed.get()) {
                            notifyPeerDisconnected(
                                normalizedFingerprint
                            )
                        }
                    }

                    PeerSessionState.WAITING_VERIFICATION -> Unit
                }
            }
        )

        if (closed.get()) {
            session.close()
            return
        }

        val previous = sessions.putIfAbsent(
            normalizedFingerprint,
            session
        )

        if (previous != null) {
            session.close()
            return
        }

        if (closed.get()) {
            sessions.remove(normalizedFingerprint, session)
            session.close()
            return
        }

        notifyPendingVerification(session)
    }

    fun confirmPeer(
        fingerprint: String,
        authenticationCode: String,
        displayName: String
    ) {

        check(!closed.get()) {
            "ECHOR connection manager is closed."
        }

        val normalizedFingerprint = fingerprint.lowercase()

        val session = sessions[normalizedFingerprint]
            ?: throw IllegalArgumentException(
                "Unknown peer."
            )

        session.confirm(
            authenticationCode,
            displayName
        )

        PeerTrustStore.remember(
            appContext,
            normalizedFingerprint,
            displayName.trim()
        )
    }

    fun confirmPeerFingerprint(
        fingerprint: String,
        displayName: String
    ) {

        check(!closed.get()) {
            "ECHOR connection manager is closed."
        }

        val normalizedFingerprint = fingerprint.lowercase()

        val session = sessions[normalizedFingerprint]
            ?: throw IllegalArgumentException(
                "Unknown peer."
            )

        session.confirmFingerprint(
            normalizedFingerprint,
            displayName
        )

        PeerTrustStore.remember(
            appContext,
            normalizedFingerprint,
            displayName.trim()
        )
    }

    fun sendMessage(
        fingerprint: String,
        message: String
    ) {

        check(!closed.get()) {
            "ECHOR connection manager is closed."
        }

        val normalizedFingerprint = fingerprint.lowercase()

        val session = sessions[normalizedFingerprint]
            ?: throw IllegalArgumentException(
                "Peer is not connected."
            )

        check(session.state == PeerSessionState.CONNECTED) {
            "Peer connection is not authenticated."
        }

        session.send(message)
    }

    fun disconnectPeer(fingerprint: String) {

        val normalizedFingerprint = fingerprint.lowercase()

        sessions.remove(normalizedFingerprint)?.close()
    }

    fun getSessions(): List<PeerSession> {
        return sessions.values.toList()
    }

    fun getConnectedPeers(): List<PeerSession> {

        return sessions.values.filter {
            it.state == PeerSessionState.CONNECTED
        }
    }

    private fun notifyPendingVerification(
        session: PeerSession
    ) {
        runCatching {
            listener?.onPendingVerification(session)
        }
    }

    private fun notifyPeerConnected(
        session: PeerSession
    ) {
        runCatching {
            listener?.onPeerConnected(session)
        }
    }

    private fun notifyPeerDisconnected(
        fingerprint: String
    ) {
        runCatching {
            listener?.onPeerDisconnected(fingerprint)
        }
    }

    private fun notifyMessage(
        message: PeerMessage
    ) {
        runCatching {
            listener?.onMessage(message)
        }
    }

    private fun notifyError(
        error: String
    ) {
        runCatching {
            listener?.onError(error)
        }
    }

    override fun close() {

        if (!closed.compareAndSet(false, true)) {
            return
        }

        listener = null

        stopListening()

        sessions.values.toList().forEach { session ->
            runCatching {
                session.close()
            }
        }

        sessions.clear()

        workers.shutdownNow()
    }
}
