package com.nounish.launcher.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.security.SecureRandom
import java.util.Base64
import java.util.Locale
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

internal data class WebSocketFrame(
    val fin: Boolean,
    val opcode: Int,
    val payload: ByteArray
)

class BinanceWebSocketClient(
    private val scope: CoroutineScope,
    private val pairs: List<String>,
    private val onTickerUpdate: (symbol: String, price: String, changePercent: Double, changeText: String, high: String, low: String) -> Unit,
    private val onError: (Throwable) -> Unit
) {

    private var socket: Socket? = null
    private var job: Job? = null
    private val secureRandom = SecureRandom()

    @Volatile
    private var isRunning = false

    fun start() {
        if (pairs.isEmpty() || isRunning) return
        isRunning = true

        job = scope.launch(Dispatchers.IO) {
            var currentSocket: Socket? = null
            try {
                val streamNames = pairs.map { "${it.lowercase(Locale.US)}@ticker" }.joinToString("/")
                val host = "data-stream.binance.vision"
                val ports = listOf(443, 9443)

                var connected = false
                for (port in ports) {
                    if (!isActive || !isRunning) break
                    try {
                        val plainSocket = Socket()
                        plainSocket.connect(InetSocketAddress(host, port), 5000)
                        plainSocket.soTimeout = 30000 // 30 sec read timeout

                        val sslSocket = (SSLSocketFactory.getDefault() as SSLSocketFactory)
                            .createSocket(plainSocket, host, port, true) as SSLSocket
                        sslSocket.startHandshake()
                        currentSocket = sslSocket
                        connected = true
                        break
                    } catch (_: Exception) {
                        currentSocket?.close()
                        currentSocket = null
                    }
                }

                if (!connected || currentSocket == null) {
                    onError(RuntimeException("Failed to connect to Binance WebSocket"))
                    return@launch
                }

                socket = currentSocket
                val outStream = currentSocket.getOutputStream()
                val inStream = BufferedInputStream(currentSocket.getInputStream())

                // Perform WebSocket Upgrade Handshake
                val nonce = ByteArray(16)
                secureRandom.nextBytes(nonce)
                val secKey = Base64.getEncoder().encodeToString(nonce)

                val request = "GET /stream?streams=$streamNames HTTP/1.1\r\n" +
                    "Host: $host\r\n" +
                    "Upgrade: websocket\r\n" +
                    "Connection: Upgrade\r\n" +
                    "Sec-WebSocket-Key: $secKey\r\n" +
                    "Sec-WebSocket-Version: 13\r\n\r\n"

                outStream.write(request.toByteArray(Charsets.UTF_8))
                outStream.flush()

                // Read Handshake Response Header
                val statusLine = readLine(inStream)
                if (!statusLine.contains("101")) {
                    onError(RuntimeException("WebSocket upgrade failed: $statusLine"))
                    return@launch
                }

                while (true) {
                    val header = readLine(inStream)
                    if (header.isEmpty() || header == "\r") break
                }

                // WebSocket Frame Read Loop with RFC 6455 fragmentation & control frame support
                val fragmentBuffer = ByteArrayOutputStream()
                var inFragmentedText = false

                while (isActive && isRunning) {
                    val frame = readFrame(inStream) ?: break

                    when (frame.opcode) {
                        OPCODE_PING -> { // Ping frame: echo payload in Pong (RFC 6455 §5.5.3)
                            sendPong(outStream, frame.payload)
                        }
                        OPCODE_PONG -> {
                            // Unsolicited pong: ignore
                        }
                        OPCODE_CLOSE -> {
                            break
                        }
                        OPCODE_TEXT -> {
                            if (frame.fin) {
                                inFragmentedText = false
                                fragmentBuffer.reset()
                                handleMessage(String(frame.payload, Charsets.UTF_8))
                            } else {
                                fragmentBuffer.reset()
                                fragmentBuffer.write(frame.payload)
                                inFragmentedText = true
                            }
                        }
                        OPCODE_CONTINUATION -> {
                            if (inFragmentedText) {
                                if (fragmentBuffer.size() + frame.payload.size > MAX_PAYLOAD_BYTES) {
                                    break
                                }
                                fragmentBuffer.write(frame.payload)
                                if (frame.fin) {
                                    val fullJson = String(fragmentBuffer.toByteArray(), Charsets.UTF_8)
                                    fragmentBuffer.reset()
                                    inFragmentedText = false
                                    handleMessage(fullJson)
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                if (isRunning) {
                    onError(e)
                }
            } finally {
                closeSocket()
            }
        }
    }

    private fun handleMessage(jsonStr: String) {
        try {
            val root = JSONObject(jsonStr)
            val data = root.optJSONObject("data") ?: root
            val symbol = data.optString("s")
            val priceRaw = data.optString("c", "0").toDoubleOrNull() ?: 0.0
            val changeRaw = data.optString("P", "0").toDoubleOrNull() ?: 0.0
            val highRaw = data.optString("h", "0").toDoubleOrNull() ?: 0.0
            val lowRaw = data.optString("l", "0").toDoubleOrNull() ?: 0.0

            if (symbol.isNotEmpty()) {
                val formattedPrice = PriceRepository.formatPrice(priceRaw)
                val formattedChange = PriceRepository.formatPercent(changeRaw)
                val formattedHigh = PriceRepository.formatPrice(highRaw)
                val formattedLow = PriceRepository.formatPrice(lowRaw)

                onTickerUpdate(symbol, formattedPrice, changeRaw, formattedChange, formattedHigh, formattedLow)
            }
        } catch (_: Exception) {}
    }

    private fun sendPong(outStream: OutputStream, pingPayload: ByteArray) {
        try {
            val mask = ByteArray(4)
            secureRandom.nextBytes(mask)
            val pong = buildPongFrame(pingPayload, mask)
            outStream.write(pong)
            outStream.flush()
        } catch (_: Exception) {}
    }

    private fun readLine(input: InputStream): String {
        val sb = StringBuilder()
        while (true) {
            val c = input.read()
            if (c == -1 || c == '\n'.code) break
            if (c != '\r'.code) {
                sb.append(c.toChar())
            }
        }
        return sb.toString()
    }

    fun close() {
        isRunning = false
        job?.cancel()
        closeSocket()
    }

    private fun closeSocket() {
        try {
            socket?.close()
        } catch (_: Exception) {}
        socket = null
    }

    companion object {
        internal const val OPCODE_CONTINUATION = 0x0
        internal const val OPCODE_TEXT = 0x1
        internal const val OPCODE_CLOSE = 0x8
        internal const val OPCODE_PING = 0x9
        internal const val OPCODE_PONG = 0xA
        internal const val MAX_PAYLOAD_BYTES = 1024 * 1024
        private const val MAX_CONTROL_PAYLOAD_BYTES = 125

        internal fun readFrame(input: InputStream): WebSocketFrame? {
            val b0 = input.read()
            if (b0 == -1) return null
            val b1 = input.read()
            if (b1 == -1) return null

            val fin = (b0 and 0x80) != 0
            val opcode = b0 and 0x0F
            val masked = (b1 and 0x80) != 0
            var payloadLen = (b1 and 0x7F).toLong()

            if (payloadLen == 126L) {
                val byte1 = input.read()
                val byte2 = input.read()
                if (byte1 == -1 || byte2 == -1) return null
                payloadLen = ((byte1 shl 8) or byte2).toLong()
            } else if (payloadLen == 127L) {
                var len = 0L
                for (i in 0 until 8) {
                    val b = input.read()
                    if (b == -1) return null
                    len = (len shl 8) or (b.toLong() and 0xFFL)
                }
                if (len < 0L) return null // MSB must be 0 per RFC 6455
                payloadLen = len
            }

            if (payloadLen < 0L || payloadLen > MAX_PAYLOAD_BYTES) return null

            val maskKey = if (masked) {
                val key = ByteArray(4)
                if (!readExact(input, key)) return null
                key
            } else {
                null
            }

            val payload = ByteArray(payloadLen.toInt())
            if (payload.isNotEmpty() && !readExact(input, payload)) {
                return null
            }

            if (maskKey != null) {
                for (i in payload.indices) {
                    payload[i] = (payload[i].toInt() xor maskKey[i % 4].toInt()).toByte()
                }
            }

            return WebSocketFrame(fin = fin, opcode = opcode, payload = payload)
        }

        internal fun buildPongFrame(pingPayload: ByteArray, maskKey: ByteArray): ByteArray {
            require(maskKey.size == 4) { "WebSocket mask key must be 4 bytes" }
            val len = pingPayload.size.coerceAtMost(MAX_CONTROL_PAYLOAD_BYTES)
            val frame = ByteArray(2 + 4 + len)
            frame[0] = 0x8A.toByte() // FIN = 1, opcode = 0xA (Pong)
            frame[1] = (0x80 or len).toByte() // MASK = 1, 7-bit length
            System.arraycopy(maskKey, 0, frame, 2, 4)
            for (i in 0 until len) {
                frame[6 + i] = (pingPayload[i].toInt() xor maskKey[i % 4].toInt()).toByte()
            }
            return frame
        }

        private fun readExact(input: InputStream, target: ByteArray): Boolean {
            var offset = 0
            while (offset < target.size) {
                val read = input.read(target, offset, target.size - offset)
                if (read == -1) return false
                offset += read
            }
            return true
        }
    }
}
