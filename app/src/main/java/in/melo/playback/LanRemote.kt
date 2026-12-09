/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 */
package `in`.melo.playback

import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import java.util.Collections
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A short lived, PIN protected control endpoint hosted by the TV while Melo is open. */
object LanRemoteHost {
    const val PORT = 46281
    data class Info(val address: String, val pin: String)

    private val mutableInfo = MutableStateFlow<Info?>(null)
    val info = mutableInfo.asStateFlow()
    private val workers = Executors.newCachedThreadPool()
    @Volatile private var server: ServerSocket? = null

    @Synchronized fun start(onCommand: (String) -> Unit): AutoCloseable {
        stop()
        val ip = localIpv4() ?: return AutoCloseable { }
        val code = SecureRandom().nextInt(100_000_000).toString().padStart(8, '0')
        val listener = runCatching {
            ServerSocket().apply { reuseAddress = true; bind(InetSocketAddress("0.0.0.0", PORT), 4) }
        }.getOrNull() ?: return AutoCloseable { }
        server = listener
        mutableInfo.value = Info(ip, code)
        workers.execute {
            while (!listener.isClosed) {
                val client = runCatching { listener.accept() }.getOrNull() ?: break
                workers.execute { handle(client, listener, code, onCommand) }
            }
        }
        return AutoCloseable { stop() }
    }

    @Synchronized private fun stop() {
        runCatching { server?.close() }
        server = null
        mutableInfo.value = null
    }

    private fun handle(socket: Socket, listener: ServerSocket, expectedPin: String, onCommand: (String) -> Unit) {
        socket.use { client ->
            client.soTimeout = 4_000
            if (!client.inetAddress.isSiteLocalAddress) return
            val input = client.getInputStream().bufferedReader(Charsets.US_ASCII)
            val nonce = ByteArray(16).also(SecureRandom()::nextBytes).toHex()
            val output = client.getOutputStream().bufferedWriter(Charsets.US_ASCII)
            output.write("$nonce\n")
            output.flush()
            val parts = input.readLine()?.trim()?.split(' ', limit = 2) ?: return
            val command = parts.getOrNull(0).orEmpty()
            val suppliedMac = parts.getOrNull(1).orEmpty()
            val authorized = command in COMMANDS && suppliedMac.matches(Regex("[0-9a-f]{64}")) &&
                MessageDigest.isEqual(hmac(expectedPin, "$nonce $command"), suppliedMac.hexToBytes())
            val accepted = authorized && command in COMMANDS && server === listener && !listener.isClosed
            if (accepted && command != "ping") onCommand(command)
            output.write(if (accepted) "OK\n" else "DENIED\n")
            output.flush()
        }
    }

    private fun localIpv4(): String? = runCatching {
        Collections.list(NetworkInterface.getNetworkInterfaces())
            .filter { it.isUp && !it.isLoopback }
            .sortedBy { if (it.name.startsWith("wlan") || it.name.startsWith("eth")) 0 else 1 }
            .flatMap { Collections.list(it.inetAddresses) }
            .filterIsInstance<Inet4Address>()
            .firstOrNull { it.isSiteLocalAddress && !it.isLoopbackAddress }
            ?.hostAddress
    }.getOrNull()

    internal fun hmac(pin: String, message: String): ByteArray = Mac.getInstance("HmacSHA256")
        .run { init(SecretKeySpec(pin.toByteArray(Charsets.US_ASCII), "HmacSHA256")); doFinal(message.toByteArray(Charsets.US_ASCII)) }

    private fun ByteArray.toHex() = joinToString("") { "%02x".format(it.toInt() and 0xff) }
    private fun String.hexToBytes() = chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    private val COMMANDS = setOf("ping", "toggle", "next", "previous")
}

/** Phone-side client for the TV's private-network control endpoint. */
object LanRemoteClient {
    fun send(address: String, pin: String, command: String): Boolean {
        val host = address.trim().removePrefix("http://").removePrefix("https://").substringBefore('/')
            .substringBefore(':')
        require(host.split('.').let { octets -> octets.size == 4 && octets.all { value -> value.toIntOrNull()?.let { it in 0..255 } == true } }) {
            "Enter the IPv4 address shown on the TV."
        }
        require(pin.matches(Regex("[0-9]{8}"))) { "Enter the eight digit code shown on the TV." }
        require(command in setOf("ping", "toggle", "next", "previous"))
        return Socket().use { socket ->
            socket.connect(java.net.InetSocketAddress(host, LanRemoteHost.PORT), 2_000)
            socket.soTimeout = 2_000
            val input = socket.getInputStream().bufferedReader(Charsets.US_ASCII)
            val nonce = input.readLine()?.takeIf { it.matches(Regex("[0-9a-f]{32}")) } ?: return false
            socket.getOutputStream().bufferedWriter(Charsets.US_ASCII).apply {
                write("$command ${LanRemoteHost.hmac(pin, "$nonce $command").joinToString("") { "%02x".format(it.toInt() and 0xff) }}\n")
                flush()
            }
            input.readLine() == "OK"
        }
    }
}
