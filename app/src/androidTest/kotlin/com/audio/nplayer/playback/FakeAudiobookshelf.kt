package com.audio.nplayer.playback

import java.io.BufferedInputStream
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.Collections
import kotlin.concurrent.thread

/** Just enough of the Audiobookshelf API, on localhost, to exercise sign-in, sync, streaming and progress. */
class FakeAudiobookshelf(private val audio: List<File>, private val serverProgressSeconds: Double) : AutoCloseable {
    private val socket = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
    val baseUrl = "http://127.0.0.1:${socket.localPort}"
    val progressBodies: MutableList<String> = Collections.synchronizedList(mutableListOf())
    @Volatile var fileRequests = 0
    @Volatile var unauthorized = 0

    init {
        thread(isDaemon = true, name = "fake-abs") {
            while (!socket.isClosed) {
                val client = runCatching { socket.accept() }.getOrNull() ?: break
                thread(isDaemon = true) { runCatching { handle(client) } }
            }
        }
    }

    private fun handle(client: Socket) = client.use { s ->
        val input = BufferedInputStream(s.getInputStream())
        val requestLine = input.readLine() ?: return
        val headers = generateSequence { input.readLine()?.takeIf { it.isNotEmpty() } }.associate { line ->
            line.substringBefore(':').trim().lowercase() to line.substringAfter(':').trim()
        }
        val length = headers["content-length"]?.toIntOrNull() ?: 0
        val body = if (length > 0) ByteArray(length).also { var read = 0; while (read < length) read += input.read(it, read, length - read) }.decodeToString() else ""
        val (method, target) = requestLine.split(' ').let { it[0] to it[1] }
        val path = target.substringBefore('?')
        val out = s.getOutputStream()
        fun send(code: Int, type: String, bytes: ByteArray) {
            out.write("HTTP/1.1 $code X\r\nContent-Type: $type\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray())
            out.write(bytes)
            out.flush()
        }
        fun json(text: String) = send(200, "application/json", text.toByteArray())
        if (path != "/login" && path != "/status" && headers["authorization"] != "Bearer tok") {
            unauthorized++
            return send(401, "text/plain", "no".toByteArray())
        }
        when {
            method == "POST" && path == "/login" -> json("""{"user":{"id":"u1","username":"nik","token":"tok"}}""")
            path == "/status" -> json("""{"serverVersion":"2.20.0"}""")
            path == "/api/libraries" -> json("""{"libraries":[{"id":"lib","name":"Books","mediaType":"book"}]}""")
            path == "/api/me" -> json(
                """{"mediaProgress":[{"libraryItemId":"item1","currentTime":$serverProgressSeconds,"isFinished":false,"lastUpdate":${System.currentTimeMillis() + 60_000}}]}""",
            )
            path == "/api/libraries/lib/items" -> json("""{"results":[{"id":"item1"}],"total":1}""")
            path == "/api/items/item1" -> json(
                """{"id":"item1","updatedAt":1,"media":{"metadata":{"title":"Streamed Book","authorName":"Remote Author","seriesName":"Saga #2"},
                "audioFiles":[${audio.indices.joinToString(",") { """{"index":${it + 1},"ino":"f$it","duration":20,"mimeType":"audio/wav","metadata":{"filename":"0$it.wav"}}""" }}],
                "chapters":[]}}""",
            )
            path.startsWith("/api/items/item1/file/f") -> {
                fileRequests++
                send(200, "audio/wav", audio[path.substringAfterLast("/f").toInt()].readBytes())
            }
            method == "PATCH" && path == "/api/me/progress/item1" -> {
                progressBodies += body
                json("{}")
            }
            else -> send(404, "text/plain", "not found".toByteArray())
        }
    }

    private fun BufferedInputStream.readLine(): String? {
        val sb = StringBuilder()
        while (true) {
            val c = read()
            if (c < 0) return if (sb.isEmpty()) null else sb.toString()
            if (c == '\n'.code) return sb.toString().trimEnd('\r')
            sb.append(c.toChar())
        }
    }

    override fun close() = socket.close()
}
