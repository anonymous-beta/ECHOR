
package com.anonymousbeta.echor.network

import com.anonymousbeta.echor.security.EchorSecureChannel
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

enum class PeerSessionState {
    WAITING_VERIFICATION,
    CONNECTED,
    DISCONNECTED,
    ERROR
}

data class PeerMessage(
    val peerFingerprint: String,
    val content: String,
    val receivedAt: Long,
    val outgoing: Boolean
)

class PeerSession(
    val fingerprint: String,
    val publicKey: String,
    val authenticationCode: String,
    private val channel: EchorSecureChannel,
    private val onMessage: (PeerMessage) -> Unit,
    private val onStateChanged: (PeerSessionState) -> Unit
) : AutoCloseable {

    private val running = AtomicBoolean(false)

    private val closed = AtomicBoolean(false)

    private val executor: ExecutorService =
        Executors.newSingleThreadExecutor()

    @Volatile
    var state: PeerSessionState =
        PeerSessionState.WAITING_VERIFICATION
        private set

    @Volatile
    var displayName: String = "Unknown peer"
        private set

    fun confirm(
        suppliedCode: String,
        name: String
    ) {

        check(state == PeerSessionState.WAITING_VERIFICATION)

        require(name.isNotBlank() && name.length <= 32)

        channel.confirmShortAuthenticationString(
            suppliedCode
        )

        displayName = name.trim()

        updateState(PeerSessionState.CONNECTED)

        startReceiving()
    }

    fun confirmFingerprint(
        suppliedFingerprint: String,
        name: String
    ) {

        check(state == PeerSessionState.WAITING_VERIFICATION)

        require(name.isNotBlank() && name.length <= 32)

        channel.confirmPeerFingerprint(
            suppliedFingerprint
        )

        displayName = name.trim()

        updateState(PeerSessionState.CONNECTED)

        startReceiving()
    }

    private fun startReceiving() {

        if (!running.compareAndSet(false, true)) {
            return
        }

        executor.execute {

            try {

                while (
                    running.get() &&
                    !closed.get()
                ) {

                    val payload = channel.receive()

                    val message = payload.toString(
                        Charsets.UTF_8
                    )

                    onMessage(
                        PeerMessage(
                            peerFingerprint = fingerprint,
                            content = message,
                            receivedAt = System.currentTimeMillis(),
                            outgoing = false
                        )
                    )
                }

            } catch (e: Exception) {

                if (!closed.get()) {
                    updateState(PeerSessionState.DISCONNECTED)
                }

            } finally {

                running.set(false)
            }
        }
    }

    fun send(message: String) {

        check(state == PeerSessionState.CONNECTED)
        check(!closed.get())

        require(message.isNotBlank())
        require(message.toByteArray().size <= 1024 * 1024)

        channel.send(
            message.toByteArray(Charsets.UTF_8)
        )

        onMessage(
            PeerMessage(
                peerFingerprint = fingerprint,
                content = message,
                receivedAt = System.currentTimeMillis(),
                outgoing = true
            )
        )
    }

    private fun updateState(
        newState: PeerSessionState
    ) {

        state = newState

        onStateChanged(newState)
    }

    override fun close() {

        if (!closed.compareAndSet(false, true)) {
            return
        }

        running.set(false)

        channel.close()

        executor.shutdownNow()

        updateState(PeerSessionState.DISCONNECTED)
    }
}
