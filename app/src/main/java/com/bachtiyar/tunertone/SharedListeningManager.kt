package com.bachtiyar.tunertone

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import fi.iki.elonen.NanoHTTPD
import org.json.JSONObject
import java.io.FileInputStream
import java.io.InputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors

enum class SharedSessionRole { NONE, HOST, GUEST }

data class SharedSessionState(
    val role: SharedSessionRole = SharedSessionRole.NONE,
    val roomCode: String = "",
    val hostAddress: String = "",
    val httpPort: Int = 0,
    val controlPort: Int = 0,
    val qrPayload: String = "",
    val connectedPeers: Int = 0,
    val error: String = ""
)

data class SharedTrack(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val streamUrl: String
)

data class SharedControl(
    val trackId: Long,
    val positionMs: Long,
    val isPlaying: Boolean,
    val sentAtMs: Long
)

class SharedListeningManager(
    private val context: Context,
    private val onStateChanged: (SharedSessionState) -> Unit,
    private val onControlReceived: (SharedControl) -> Unit
) {
    private val executor = Executors.newCachedThreadPool()
    private var state = SharedSessionState()
    private var httpServer: TrackHttpServer? = null
    private var controlServer: ServerSocket? = null
    private var guestSocket: Socket? = null
    private val clients = CopyOnWriteArrayList<Socket>()
    private var latestControl = SharedControl(0L, 0L, false, 0L)

    fun registerTracks(tracks: List<AudioTrack>) {
        httpServer?.setTracks(tracks)
    }

    fun startHost(tracks: List<AudioTrack>): SharedSessionState {
        stop()
        val roomCode = (100000..999999).random().toString()
        val address = findLanIpv4()
        if (address.isBlank()) {
            val failed = SharedSessionState(error = "Perangkat tidak terhubung ke Wi-Fi LAN")
            updateState(failed)
            return failed
        }

        return try {
            val trackServer = TrackHttpServer(context.contentResolver, address)
            trackServer.setTracks(tracks)
            trackServer.start()
            httpServer = trackServer

            val controlPortSocket = ServerSocket(0)
            val controlPort = controlPortSocket.localPort
            controlServer = controlPortSocket
            executor.execute { acceptControlClients(controlPortSocket) }

            val httpPort = trackServer.listeningPort
            val payload = "tttone://listen?v=1&room=$roomCode&host=$address&http=$httpPort&control=$controlPort"
            val hostState = SharedSessionState(
                role = SharedSessionRole.HOST,
                roomCode = roomCode,
                hostAddress = address,
                httpPort = httpPort,
                controlPort = controlPort,
                qrPayload = payload
            )
            state = hostState
            updateState(hostState)
            hostState
        } catch (exception: Exception) {
            val failed = SharedSessionState(error = exception.message ?: "Gagal membuat room")
            updateState(failed)
            failed
        }
    }

    fun join(payload: String): SharedSessionState {
        stop()
        val parsed = parsePayload(payload)
        if (parsed == null) {
            val failed = SharedSessionState(error = "QR kode tidak valid")
            updateState(failed)
            return failed
        }

        val (address, controlPort, httpPort, roomCode) = parsed
        val guestState = SharedSessionState(
            role = SharedSessionRole.GUEST,
            roomCode = roomCode,
            hostAddress = address,
            httpPort = httpPort,
            controlPort = controlPort,
            qrPayload = payload,
            connectedPeers = 1
        )
        updateState(guestState)
        executor.execute {
            try {
                val socket = Socket(address, controlPort)
                guestSocket = socket

                val reader = socket.getInputStream().bufferedReader()
                reader.use {
                    while (!socket.isClosed) {
                        val line = it.readLine() ?: break
                        val json = JSONObject(line)
                        val control = SharedControl(
                            trackId = json.optLong("trackId", 0L),
                            positionMs = json.optLong("positionMs", 0L),
                            isPlaying = json.optBoolean("isPlaying", false),
                            sentAtMs = json.optLong("sentAtMs", 0L)
                        )
                        latestControl = control
                        onControlReceived(control)
                    }
                }
            } catch (exception: Exception) {
                val failed = state.copy(error = exception.message ?: "Tidak dapat bergabung ke room")
                updateState(failed)
            }
        }
        return guestState
    }

    fun broadcast(control: SharedControl) {
        latestControl = control
        if (state.role != SharedSessionRole.HOST) return
        val json = JSONObject().apply {
            put("trackId", control.trackId)
            put("positionMs", control.positionMs)
            put("isPlaying", control.isPlaying)
            put("sentAtMs", control.sentAtMs)
        }.toString()
        executor.execute {
            clients.removeAll { it.isClosed }
            clients.forEach { socket ->
                runCatching { socket.getOutputStream().write((json + "\n").toByteArray()) }
            }
        }
    }

    fun stop() {
        guestSocket?.close()
        guestSocket = null
        controlServer?.close()
        controlServer = null
        httpServer?.stop()
        httpServer = null
        clients.forEach { runCatching { it.close() } }
        clients.clear()
        state = SharedSessionState()
        updateState(state)
    }

    fun remoteTrack(track: SharedTrack): AudioTrack = AudioTrack(
        id = track.id,
        title = track.title,
        artist = track.artist,
        album = track.album,
        durationMs = track.durationMs,
        uri = Uri.parse(track.streamUrl),
        artworkUri = null,
        mimeType = null
    )

    private fun acceptControlClients(server: ServerSocket) {
        try {
            while (!server.isClosed) {
                val client = server.accept()
                clients += client
                updatePeerCount()
                val json = JSONObject().apply {
                    put("trackId", latestControl.trackId)
                    put("positionMs", latestControl.positionMs)
                    put("isPlaying", latestControl.isPlaying)
                    put("sentAtMs", latestControl.sentAtMs)
                }.toString()
                runCatching { client.getOutputStream().write((json + "\n").toByteArray()) }
            }
        } catch (_: Exception) {
        }
    }

    private fun updatePeerCount() {
        val peers = clients.count { !it.isClosed }
        state = state.copy(connectedPeers = peers)
        updateState(state)
    }

    private fun updateState(next: SharedSessionState) {
        state = next
        onStateChanged(next)
    }

    private fun parsePayload(payload: String): Data4<String, Int, Int, String>? {
        if (!payload.startsWith("tttone://listen")) return null
        val query = payload.substringAfter('?', "")
        val parts = query.split('&').associate {
            val pair = it.split('=', limit = 2)
            pair[0] to pair.getOrElse(1) { "" }
        }
        val address = parts["host"].orEmpty()
        val httpPort = parts["http"].orEmpty().toIntOrNull() ?: 0
        val controlPort = parts["control"].orEmpty().toIntOrNull() ?: 0
        val roomCode = parts["room"].orEmpty()
        if (address.isBlank() || httpPort == 0 || controlPort == 0 || roomCode.isBlank()) return null
        return Data4(address, controlPort, httpPort, roomCode)
    }

    private fun findLanIpv4(): String {
        return runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.inetAddresses.toList() }
                .filterIsInstance<Inet4Address>()
                .map { it.hostAddress.orEmpty() }
                .firstOrNull { it.startsWith("192.168.") || it.startsWith("10.") || it.startsWith("172.") }
                .orEmpty()
        }.getOrDefault("")
    }

    private data class Data4<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    private class TrackHttpServer(
        private val resolver: ContentResolver,
        private val address: String
    ) : NanoHTTPD(address, 0) {
        private val tracks = mutableMapOf<Long, AudioTrack>()

        fun setTracks(next: List<AudioTrack>) {
            tracks.clear()
            next.forEach { tracks[it.id] = it }
        }

        override fun serve(session: IHTTPSession): Response {
            val uri = session.uri
            if (uri == "/session") {
                val json = org.json.JSONArray()
                tracks.values.forEach { track ->
                    json.put(JSONObject().apply {
                        put("id", track.id)
                        put("title", track.title)
                        put("artist", track.artist)
                        put("album", track.album)
                        put("durationMs", track.durationMs)
                        put("streamUrl", "http://$address:$listeningPort/track/${track.id}")
                    })
                }
                return newFixedLengthResponse(Response.Status.OK, "application/json", json.toString())
            }

            val id = uri.substringAfterLast('/').toLongOrNull() ?: return newFixedLengthResponse(Response.Status.NOT_FOUND, NanoHTTPD.MIME_PLAINTEXT, "Not found")
            val track = tracks[id] ?: return newFixedLengthResponse(Response.Status.NOT_FOUND, NanoHTTPD.MIME_PLAINTEXT, "Not found")
            val afd = runCatching { resolver.openAssetFileDescriptor(track.uri, "r") }.getOrNull()
                ?: return newFixedLengthResponse(Response.Status.NOT_FOUND, NanoHTTPD.MIME_PLAINTEXT, "Unreadable")
            val length = afd.length
            val mime = track.mimeType ?: "audio/mpeg"

            val range = session.headers["range"]
            val stream: InputStream = afd.createInputStream()
            if (range != null && range.startsWith("bytes=")) {
                val rangeValue = range.substringAfter("bytes=").substringBefore('-')
                val start = rangeValue.toLongOrNull()?.coerceIn(0L, (length - 1).coerceAtLeast(0L)) ?: 0L
                stream.skip(start)
                val end = (length - 1).coerceAtLeast(start)
                val response = newFixedLengthResponse(Response.Status.PARTIAL_CONTENT, mime, stream, end - start + 1)
                response.addHeader("Content-Range", "bytes $start-$end/$length")
                response.addHeader("Accept-Ranges", "bytes")
                response.addHeader("Content-Length", (end - start + 1).toString())
                return response
            }

            val response = newFixedLengthResponse(Response.Status.OK, mime, stream, length)
            response.addHeader("Accept-Ranges", "bytes")
            response.addHeader("Content-Length", length.toString())
            return response
        }
    }
}
