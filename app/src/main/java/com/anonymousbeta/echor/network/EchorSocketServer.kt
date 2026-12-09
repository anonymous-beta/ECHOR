
package com.anonymousbeta.echor.network

import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class EchorSocketServer(
    private val port: Int = 47832,
    private val onConnection: (Socket) -> Unit,
    private val onError: (Exception) -> Unit = {}
) : AutoCloseable {

    private val running = AtomicBoolean(false)

    private val workers: ExecutorService =
        Executors.newCachedThreadPool()

    @Volatile
    private var serverSocket: ServerSocket? = null

    fun start() {

        if (!running.compareAndSet(false, true)) {
            return
        }

        workers.execute {

            try {

                val server = ServerSocket(
                    port,
                    50,
                    InetAddress.getByName("0.0.0.0")
                )

                serverSocket = server

                while (running.get()) {

                    try {

                        val client = server.accept()

                        client.keepAlive = true
                        client.tcpNoDelay = true
                        client.soTimeout = 30_000

                        workers.execute {
                            try {
                                onConnection(client)
                            } catch (e: Exception) {
                                runCatching {
                                    client.close()
                                }
                                onError(e)
                            }
                        }

                    } catch (e: SocketException) {

                        if (running.get()) {
                            onError(e)
                        }

                        break
                    }
                }

            } catch (e: Exception) {

                if (running.get()) {
                    onError(e)
                }

            } finally {

                running.set(false)

                runCatching {
                    serverSocket?.close()
                }

                serverSocket = null
            }
        }
    }

    fun isRunning(): Boolean {
        return running.get()
    }

    fun listeningPort(): Int {
        return port
    }

    override fun close() {

        running.set(false)

        try {
            serverSocket?.close()
        } catch (_: IOException) {
        }

        serverSocket = null

        workers.shutdownNow()
    }
}
