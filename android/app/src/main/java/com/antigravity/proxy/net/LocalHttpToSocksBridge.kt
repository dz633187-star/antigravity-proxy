package com.antigravity.proxy.net

import android.util.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ServerSocket
import java.net.Socket
import java.net.URL
import java.nio.charset.StandardCharsets

/**
 * Локальный SOCKS5-мост (127.0.0.1:port) поверх внешнего HTTP-прокси.
 * - TCP CONNECT -> HTTP CONNECT host:port (с Basic auth при необходимости)
 * - UDP ASSOCIATE (порт 53 / DNS) -> DoH через внешний HTTP-прокси
 */
class LocalHttpToSocksBridge(
    private val upstreamHost: String,
    private val upstreamPort: Int,
    private val upstreamUser: String,
    private val upstreamPass: String
) {
    private var serverSocket: ServerSocket? = null
    private var udpSocket: DatagramSocket? = null
    private var scope: CoroutineScope? = null
    @Volatile
    var localPort: Int = 0
        private set

    fun start(): Int {
        stop()
        val sc = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope = sc

        val udp = DatagramSocket(0, InetAddress.getByName("127.0.0.1"))
        udpSocket = udp

        val srv = ServerSocket(0, 64, InetAddress.getByName("127.0.0.1"))
        serverSocket = srv
        localPort = srv.localPort

        sc.launch {
            runUdpLoop(udp, sc)
        }

        sc.launch {
            while (!srv.isClosed) {
                try {
                    val client = srv.accept()
                    sc.launch { handleSocksClient(client, udp.localPort) }
                } catch (_: Exception) {
                    if (srv.isClosed) break
                }
            }
        }
        return localPort
    }

    fun stop() {
        try { serverSocket?.close() } catch (_: Exception) {}
        try { udpSocket?.close() } catch (_: Exception) {}
        try { scope?.cancel() } catch (_: Exception) {}
        serverSocket = null
        udpSocket = null
        scope = null
        localPort = 0
    }

    private fun handleSocksClient(client: Socket, udpPort: Int) {
        try {
            client.tcpNoDelay = true
            client.soTimeout = 30000
            val ins = DataInputStream(BufferedInputStream(client.getInputStream()))
            val out = client.getOutputStream()

            val ver = ins.readUnsignedByte()
            if (ver != 5) {
                client.close()
                return
            }
            val nMethods = ins.readUnsignedByte()
            val methods = ByteArray(nMethods)
            ins.readFully(methods)
            // 0x00 = NO AUTH
            out.write(byteArrayOf(0x05, 0x00))
            out.flush()

            val reqVer = ins.readUnsignedByte()
            val cmd = ins.readUnsignedByte()
            ins.readUnsignedByte() // RSV
            val atyp = ins.readUnsignedByte()
            if (reqVer != 5) {
                client.close()
                return
            }

            val targetHost = when (atyp) {
                1 -> {
                    val b = ByteArray(4)
                    ins.readFully(b)
                    InetAddress.getByAddress(b).hostAddress ?: ""
                }
                3 -> {
                    val len = ins.readUnsignedByte()
                    val b = ByteArray(len)
                    ins.readFully(b)
                    String(b, StandardCharsets.UTF_8)
                }
                4 -> {
                    val b = ByteArray(16)
                    ins.readFully(b)
                    InetAddress.getByAddress(b).hostAddress ?: ""
                }
                else -> {
                    sendSocksReply(out, 0x08)
                    client.close()
                    return
                }
            }
            val targetPort = ins.readUnsignedShort()

            if (cmd == 3) {
                // UDP ASSOCIATE: возвращаем наш локальный UDP-порт
                val portHi = ((udpPort shr 8) and 0xFF).toByte()
                val portLo = (udpPort and 0xFF).toByte()
                out.write(byteArrayOf(0x05, 0x00, 0x00, 0x01, 127, 0, 0, 1, portHi, portLo))
                out.flush()
                // Держим TCP-соединение открытым пока клиент не закроет UDP-сессию
                client.soTimeout = 0
                try {
                    val tmp = ByteArray(64)
                    while (ins.read(tmp) != -1) {
                        // noop
                    }
                } catch (_: Exception) {
                } finally {
                    try { client.close() } catch (_: Exception) {}
                }
                return
            }

            if (cmd != 1) {
                sendSocksReply(out, 0x07)
                client.close()
                return
            }

            // TCP CONNECT через внешний HTTP-прокси
            val remote = Socket()
            remote.tcpNoDelay = true
            remote.connect(InetSocketAddress(upstreamHost, upstreamPort), 12000)
            remote.soTimeout = 0
            client.soTimeout = 0

            val rOut = remote.getOutputStream()
            val rIn = remote.getInputStream()

            val connectReq = buildString {
                append("CONNECT ").append(targetHost).append(":").append(targetPort).append(" HTTP/1.1\r\n")
                append("Host: ").append(targetHost).append(":").append(targetPort).append("\r\n")
                if (upstreamUser.isNotEmpty()) {
                    val cred = "$upstreamUser:$upstreamPass"
                    val enc = Base64.encodeToString(cred.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
                    append("Proxy-Authorization: Basic ").append(enc).append("\r\n")
                }
                append("Proxy-Connection: keep-alive\r\n\r\n")
            }
            rOut.write(connectReq.toByteArray(StandardCharsets.US_ASCII))
            rOut.flush()

            val statusLine = readHttpResponseHeader(rIn)
            if (statusLine == null || !statusLine.contains(" 200")) {
                sendSocksReply(out, 0x05)
                remote.close()
                client.close()
                return
            }

            sendSocksReply(out, 0x00)

            // Двунаправленный пайпинг
            val t1 = Thread { pipe(ins, rOut) }
            t1.isDaemon = true
            t1.start()
            pipe(rIn, out)
            try { remote.close() } catch (_: Exception) {}
            try { client.close() } catch (_: Exception) {}
        } catch (_: Exception) {
            try { client.close() } catch (_: Exception) {}
        }
    }

    private fun runUdpLoop(udp: DatagramSocket, sc: CoroutineScope) {
        val buf = ByteArray(4096)
        while (!udp.isClosed) {
            try {
                val pkt = DatagramPacket(buf, buf.size)
                udp.receive(pkt)
                val data = pkt.data.copyOf(pkt.length)
                val senderAddr = pkt.address
                val senderPort = pkt.port
                sc.launch {
                    handleUdpPacket(udp, senderAddr, senderPort, data)
                }
            } catch (_: Exception) {
                if (udp.isClosed) break
            }
        }
    }

    private fun handleUdpPacket(
        udp: DatagramSocket,
        clientAddr: InetAddress,
        clientPort: Int,
        packet: ByteArray
    ) {
        if (packet.size < 10) return
        val frag = packet[2].toInt() and 0xFF
        if (frag != 0) return

        val atyp = packet[3].toInt() and 0xFF
        var off = 4
        val addrLen = when (atyp) {
            1 -> 4
            3 -> {
                if (off >= packet.size) return
                val l = packet[off].toInt() and 0xFF
                off += 1
                l
            }
            4 -> 16
            else -> return
        }
        if (off + addrLen + 2 > packet.size) return
        val headerLen = off + addrLen + 2
        val dstPort = ((packet[off + addrLen].toInt() and 0xFF) shl 8) or
            (packet[off + addrLen + 1].toInt() and 0xFF)

        if (dstPort != 53) return

        val dnsQuery = packet.copyOfRange(headerLen, packet.size)
        val dnsResp = resolveDohOverHttpProxy(dnsQuery) ?: return

        val out = ByteArray(headerLen + dnsResp.size)
        System.arraycopy(packet, 0, out, 0, headerLen)
        System.arraycopy(dnsResp, 0, out, headerLen, dnsResp.size)
        val respPkt = DatagramPacket(out, out.size, clientAddr, clientPort)
        try {
            udp.send(respPkt)
        } catch (_: Exception) {
        }
    }

    private fun resolveDohOverHttpProxy(dnsQuery: ByteArray): ByteArray? {
        val endpoints = listOf(
            "https://1.1.1.1/dns-query",
            "https://8.8.8.8/dns-query"
        )
        val proxy = Proxy(Proxy.Type.HTTP, InetSocketAddress(upstreamHost, upstreamPort))
        val authHeader = if (upstreamUser.isNotEmpty()) {
            val cred = "$upstreamUser:$upstreamPass"
            "Basic " + Base64.encodeToString(cred.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
        } else null

        for (ep in endpoints) {
            try {
                val conn = URL(ep).openConnection(proxy) as HttpURLConnection
                conn.requestMethod = "POST"
                conn.connectTimeout = 5000
                conn.readTimeout = 5000
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/dns-message")
                conn.setRequestProperty("Accept", "application/dns-message")
                if (authHeader != null) {
                    conn.setRequestProperty("Proxy-Authorization", authHeader)
                }
                conn.outputStream.use { it.write(dnsQuery) }
                if (conn.responseCode == 200) {
                    return conn.inputStream.use { it.readBytes() }
                }
            } catch (_: Exception) {
            }
        }
        return null
    }

    private fun readHttpResponseHeader(ins: InputStream): String? {
        val baos = ByteArrayOutputStream()
        var state = 0
        while (baos.size() < 8192) {
            val b = ins.read()
            if (b == -1) return null
            baos.write(b)
            state = when {
                (state == 0 || state == 2) && b == '\r'.code -> state + 1
                state == 1 && b == '\n'.code -> 2
                state == 3 && b == '\n'.code -> 4
                else -> 0
            }
            if (state == 4) break
        }
        val text = String(baos.toByteArray(), StandardCharsets.US_ASCII)
        return text.lineSequence().firstOrNull()
    }

    private fun sendSocksReply(out: OutputStream, rep: Int) {
        out.write(byteArrayOf(0x05, rep.toByte(), 0x00, 0x01, 0, 0, 0, 0, 0, 0))
        out.flush()
    }

    private fun pipe(src: InputStream, dst: OutputStream) {
        val buf = ByteArray(16384)
        try {
            while (true) {
                val n = src.read(buf)
                if (n <= 0) break
                dst.write(buf, 0, n)
                dst.flush()
            }
        } catch (_: Exception) {
        }
    }
}
