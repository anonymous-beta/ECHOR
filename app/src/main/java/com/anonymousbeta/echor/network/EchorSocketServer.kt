
package com.anonymousbeta.echor.network

import java.io.IOException
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicBoolean

class EchorSocketServer(
    private val port: Int = 47832,
    private val onConnection: (Socket) -> Unit,
    private val onError: (Exception) -> Unit = {}
) : AutoCloseable {

    private val starting = AtomicBoolean(false)
    private val running = AtomicBoolean(false)
    private val closed = AtomicBoolean(false)

    private val acceptExecutor: ExecutorService =
        Executors.newSingleThreadExecutor()

    private val connectionWorkers: ExecutorService =
        Executors.newCachedThreadPool()

    @Volatile
    private var serverSocket: ServerSocket? = null

    init {
        require(port in 1..65535) {
            "Invalid ECHOR listening port."
        }
    }

    /**
     * Starts the listener asynchronously.
     *
     * A wildcard bind is used instead of binding specifically
     * to 0.0.0.0. This allows the operating system to select
     * its available dual-stack wildcard configuration.
     */
    fun start() {

        check(!closed.get()) {
            "ECHOR socket server has been closed."
        }

        if (running.get() || !starting.compareAndSet(false, true)) {
            return
        }

        try {
            acceptExecutor.execute {
                runServer()
            }
        } catch (e: RejectedExecutionException) {
            starting.set(false)
            reportError(e)
            throw IllegalStateException(
                "Unable to start ECHOR listener.",
                e
            )
        }
    }

    private fun runServer() {

        var boundSocket: ServerSocket? = null

        try {

            if (closed.get()) return

            val server = ServerSocket()

            server.reuseAddress = true

            server.bind(
                InetSocketAddress(port),
                50
            )

            boundSocket = server
            serverSocket = server

            if (closed.get()) {
                server.close()
                return
            }

            starting.set(false)
            running.set(true)

            while (
                running.get() &&
                !closed.get() &&
                !server.isClosed
            ) {

                val client = try {
                    server.accept()
                } catch (e: SocketException) {
                    if (running.get() && !closed.get()) {
                        reportError(e)
                    }
                    break
                }

                configureClient(client)

                try {
                    connectionWorkers.execute {
                        handleClient(client)
                    }
                } catch (e: RejectedExecutionException) {
                    runCatching {
                        client.close()
                    }

                    if (!closed.get()) {
                        reportError(e)
                    }
                }
            }

        } catch (e: Exception) {

            if (!closed.get()) {
                reportError(e)
            }

        } finally {

            running.set(false)
            starting.set(false)

            if (serverSocket === boundSocket) {
                serverSocket = null
            }

            runCatching {
                boundSocket?.close()
            }
        }
    }

    private fun configureClient(client: Socket) {

        try {
            client.keepAlive = true
            client.tcpNoDelay = true

            /*
             * The handshake applies its own temporary timeout.
             * The connection manager clears it after the
             * handshake has completed successfully.
             */
            client.soTimeout = 15_000

            client.receiveBufferSize = 64 * 1024
            client.sendBufferSize = 64 * 1024

        } catch (e: Exception) {
            runCatching {
                client.close()
            }

            reportError(e)
        }
    }

    private fun handleClient(client: Socket) {

        try {

            if (closed.get()) {
                client.close()
                return
            }

            onConnection(client)

        } catch (e: Exception) {

            runCatching {
                client.close()
            }

            if (!closed.get()) {
                reportError(e)
            }
        }
    }

    private fun reportError(error: Exception) {
        runCatching {
            onError(error)
        }
    }

    fun isRunning(): Boolean {
        return running.get() || starting.get()
    }

    fun listeningPort(): Int {
        return port
    }

    fun isClosed(): Boolean {
        return closed.get()
    }

    override fun close() {

        if (!closed.compareAndSet(false, true)) {
            return
        }

        running.set(false)
        starting.set(false)

        val socket = serverSocket
        serverSocket = null

        runCatching {
            socket?.close()
        }

        acceptExecutor.shutdownNow()
        connectionWorkers.shutdownNow()
    }
}
